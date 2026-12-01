package com.gestoracad.service;

import com.gestoracad.dto.DtoResolucionJustificacion;
import com.gestoracad.entity.Asistencia;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.JustificacionAsistencia;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.repository.RepositorioAsistencia;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioJustificacionAsistencia;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioPortalDocenteImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifica que las operaciones del portal docente respeten el cierre del acta.
 */
@ExtendWith(MockitoExtension.class)
class ServicioPortalDocenteImplTest {

    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioDocente teacherRepository;
    @Mock private RepositorioSeccion sectionRepository;
    @Mock private RepositorioEvaluacion evaluationRepository;
    @Mock private RepositorioAsistencia attendanceRepository;
    @Mock private RepositorioJustificacionAsistencia justificationRepository;
    @Mock private ServicioEvaluacionAcademica evaluationService;
    @Mock private ServicioAuditoria auditService;
    @Mock private ServicioNotificacion notificationService;

    private ServicioPortalDocenteImpl service() {
        return new ServicioPortalDocenteImpl(
                userRepository, teacherRepository, sectionRepository, null,
                evaluationRepository, attendanceRepository, justificationRepository,
                null, null, null, null, null,
                null, null, null, null, null, null,
                evaluationService, auditService, notificationService, null, null, null);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateTeacher() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("carlos", null, List.of()));
        Usuario user = new Usuario();
        user.setId(2L);
        user.setUsername("carlos");
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher()));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
    }

    @Test
    @DisplayName("No permite publicar u ocultar notas con el acta cerrada")
    void publishEvaluationRejectsClosedActa() {
        authenticateTeacher();
        Evaluacion evaluation = new Evaluacion();
        evaluation.setId(10L);
        evaluation.setSection(section());
        when(evaluationRepository.findById(10L)).thenReturn(Optional.of(evaluation));
        doThrow(new ExcepcionApi("El acta está cerrada: no se pueden modificar notas, asistencia ni evaluaciones"))
                .when(evaluationService).validateActaOpen(1L);

        assertThrows(ExcepcionApi.class,
                () -> service().publishEvaluation(10L, true, "127.0.0.1", "JUnit"));
        verify(evaluationRepository, never()).save(any(Evaluacion.class));
        verify(notificationService, never())
                .notificarEstudiantesDeSeccion(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("No permite publicar ni ocultar notas de una evaluación desactivada")
    void publishEvaluationRejectsInactiveEvaluation() {
        authenticateTeacher();
        Evaluacion evaluation = new Evaluacion();
        evaluation.setId(10L);
        evaluation.setSection(section());
        evaluation.setActive(false);
        when(evaluationRepository.findById(10L)).thenReturn(Optional.of(evaluation));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service().publishEvaluation(10L, true, "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("desactivada"));
        verify(evaluationRepository, never()).save(any(Evaluacion.class));
        verify(evaluationService, never()).validateActaOpen(anyLong());
        verify(notificationService, never())
                .notificarEstudiantesDeSeccion(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("No permite resolver una justificación con el acta cerrada")
    void resolveJustificationRejectsClosedActa() {
        authenticateTeacher();
        JustificacionAsistencia justification = new JustificacionAsistencia();
        justification.setId(50L);
        justification.setStatus("PENDIENTE");
        justification.setSection(section());
        justification.setStudent(student());
        Asistencia attendance = new Asistencia();
        attendance.setId(70L);
        attendance.setSection(section());
        attendance.setStudent(student());
        attendance.setDate(LocalDate.of(2026, 6, 1));
        attendance.setStatus("AUSENTE");
        justification.setAttendance(attendance);
        when(justificationRepository.findById(50L)).thenReturn(Optional.of(justification));
        doThrow(new ExcepcionApi("El acta está cerrada: no se pueden modificar notas, asistencia ni evaluaciones"))
                .when(evaluationService).validateActaOpen(1L);

        DtoResolucionJustificacion dto = new DtoResolucionJustificacion();
        dto.setStatus("APROBADA");

        assertThrows(ExcepcionApi.class,
                () -> service().resolveJustification(50L, dto, "127.0.0.1", "JUnit"));
        verify(attendanceRepository, never()).save(any(Asistencia.class));
        verify(justificationRepository, never()).save(any(JustificacionAsistencia.class));
    }

    @Test
    @DisplayName("Rechaza el portal cuando la ficha docente está desactivada")
    void rejectsInactiveTeacherProfile() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("carlos", null, List.of()));
        Usuario user = new Usuario();
        user.setId(2L);
        user.setUsername("carlos");
        Docente teacher = teacher();
        teacher.setActive(false);
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service().getSection(1L));

        assertEquals(403, error.getStatus().value());
        assertTrue(error.getMessage().contains("ficha de docente está desactivada"));
    }

    private static Docente teacher() {
        Docente teacher = new Docente();
        teacher.setId(1L);
        teacher.setUserId(2L);
        teacher.setFirstName("Carlos");
        teacher.setLastName("Santana");
        return teacher;
    }

    private static Estudiante student() {
        Estudiante student = new Estudiante();
        student.setId(5L);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        return student;
    }

    private static Seccion section() {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(2L);
        period.setCode("2026-II");
        Curso course = new Curso();
        course.setId(1L);
        course.setCode("MAT-101");
        course.setName("Matemática I");
        Seccion section = new Seccion();
        section.setId(1L);
        section.setPeriod(period);
        section.setCourse(course);
        section.setCode("A");
        section.setTeacher(teacher());
        return section;
    }
}
