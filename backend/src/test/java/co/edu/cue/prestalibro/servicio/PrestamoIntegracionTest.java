// Parcial individual: el uso de IA está prohibido por las reglas del curso.
package co.edu.cue.prestalibro.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.cue.prestalibro.modelo.Estudiante;
import co.edu.cue.prestalibro.modelo.Libro;
import co.edu.cue.prestalibro.repositorio.EstudianteRepositorio;
import co.edu.cue.prestalibro.repositorio.LibroRepositorio;
import co.edu.cue.prestalibro.repositorio.PrestamoRepositorio;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


@DataJpaTest
@Import({PrestamoServicio.class, CalculadoraMulta.class})
class PrestamoIntegracionTest {

    @Autowired
    private PrestamoServicio servicio;

    @Autowired
    private EstudianteRepositorio estudiantes;

    @Autowired
    private LibroRepositorio libros;

    @Autowired
    private PrestamoRepositorio prestamos;

    @Test
    void prestarGuardaElPrestamoConFechaLimiteASieteDiasYDescuentaUnEjemplar() {
        Estudiante ana = crearEstudiante("Ana María Gómez");
        Libro tunel = crearLibro("El túnel", 2);

        DetallePrestamo prestamo = servicio.prestar(ana.getId(), tunel.getId(), LocalDate.of(2026, 12, 1));

        assertThat(prestamo.fechaLimite()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(prestamo.estado()).isEqualTo("ACTIVO");
        assertThat(prestamos.findById(prestamo.id())).isPresent();
        assertThat(libros.findById(tunel.getId()).orElseThrow().getEjemplaresDisponibles()).isEqualTo(1);
    }

    @Test
    void unEstudianteConTresPrestamosActivosNoPuedePedirUnCuarto() {
        Estudiante carlos = crearEstudiante("Carlos Andrés Pérez");
        Libro cienAnios = crearLibro("Cien años de soledad", 5);
        Libro cleanCode = crearLibro("Clean Code", 1);
        LocalDate fecha = LocalDate.of(2026, 12, 1);
        servicio.prestar(carlos.getId(), cienAnios.getId(), fecha);
        servicio.prestar(carlos.getId(), cienAnios.getId(), fecha);
        servicio.prestar(carlos.getId(), cienAnios.getId(), fecha);

        assertThatThrownBy(() -> servicio.prestar(carlos.getId(), cleanCode.getId(), fecha))
                .isInstanceOf(OperacionNoPermitidaException.class)
                .hasMessage("El estudiante ya tiene 3 préstamos activos");

        assertThat(prestamos.countByEstudianteIdAndFechaDevolucionIsNull(carlos.getId())).isEqualTo(3);
        assertThat(libros.findById(cleanCode.getId()).orElseThrow().getEjemplaresDisponibles()).isEqualTo(1);
    }
    @Test
    void laMultaEsDeMilPorDiaDeRetrasoYNoSuperaElTope() {
        Estudiante laura = crearEstudiante("Laura Valentina Ríos");
        Libro sommerville = crearLibro("Ingeniería de software", 3);
        LocalDate fechaPrestamo = LocalDate.of(2026, 12, 1);
        DetallePrestamo primero = servicio.prestar(laura.getId(), sommerville.getId(), fechaPrestamo);
        DetallePrestamo segundo = servicio.prestar(laura.getId(), sommerville.getId(), fechaPrestamo);

        DetallePrestamo devueltoConRetraso = servicio.devolver(primero.id(), LocalDate.of(2026, 12, 11));
        DetallePrestamo devueltoMuyTarde = servicio.devolver(segundo.id(), LocalDate.of(2027, 1, 15));

        assertThat(devueltoConRetraso.multa()).isEqualTo(3_000);
        assertThat(devueltoConRetraso.estado()).isEqualTo("DEVUELTO");
        assertThat(devueltoMuyTarde.multa()).isEqualTo(20_000);
        assertThat(prestamos.findById(segundo.id()).orElseThrow().getMulta()).isEqualTo(20_000);
    }
    @Test
    void noSePuedeDevolverDosVecesElMismoPrestamo() {
        Estudiante santiago = crearEstudiante("Santiago Morales");
        Libro tunel = crearLibro("El túnel", 3);
        DetallePrestamo prestamo = servicio.prestar(santiago.getId(), tunel.getId(), LocalDate.of(2026, 12, 1));
        servicio.devolver(prestamo.id(), LocalDate.of(2026, 12, 5));

        assertThatThrownBy(() -> servicio.devolver(prestamo.id(), LocalDate.of(2026, 12, 20)))
                .isInstanceOf(OperacionNoPermitidaException.class)
                .hasMessage("El préstamo ya fue devuelto");

        assertThat(prestamos.findById(prestamo.id()).orElseThrow().getFechaDevolucion())
                .isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(libros.findById(tunel.getId()).orElseThrow().getEjemplaresDisponibles()).isEqualTo(3);
    }
        // 1.4 Caso libre: devolver el mismo día de la fecha límite no genera multa y repone el ejemplar.
    @Test
    void devolverElMismoDiaDeLaFechaLimiteNoGeneraMulta() {
        Estudiante daniela = crearEstudiante("Daniela Ospina");
        Libro voragine = crearLibro("La vorágine", 1);
        DetallePrestamo prestamo = servicio.prestar(daniela.getId(), voragine.getId(), LocalDate.of(2026, 12, 1));

        DetallePrestamo devuelto = servicio.devolver(prestamo.id(), LocalDate.of(2026, 12, 8));

        assertThat(devuelto.multa()).isZero();
        assertThat(devuelto.estado()).isEqualTo("DEVUELTO");
        assertThat(libros.findById(voragine.getId()).orElseThrow().getEjemplaresDisponibles()).isEqualTo(1);
    }
    private Estudiante crearEstudiante(String nombre) {
        return estudiantes.save(new Estudiante("cod-" + nombre, nombre));
    }

    private Libro crearLibro(String titulo, int ejemplares) {
        return libros.save(new Libro("isbn-" + titulo, titulo, "Autor de prueba", ejemplares));
    }
}
