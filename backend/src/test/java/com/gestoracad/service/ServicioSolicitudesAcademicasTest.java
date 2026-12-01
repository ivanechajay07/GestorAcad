package com.gestoracad.service;

import com.gestoracad.dto.DtoResolucionSolicitud;
import com.gestoracad.dto.DtoSolicitudAcademica;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.SolicitudAcademica;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.mapper.MapeadorSolicitudAcademica;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioSolicitudAcademica;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioSolicitudesAcademicasImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas del efecto académico aplicado al aprobar solicitudes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioSolicitudesAcademicasTest {

    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private RepositorioSeccion sectionRepository;
    @Mock private RepositorioSolicitudAcademica requestRepository;
    @Mock private ServicioAuditoria auditService;
    @Mock private ServicioNotificacion notificationService;

    private ServicioSolicitudesAcademicasImpl service;
    private PeriodoAcademico period;
    private Curso course;
    private Seccion currentSection;
    private Seccion targetSection;
    private Estudiante student;
    private SolicitudAcademica request;

    @BeforeEach
    void setUp() {
        service = new ServicioSolicitudesAcademicasImpl(userRepository, studentRepository,
                enrollmentRepository, sectionRepository, requestRepository,
                new MapeadorSolicitudAcademica(), auditService, notificationService);

        period = new PeriodoAcademico();
        period.setId(1L);
        period.setCode("2026-II");
        period.setName("Periodo 2026-II");
        period.setCurrent(true);
        period.setActive(true);

        course = new Curso();
        course.setId(2L);
        course.setCode("MAT-101");
        course.setName("Matemática I");
        course.setCredits(4);
        course.setActive(true);

        currentSection = section(3L, "A", course, period, 30);
        targetSection = section(4L, "B", course, period, 30);

        student = new Estudiante();
        student.setId(1L);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        student.setEnrollmentStatus("MATRICULADO");
        student.setActive(true);

        request = new SolicitudAcademica();
        request.setId(100L);
        request.setStudent(student);
        request.setSection(currentSection);
        request.setStatus("PENDIENTE");
        request.setReason("Motivo registrado por el estudiante");
        request.setActive(true);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("coordinador", "N/A", List.of()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Seccion section(Long id, String code, Curso course, PeriodoAcademico period, int capacity) {
        Seccion section = new Seccion();
        section.setId(id);
        section.setCode(code);
        section.setCourse(course);
        section.setPeriod(period);
        section.setCapacity(capacity);
        section.setActive(true);
        return section;
    }

    private Matricula enrollment(Long id, Seccion section) {
        Matricula enrollment = new Matricula();
        enrollment.setId(id);
        enrollment.setStudent(student);
        enrollment.setSection(section);
        enrollment.setStatus("MATRICULADO");
        enrollment.setActive(true);
        return enrollment;
    }

    private DtoResolucionSolicitud resolution(String status) {
        DtoResolucionSolicitud dto = new DtoResolucionSolicitud();
        dto.setStatus(status);
        return dto;
    }

    private void stubPendingRequest() {
        when(requestRepository.findById(100L)).thenReturn(Optional.of(request));
    }

    private void stubRequestSave() {
        when(requestRepository.save(any(SolicitudAcademica.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Retiro aprobado marca la matrícula como RETIRADO y actualiza la ficha")
    void approvedWithdrawalMarksEnrollmentAndStudentStatus() {
        request.setType("RETIRO_CURSO");
        Matricula current = enrollment(50L, currentSection);
        stubPendingRequest();
        when(enrollmentRepository.findByStudentIdAndSectionId(1L, 3L)).thenReturn(Optional.of(current));
        when(enrollmentRepository.save(any(Matricula.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(enrollmentRepository.countActiveByStudentIdAndPeriodId(1L, 1L)).thenReturn(0L);
        when(studentRepository.save(any(Estudiante.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        stubRequestSave();

        DtoSolicitudAcademica result = service.resolve(100L, resolution("APROBADA"),
                "127.0.0.1", "junit");

        assertEquals("APROBADA", request.getStatus());
        assertEquals("RETIRADO", current.getStatus());
        assertFalse(current.isActive());
        assertNotNull(current.getDeletedAt());
        assertTrue(current.getObservation().startsWith("Retiro aprobado:"));
        assertEquals("PENDIENTE", student.getEnrollmentStatus());
        assertNotNull(result);
        assertEquals("Matrícula retirada", result.getResponse());
        verify(studentRepository).save(student);
    }

    @Test
    @DisplayName("Cambio aprobado sin sección destino falla y no cambia el estado de la solicitud")
    void approvedSectionChangeWithoutTargetFails() {
        request.setType("CAMBIO_SECCION");
        stubPendingRequest();

        ExcepcionApi error = assertThrows(ExcepcionApi.class, () -> service.resolve(100L,
                resolution("APROBADA"), "127.0.0.1", "junit"));

        assertEquals("Selecciona la sección destino para aprobar el cambio", error.getMessage());
        assertEquals("PENDIENTE", request.getStatus());
        verifyNoInteractions(enrollmentRepository);
        verify(requestRepository, never()).save(any(SolicitudAcademica.class));
    }

    @Test
    @DisplayName("Cambio aprobado con destino válido retira la matrícula actual y crea la nueva")
    void approvedSectionChangeMovesEnrollment() {
        request.setType("CAMBIO_SECCION");
        student.setEnrollmentStatus("PENDIENTE");
        Matricula current = enrollment(50L, currentSection);
        stubPendingRequest();
        when(sectionRepository.findById(4L)).thenReturn(Optional.of(targetSection));
        when(enrollmentRepository.countActiveBySectionId(4L)).thenReturn(0L);
        when(enrollmentRepository.findByStudentIdAndSectionId(1L, 4L)).thenReturn(Optional.empty());
        when(enrollmentRepository.findByStudentIdAndSectionId(1L, 3L)).thenReturn(Optional.of(current));
        when(enrollmentRepository.save(any(Matricula.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(studentRepository.save(any(Estudiante.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        stubRequestSave();
        DtoResolucionSolicitud dto = resolution("APROBADA");
        dto.setTargetSectionId(4L);
        dto.setResponse("Aprobado por coordinación.");

        DtoSolicitudAcademica result = service.resolve(100L, dto, "127.0.0.1", "junit");

        assertEquals("RETIRADO", current.getStatus());
        assertFalse(current.isActive());

        ArgumentCaptor<Matricula> captor = ArgumentCaptor.forClass(Matricula.class);
        verify(enrollmentRepository, times(2)).save(captor.capture());
        Matricula created = captor.getAllValues().stream()
                .filter(item -> item.getSection() != null && item.getSection().getId().equals(4L))
                .findFirst()
                .orElseThrow();
        assertEquals("MATRICULADO", created.getStatus());
        assertTrue(created.isActive());
        assertNotNull(created.getEnrollmentDate());
        assertEquals("Cambio de sección aprobado desde A", created.getObservation());

        assertEquals("MATRICULADO", student.getEnrollmentStatus());
        assertEquals("APROBADA", request.getStatus());
        assertEquals(4L, request.getTargetSection().getId());
        assertNotNull(result);
        assertTrue(result.getResponse().startsWith("Aprobado por coordinación."));
        assertTrue(result.getResponse().contains("Matrícula actualizada"));
        assertEquals(4L, result.getTargetSectionId());
        assertEquals("B", result.getTargetSectionCode());
        assertEquals("MAT-101", result.getTargetCourseCode());
    }

    @Test
    @DisplayName("Cambio aprobado hacia una sección de otro curso falla")
    void approvedSectionChangeWithDifferentCourseFails() {
        request.setType("CAMBIO_SECCION");
        Curso otherCourse = new Curso();
        otherCourse.setId(9L);
        otherCourse.setCode("FIS-101");
        otherCourse.setName("Física I");
        otherCourse.setCredits(4);
        targetSection.setCourse(otherCourse);
        stubPendingRequest();
        when(sectionRepository.findById(4L)).thenReturn(Optional.of(targetSection));
        DtoResolucionSolicitud dto = resolution("APROBADA");
        dto.setTargetSectionId(4L);

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.resolve(100L, dto, "127.0.0.1", "junit"));

        assertEquals("La sección destino debe pertenecer al mismo curso y periodo", error.getMessage());
        assertEquals("PENDIENTE", request.getStatus());
        verify(enrollmentRepository, never()).save(any(Matricula.class));
    }

    @Test
    @DisplayName("Cambio aprobado hacia una sección sin cupo falla")
    void approvedSectionChangeWithoutCapacityFails() {
        request.setType("CAMBIO_SECCION");
        targetSection.setCapacity(1);
        stubPendingRequest();
        when(sectionRepository.findById(4L)).thenReturn(Optional.of(targetSection));
        when(enrollmentRepository.countActiveBySectionId(4L)).thenReturn(1L);
        DtoResolucionSolicitud dto = resolution("APROBADA");
        dto.setTargetSectionId(4L);

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.resolve(100L, dto, "127.0.0.1", "junit"));

        assertTrue(error.getMessage().contains("no tiene cupo disponible"));
        assertEquals("PENDIENTE", request.getStatus());
        verify(enrollmentRepository, never()).save(any(Matricula.class));
    }

    @Test
    @DisplayName("Rechazo no ejecuta efectos sobre la matrícula")
    void rejectionDoesNotApplyEnrollmentEffects() {
        request.setType("RETIRO_CURSO");
        stubPendingRequest();
        stubRequestSave();
        DtoResolucionSolicitud dto = resolution("RECHAZADA");
        dto.setResponse("No procede el retiro.");

        DtoSolicitudAcademica result = service.resolve(100L, dto, "127.0.0.1", "junit");

        assertEquals("RECHAZADA", request.getStatus());
        assertEquals("No procede el retiro.", result.getResponse());
        verifyNoInteractions(enrollmentRepository);
        verify(studentRepository, never()).save(any(Estudiante.class));
    }

    @Test
    @DisplayName("Una solicitud OTRO aprobada no toca la matrícula")
    void approvedOtherRequestDoesNotTouchEnrollment() {
        request.setType("OTRO");
        request.setSection(null);
        stubPendingRequest();
        stubRequestSave();

        DtoSolicitudAcademica result = service.resolve(100L, resolution("APROBADA"),
                "127.0.0.1", "junit");

        assertEquals("APROBADA", request.getStatus());
        assertNull(result.getResponse());
        verifyNoInteractions(enrollmentRepository);
        verify(studentRepository, never()).save(any(Estudiante.class));
    }

    @Test
    @DisplayName("Las solicitudes rechazan a un estudiante con ficha desactivada")
    void requestsRejectInactiveStudentProfile() {
        student.setActive(false);
        Usuario user = new Usuario();
        user.setId(1L);
        user.setUsername("lucia");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("lucia", "N/A", List.of()));
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        ExcepcionApi error = assertThrows(ExcepcionApi.class, () -> service.getStudentRequests());

        assertEquals(403, error.getStatus().value());
        assertTrue(error.getMessage().contains("ficha de estudiante está desactivada"));
    }
}
