import { expect, test } from '@playwright/test'
import { buscarLibro, devolverPrestamosDe, prestarPorApi } from './apoyo.js'

// Limpieza: cada prueba deja sin préstamos activos a los estudiantes que usa,
// así la suite pasa aunque se ejecute dos veces seguidas sin reiniciar el backend.
test.afterEach(async ({ request }) => {
  await devolverPrestamosDe(request, 'Daniela Ospina')
  await devolverPrestamosDe(request, 'Juan Felipe Cárdenas')
  await devolverPrestamosDe(request, 'Santiago Morales')
  await devolverPrestamosDe(request, 'Ana María Gómez')
})

async function prestarDesdeLaPantalla(page, estudiante, libro, fecha) {
  await page.getByLabel('Estudiante', { exact: true }).selectOption({ label: estudiante })
  await page.getByLabel('Libro', { exact: true }).selectOption({ label: libro })
  await page.getByLabel('Fecha del préstamo').fill(fecha)
  await page.getByRole('button', { name: 'Prestar' }).click()
}

// 3.1 Prestar: el préstamo hecho en la pantalla muestra el aviso con la fecha límite y aparece en la tabla.
test('prestar un libro desde la pantalla muestra el aviso y el préstamo activo', async ({ page }) => {
  await page.goto('/')

  await prestarDesdeLaPantalla(page, 'Daniela Ospina', 'El túnel', '2026-12-01')

  await expect(page.getByRole('status')).toHaveText(
    'Préstamo registrado: El túnel para Daniela Ospina. Fecha límite: 2026-12-08',
  )
  await expect(page.getByTestId('prestamos-activos')).toContainText('Daniela Ospina')
  await expect(page.getByRole('button', { name: 'Devolver El túnel de Daniela Ospina' })).toBeVisible()
})

// 3.2 Límite visible: con 3 préstamos activos, el cuarto se rechaza y el error se muestra en pantalla.
test('el cuarto préstamo de un estudiante muestra el error del límite', async ({ page, request }) => {
  await prestarPorApi(request, 'Juan Felipe Cárdenas', 'Cien años de soledad', '2026-12-01')
  await prestarPorApi(request, 'Juan Felipe Cárdenas', 'Cien años de soledad', '2026-12-01')
  await prestarPorApi(request, 'Juan Felipe Cárdenas', 'Cien años de soledad', '2026-12-01')
  await page.goto('/')

  await prestarDesdeLaPantalla(page, 'Juan Felipe Cárdenas', 'El túnel', '2026-12-02')

  await expect(page.getByRole('alert')).toHaveText('El estudiante ya tiene 3 préstamos activos')
  await expect(page.getByRole('status')).toHaveCount(0)
})