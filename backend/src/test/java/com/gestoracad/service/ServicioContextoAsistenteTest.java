package com.gestoracad.service;

import com.gestoracad.dto.DtoMetricaDashboard;
import com.gestoracad.dto.DtoPeriodoDashboard;
import com.gestoracad.dto.DtoPortalDocente;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoResumenDashboard;
import com.gestoracad.dto.DtoRespuestaAsistente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.repository.RepositorioCarrera;
import com.gestoracad.repository.RepositorioCurso;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioFacultad;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioPeriodoAcademico;
import com.gestoracad.repository.RepositorioSolicitudAcademica;
import com.gestoracad.repository.RepositorioSolicitudDocente;
import com.gestoracad.service.impl.ServicioContextoAsistenteImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Pruebas de las respuestas del asistente con datos vivos por rol.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioContextoAsistenteTest {

    @Mock
    private ServicioPortalAcademico portalService;

    @Mock
    private ServicioResumenDashboard dashboardService;

    @Mock
    private RepositorioCurso courseRepository;

    @Mock
    private RepositorioEstudiante studentRepository;

    @Mock
    private RepositorioDocente teacherRepository;

    @Mock
    private RepositorioMatricula enrollmentRepository;

    @Mock
    private RepositorioPeriodoAcademico periodRepository;

    @Mock
    private RepositorioFacultad facultyRepository;

    @Mock
    private RepositorioCarrera careerRepository;

    @Mock
    private RepositorioSolicitudAcademica studentRequestRepository;

    @Mock
    private RepositorioSolicitudDocente teacherRequestRepository;

    private ServicioContextoAsistenteImpl service() {
        return new ServicioContextoAsistenteImpl(
                portalService, dashboardService, courseRepository,
                studentRepository, teacherRepository, enrollmentRepository,
                periodRepository, facultyRepository, careerRepository,
                studentRequestRepository, teacherRequestRepository);
    }

    private void authenticate(String role, String username) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username, "n/a", List.of(new SimpleGrantedAuthority(role))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private DtoPortalEstudiante student() {
        DtoPortalEstudiante student = new DtoPortalEstudiante();
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega Cárdenas");
        student.setCurrentCycle(6);
        student.setApprovedCredits(92);
        student.setWeightedAverage(new BigDecimal("17.66"));
        student.setCondition("REGULAR");
        student.setPeriodCode("2026-III");
        student.setCareer("Ingeniería de Sistemas e Informática");

        DtoPortalEstudiante.Curso course = new DtoPortalEstudiante.Curso();
        course.setCourseCode("MAT-501");
        course.setSectionCode("A");
        course.setCourseName("Estadística II");
        course.setCredits(4);
        course.setAverage(new BigDecimal("16.50"));
        course.setPresent(12);
        course.setAbsent(1);
        course.setLate(0);
        student.setCourses(List.of(course));
        return student;
    }

    private DtoPortalDocente teacher() {
        DtoPortalDocente teacher = new DtoPortalDocente();
        teacher.setCode("DOC-201402");
        teacher.setName("Carlos Alberto Santana Ríos");
        teacher.setFaculty("Facultad de Ingeniería y Arquitectura");

        DtoPortalDocente.Seccion section = new DtoPortalDocente.Seccion();
        section.setId(1L);
        section.setCourseCode("MAT-101");
        section.setSectionCode("A");
        section.setCourseName("Matemática I");
        section.setPeriodCode("2026-III");
        section.setStudents(14);
        section.setEvaluations(3);
        section.setActaStatus("ABIERTA");
        section.setPendingSubmissions(2);
        section.setPendingJustifications(1);
        section.setSchedule("LUN 08:00-10:00");
        teacher.setSections(List.of(section));
        return teacher;
    }

    private DtoResumenDashboard summary() {
        DtoResumenDashboard summary = new DtoResumenDashboard();
        DtoMetricaDashboard students = new DtoMetricaDashboard();
        students.setTotal(30);
        students.setActivos(30);
        DtoMetricaDashboard teachers = new DtoMetricaDashboard();
        teachers.setTotal(30);
        teachers.setActivos(30);
        DtoMetricaDashboard users = new DtoMetricaDashboard();
        users.setTotal(61);
        users.setActivos(61);
        summary.setEstudiantes(students);
        summary.setDocentes(teachers);
        summary.setUsuarios(users);
        summary.setFacultades(5L);
        summary.setCarreras(7L);

        DtoPeriodoDashboard period = new DtoPeriodoDashboard();
        period.setCodigo("2026-III");
        period.setMatriculas(30L);
        period.setSecciones(12L);
        period.setAvance(45);
        summary.setPeriodo(period);
        return summary;
    }

    @Test
    @DisplayName("El estudiante recibe su promedio real")
    void answersStudentAverage() {
        authenticate("ROLE_ESTUDIANTE", "lucia");
        when(portalService.getStudentSummary()).thenReturn(student());

        Optional<DtoRespuestaAsistente> answer = service().answer("¿Cuál es mi promedio?");

        assertTrue(answer.isPresent());
        assertTrue(answer.get().getAnswer().contains("17.66"));
        assertEquals("CONTEXTO", answer.get().getMode());
    }

    @Test
    @DisplayName("El estudiante recibe sus cursos y asistencia")
    void answersStudentCourses() {
        authenticate("ROLE_ESTUDIANTE", "lucia");
        when(portalService.getStudentSummary()).thenReturn(student());

        Optional<DtoRespuestaAsistente> courses = service().answer("¿Qué cursos tengo?");
        assertTrue(courses.isPresent());
        assertTrue(courses.get().getAnswer().contains("MAT-501"));
        assertTrue(courses.get().getAnswer().contains("Estadística II"));

        Optional<DtoRespuestaAsistente> attendance = service().answer("¿Cómo está mi asistencia?");
        assertTrue(attendance.isPresent());
        assertTrue(attendance.get().getAnswer().contains("92 % de asistencia"));
    }

    @Test
    @DisplayName("El docente recibe sus pendientes reales")
    void answersTeacherPending() {
        authenticate("ROLE_DOCENTE", "carlos");
        when(portalService.getTeacherSummary()).thenReturn(teacher());

        Optional<DtoRespuestaAsistente> answer = service().answer("¿Qué pendientes tengo?");

        assertTrue(answer.isPresent());
        assertTrue(answer.get().getAnswer().contains("2 entrega"));
        assertTrue(answer.get().getAnswer().contains("1 justificación"));
        assertTrue(answer.get().getAnswer().contains("MAT-101-A"));
    }

    @Test
    @DisplayName("El administrador recibe totales institucionales")
    void answersAdminTotals() {
        authenticate("ROLE_UNIVERSIDAD", "admin");
        when(dashboardService.getSummary()).thenReturn(summary());
        when(courseRepository.countByActiveTrue()).thenReturn(94L);
        when(facultyRepository.countByActiveTrue()).thenReturn(5L);
        when(careerRepository.countByActiveTrue()).thenReturn(7L);

        Optional<DtoRespuestaAsistente> students = service().answer("¿Cuántos estudiantes hay?");
        assertTrue(students.isPresent());
        assertTrue(students.get().getAnswer().contains("30"));

        Optional<DtoRespuestaAsistente> totals = service().answer("Dame el resumen institucional");
        assertTrue(totals.isPresent());
        assertTrue(totals.get().getAnswer().contains("Facultades: 5"));
        assertTrue(totals.get().getAnswer().contains("Cursos activos: 94"));
    }

    @Test
    @DisplayName("El administrador ve qué alumnos faltan matricular")
    void answersStudentsWithoutEnrollment() {
        authenticate("ROLE_UNIVERSIDAD", "admin");
        when(dashboardService.getSummary()).thenReturn(summary());

        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(1L);
        period.setCode("2026-III");
        when(periodRepository.findFirstByCurrentTrueAndActiveTrue()).thenReturn(Optional.of(period));
        when(enrollmentRepository.countDistinctActiveStudentsByPeriod(1L)).thenReturn(29L);
        when(studentRepository.countByActiveTrue()).thenReturn(30L);

        Estudiante student = new Estudiante();
        student.setCode("2026-040020");
        student.setFirstName("Emilio Andrés");
        student.setLastName("Cabrera Mendoza");
        student.setCurrentCycle(1);
        when(studentRepository.findActiveWithoutEnrollmentInPeriod(1L)).thenReturn(List.of(student));

        Optional<DtoRespuestaAsistente> answer =
                service().answer("¿Qué alumnos faltan matricular?");

        assertTrue(answer.isPresent());
        assertTrue(answer.get().getAnswer().contains("Faltan matricular 1"));
        assertTrue(answer.get().getAnswer().contains("2026-040020"));
        assertTrue(answer.get().getAnswer().contains("Emilio Andrés Cabrera Mendoza"));
    }

    @Test
    @DisplayName("El saludo se adapta al portal del usuario")
    void answersRoleAwareGreeting() {
        authenticate("ROLE_ESTUDIANTE", "lucia");

        Optional<DtoRespuestaAsistente> answer = service().answer("Hola");

        assertTrue(answer.isPresent());
        assertTrue(answer.get().getAnswer().contains("portal del estudiante"));
        assertTrue(answer.get().getAnswer().contains("promedio"));
    }

    @Test
    @DisplayName("Una consulta ajena al portal se deja a la base de conocimiento")
    void skipsUnrelatedQuestion() {
        authenticate("ROLE_ESTUDIANTE", "lucia");

        Optional<DtoRespuestaAsistente> answer = service().answer("¿Qué es la fotosíntesis?");

        assertFalse(answer.isPresent());
    }
}
