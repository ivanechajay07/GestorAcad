package com.gestoracad.service;

import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoCambioNotaRequest;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoRectificacionActaRequest;
import com.gestoracad.dto.DtoResolucionRevisionNota;
import com.gestoracad.dto.DtoResolucionSolicitudDocente;
import com.gestoracad.dto.DtoRevisionNotaRequest;
import com.gestoracad.dto.DtoSolicitudDocente;
import com.gestoracad.entity.Acta;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.SolicitudDocente;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.repository.RepositorioActa;
import com.gestoracad.repository.RepositorioCalificacion;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioSolicitudDocente;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioSolicitudesDocenteImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioSolicitudesDocenteTest {

    @Mock private RepositorioSolicitudDocente requestRepository;
    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioDocente teacherRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioSeccion sectionRepository;
    @Mock private RepositorioEvaluacion evaluationRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private RepositorioCalificacion gradeRepository;
    @Mock private RepositorioActa actaRepository;
    @Mock private ServicioEvaluacionAcademica evaluationService;
    @Mock private ServicioNotificacion notificationService;
    @Mock private ServicioAuditoria auditService;

    @InjectMocks private ServicioSolicitudesDocenteImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void docenteSolicitaCambioDeNotaYSeRegistraPendiente() {
        authenticate("carlos");
        mockTeacherSession();
        when(evaluationRepository.findById(10L)).thenReturn(Optional.of(evaluation("CERRADA")));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
        when(enrollmentRepository.findByStudentIdAndSectionId(5L, 1L))
                .thenReturn(Optional.of(enrollment(student())));
        when(requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                "CAMBIO_NOTA", 10L, 5L, "PENDIENTE")).thenReturn(false);
        when(gradeRepository.findByEvaluationIdAndStudentId(10L, 5L))
                .thenReturn(Optional.of(grade(new BigDecimal("12.00"))));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> {
            SolicitudDocente request = invocation.getArgument(0);
            request.setId(99L);
            return request;
        });

        DtoCambioNotaRequest dto = new DtoCambioNotaRequest();
        dto.setNewScore(new BigDecimal("16.00"));
        dto.setReason("Revisión de la rúbrica aplicada.");

        DtoSolicitudDocente result = service.createGradeChange(10L, 5L, dto, "127.0.0.1", "junit");

        assertEquals("CAMBIO_NOTA", result.getType());
        assertEquals("PENDIENTE", result.getStatus());
        assertEquals(new BigDecimal("12.00"), result.getOldScore());
        assertEquals(new BigDecimal("16.00"), result.getNewScore());
        assertEquals("Lucía Vega", result.getStudentName());
    }

    @Test
    void noPermiteCambioIgualALaNotaActual() {
        authenticate("carlos");
        mockTeacherSession();
        when(evaluationRepository.findById(10L)).thenReturn(Optional.of(evaluation("ABIERTA")));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
        when(enrollmentRepository.findByStudentIdAndSectionId(5L, 1L))
                .thenReturn(Optional.of(enrollment(student())));
        when(requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                "CAMBIO_NOTA", 10L, 5L, "PENDIENTE")).thenReturn(false);
        when(gradeRepository.findByEvaluationIdAndStudentId(10L, 5L))
                .thenReturn(Optional.of(grade(new BigDecimal("16.00"))));

        DtoCambioNotaRequest dto = new DtoCambioNotaRequest();
        dto.setNewScore(new BigDecimal("16.00"));
        dto.setReason("Sin cambios reales.");

        assertThrows(ExcepcionApi.class, () -> service.createGradeChange(10L, 5L, dto, "127.0.0.1", "junit"));
        verify(requestRepository, never()).save(any(SolicitudDocente.class));
    }

    @Test
    void coordinacionApruebaCambioDeNotaYActualizaCalificacion() {
        Calificacion grade = grade(new BigDecimal("12.00"));
        SolicitudDocente request = gradeChangeRequest(new BigDecimal("18.00"));
        when(requestRepository.findById(99L)).thenReturn(Optional.of(request));
        when(evaluationService.getActa(1L)).thenReturn(acta("ABIERTA"));
        when(gradeRepository.findByEvaluationIdAndStudentId(10L, 5L)).thenReturn(Optional.of(grade));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionSolicitudDocente dto = new DtoResolucionSolicitudDocente();
        dto.setApprove(true);
        dto.setResponse("Procede la corrección.");

        DtoSolicitudDocente result = service.resolveRequest(99L, dto, "127.0.0.1", "junit");

        assertEquals("APROBADA", result.getStatus());
        assertEquals(new BigDecimal("18.00"), grade.getScore());
        verify(gradeRepository).save(grade);
        verify(notificationService).notificarEstudiante(any(Estudiante.class), eq("NOTA"), anyString(), anyString(), anyString());
        verify(notificationService).notificarDocente(any(Docente.class), eq("SOLICITUD"), anyString(), anyString(), anyString());
    }

    @Test
    void coordinacionApruebaCambioDeNotaConActaCerradaYLaRecalcula() {
        Calificacion grade = grade(new BigDecimal("12.00"));
        SolicitudDocente request = gradeChangeRequest(new BigDecimal("19.00"));
        when(requestRepository.findById(99L)).thenReturn(Optional.of(request));
        when(evaluationService.getActa(1L)).thenReturn(acta("CERRADA"));
        DtoActa reclosed = acta("CERRADA");
        reclosed.setSectionId(1L);
        reclosed.setPeriodCode("2026-II");
        reclosed.setCourseCode("MAT-101");
        reclosed.setSectionCode("A");
        reclosed.getDetails().add(actaDetail(5L, "2023-010482", "Lucía Vega", new BigDecimal("19.00"), true, 4));
        when(evaluationService.closeActa(eq(1L), anyString(), anyString())).thenReturn(reclosed);
        Acta actaEntity = new Acta();
        actaEntity.setId(1L);
        when(actaRepository.findBySectionId(1L)).thenReturn(Optional.of(actaEntity));
        when(actaRepository.save(any(Acta.class))).thenAnswer((invocation) -> invocation.getArgument(0));
        when(gradeRepository.findByEvaluationIdAndStudentId(10L, 5L)).thenReturn(Optional.of(grade));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionSolicitudDocente dto = new DtoResolucionSolicitudDocente();
        dto.setApprove(true);

        DtoSolicitudDocente result = service.resolveRequest(99L, dto, "127.0.0.1", "junit");

        assertEquals("APROBADA", result.getStatus());
        assertEquals(new BigDecimal("19.00"), grade.getScore());
        verify(evaluationService).reopenActa(eq(1L), anyString(), anyString(), anyString());
        verify(evaluationService).closeActa(eq(1L), anyString(), anyString());
        assertEquals(64, actaEntity.getSignatureHash().length());
    }

    @Test
    void coordinacionRechazaSolicitudSinModificarNota() {
        SolicitudDocente request = gradeChangeRequest(new BigDecimal("18.00"));
        when(requestRepository.findById(99L)).thenReturn(Optional.of(request));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionSolicitudDocente dto = new DtoResolucionSolicitudDocente();
        dto.setApprove(false);
        dto.setResponse("No hay sustento suficiente.");

        DtoSolicitudDocente result = service.resolveRequest(99L, dto, "127.0.0.1", "junit");

        assertEquals("RECHAZADA", result.getStatus());
        verify(gradeRepository, never()).save(any(Calificacion.class));
        verify(evaluationService, never()).reopenActa(any(), anyString(), anyString(), anyString());
        verify(notificationService).notificarEstudiante(any(Estudiante.class), eq("NOTA"),
                eq("Cambio de nota rechazado"), eq("No hay sustento suficiente."), anyString());
    }

    @Test
    void coordinacionApruebaCambioConOrigenYNotificaResultadoFinal() {
        authenticate("coordinacion");
        Calificacion grade = grade(new BigDecimal("12.00"));
        SolicitudDocente review = gradeReviewRequest();
        review.setStatus("APROBADA");
        SolicitudDocente request = gradeChangeRequest(new BigDecimal("18.00"));
        request.setOrigin(review);
        when(requestRepository.findById(99L)).thenReturn(Optional.of(request));
        when(evaluationService.getActa(1L)).thenReturn(acta("ABIERTA"));
        when(gradeRepository.findByEvaluationIdAndStudentId(10L, 5L)).thenReturn(Optional.of(grade));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionSolicitudDocente dto = new DtoResolucionSolicitudDocente();
        dto.setApprove(true);
        dto.setResponse("Procede la corrección.");

        DtoSolicitudDocente result = service.resolveRequest(99L, dto, "127.0.0.1", "junit");

        assertEquals("APROBADA", result.getStatus());
        assertEquals("APROBADA", review.getStatus());
        assertEquals("Procede la corrección. Aprobada por coordinación. Nota actualizada.",
                review.getResponse());
        assertEquals("coordinacion", review.getReviewedBy());
        assertNotNull(review.getReviewedAt());
        verify(notificationService).notificarEstudiante(any(Estudiante.class), eq("NOTA"),
                eq("Revisión de nota aprobada por coordinación"), anyString(), anyString());
    }

    @Test
    void coordinacionRechazaCambioConOrigenYActualizaRevision() {
        authenticate("coordinacion");
        SolicitudDocente review = gradeReviewRequest();
        review.setStatus("APROBADA");
        SolicitudDocente request = gradeChangeRequest(new BigDecimal("18.00"));
        request.setOrigin(review);
        when(requestRepository.findById(99L)).thenReturn(Optional.of(request));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionSolicitudDocente dto = new DtoResolucionSolicitudDocente();
        dto.setApprove(false);
        dto.setResponse("La revisión no tiene sustento suficiente.");

        DtoSolicitudDocente result = service.resolveRequest(99L, dto, "127.0.0.1", "junit");

        assertEquals("RECHAZADA", result.getStatus());
        assertEquals("RECHAZADA", review.getStatus());
        assertEquals("La revisión no tiene sustento suficiente.", review.getResponse());
        assertEquals("coordinacion", review.getReviewedBy());
        assertNotNull(review.getReviewedAt());
        verify(notificationService).notificarEstudiante(any(Estudiante.class), eq("NOTA"),
                eq("Revisión de nota rechazada por coordinación"),
                eq("La revisión no tiene sustento suficiente."), anyString());
    }

    @Test
    void docenteSolicitaRectificacionDeActaCerrada() {
        authenticate("carlos");
        mockTeacherSession();
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
        when(evaluationService.getActa(1L)).thenReturn(acta("CERRADA"));
        when(requestRepository.existsByTypeAndSectionIdAndStatusAndActiveTrue("RECTIFICACION_ACTA", 1L, "PENDIENTE"))
                .thenReturn(false);
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> {
            SolicitudDocente request = invocation.getArgument(0);
            request.setId(77L);
            return request;
        });

        DtoRectificacionActaRequest dto = new DtoRectificacionActaRequest();
        dto.setReason("Se omitió una evaluación recuperada.");

        DtoSolicitudDocente result = service.createActaRectification(1L, dto, "127.0.0.1", "junit");

        assertEquals("RECTIFICACION_ACTA", result.getType());
        assertEquals("PENDIENTE", result.getStatus());
        assertEquals("MAT-101-A", result.getCourseCode() + "-" + result.getSectionCode());
    }

    @Test
    void listadoDeSolicitudesMapeaDatosDeSeccionYDocente() {
        SolicitudDocente request = gradeChangeRequest(new BigDecimal("18.00"));
        when(requestRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(request));

        List<DtoSolicitudDocente> result = service.listRequests();

        assertEquals(1, result.size());
        assertEquals("Carlos Santana", result.get(0).getTeacherName());
        assertEquals("2026-II", result.get(0).getPeriodCode());
    }

    @Test
    void coordinacionApruebaCierreDeActaYFirmaConHash() {
        authenticate("coordinacion");
        SolicitudDocente request = actClosureRequest();
        when(requestRepository.findById(77L)).thenReturn(Optional.of(request));

        DtoActa closedActa = acta("CERRADA");
        closedActa.setPeriodCode("2026-II");
        closedActa.setCourseCode("MAT-101");
        closedActa.setSectionCode("A");
        closedActa.getDetails().add(actaDetail(5L, "2023-010482", "Lucía Vega", new BigDecimal("15.00"), true, 4));
        when(evaluationService.closeActa(eq(1L), anyString(), anyString())).thenReturn(closedActa);

        Acta entity = new Acta();
        entity.setId(1L);
        when(actaRepository.findBySectionId(1L)).thenReturn(Optional.of(entity));
        when(actaRepository.save(any(Acta.class))).thenAnswer((invocation) -> invocation.getArgument(0));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionSolicitudDocente dto = new DtoResolucionSolicitudDocente();
        dto.setApprove(true);
        dto.setResponse("Cierre conforme.");

        DtoSolicitudDocente result = service.resolveRequest(77L, dto, "127.0.0.1", "junit");

        assertEquals("APROBADA", result.getStatus());
        assertEquals(64, entity.getSignatureHash().length());
        assertEquals("coordinacion", entity.getSignedBy());
        assertNotNull(entity.getSignedAt());
        verify(evaluationService).closeActa(eq(1L), anyString(), anyString());
        verify(actaRepository).save(entity);
    }

    @Test
    void cerrarActaFirmadaDevuelveHashYFirmante() {
        authenticate("coordinacion");
        DtoActa closedActa = acta("CERRADA");
        closedActa.setPeriodCode("2026-II");
        closedActa.setCourseCode("MAT-101");
        closedActa.setSectionCode("A");
        when(evaluationService.closeActa(eq(1L), anyString(), anyString())).thenReturn(closedActa);

        Acta entity = new Acta();
        entity.setId(1L);
        when(actaRepository.findBySectionId(1L)).thenReturn(Optional.of(entity));
        when(actaRepository.save(any(Acta.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoActa result = service.cerrarActaFirmada(1L, "127.0.0.1", "junit");

        assertNotNull(result.getSignatureHash());
        assertEquals(64, result.getSignatureHash().length());
        assertEquals("coordinacion", result.getSignedBy());
        assertNotNull(result.getSignedAt());
    }

    @Test
    void docenteConFichaInactivaNoPuedeCrearSolicitud() {
        authenticate("carlos");
        Docente inactive = teacher();
        inactive.setActive(false);
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user()));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(inactive));

        DtoCambioNotaRequest dto = new DtoCambioNotaRequest();
        dto.setNewScore(new BigDecimal("16.00"));
        dto.setReason("Revisión de la rúbrica aplicada.");

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.createGradeChange(10L, 5L, dto, "127.0.0.1", "junit"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verify(requestRepository, never()).save(any(SolicitudDocente.class));
    }

    @Test
    void estudianteConFichaInactivaNoPuedeSolicitarRevision() {
        authenticate("lucia");
        Estudiante inactive = student();
        inactive.setActive(false);
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(studentUser()));
        when(studentRepository.findByUserId(3L)).thenReturn(Optional.of(inactive));

        DtoRevisionNotaRequest dto = new DtoRevisionNotaRequest();
        dto.setReason("Revisar la calificación.");

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.createReviewRequest(10L, dto, "127.0.0.1", "junit"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verify(requestRepository, never()).save(any(SolicitudDocente.class));
    }

    @Test
    void coordinacionRechazaCierreDeActaYNoLaCierra() {
        authenticate("coordinacion");
        SolicitudDocente request = actClosureRequest();
        when(requestRepository.findById(77L)).thenReturn(Optional.of(request));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionSolicitudDocente dto = new DtoResolucionSolicitudDocente();
        dto.setApprove(false);
        dto.setResponse("Faltan notas por consolidar.");

        DtoSolicitudDocente result = service.resolveRequest(77L, dto, "127.0.0.1", "junit");

        assertEquals("RECHAZADA", result.getStatus());
        verify(evaluationService, never()).closeActa(any(), anyString(), anyString());
        verify(actaRepository, never()).save(any(Acta.class));
    }

    @Test
    void docenteSolicitaCierreDeActaConPesosCompletos() {
        authenticate("carlos");
        mockTeacherSession();
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
        when(evaluationService.getActa(1L)).thenReturn(acta("ABIERTA"));
        DtoLibroNotas book = new DtoLibroNotas();
        book.setEvaluationCount(1);
        book.setTotalWeight(new BigDecimal("100"));
        when(evaluationService.getGradebook(1L)).thenReturn(book);
        when(requestRepository.existsByTypeAndSectionIdAndStatusAndActiveTrue("CIERRE_ACTA", 1L, "PENDIENTE"))
                .thenReturn(false);
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> {
            SolicitudDocente item = invocation.getArgument(0);
            item.setId(77L);
            return item;
        });

        DtoRectificacionActaRequest dto = new DtoRectificacionActaRequest();
        dto.setReason("Notas consolidadas y acta lista para cierre.");

        DtoSolicitudDocente result = service.createActaClosureRequest(1L, dto, "127.0.0.1", "junit");

        assertEquals("CIERRE_ACTA", result.getType());
        assertEquals("PENDIENTE", result.getStatus());
        assertEquals("MAT-101-A", result.getCourseCode() + "-" + result.getSectionCode());
    }

    @Test
    void noPermiteSolicitarCierreConPesoIncompleto() {
        authenticate("carlos");
        mockTeacherSession();
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
        when(evaluationService.getActa(1L)).thenReturn(acta("ABIERTA"));
        DtoLibroNotas book = new DtoLibroNotas();
        book.setEvaluationCount(1);
        book.setTotalWeight(new BigDecimal("90"));
        when(evaluationService.getGradebook(1L)).thenReturn(book);

        DtoRectificacionActaRequest dto = new DtoRectificacionActaRequest();
        dto.setReason("Cierre del periodo académico.");

        assertThrows(ExcepcionApi.class,
                () -> service.createActaClosureRequest(1L, dto, "127.0.0.1", "junit"));
        verify(requestRepository, never()).save(any(SolicitudDocente.class));
    }

    @Test
    void estudianteSolicitaRevisionDeNotaPublicada() {
        authenticate("lucia");
        mockStudentSession();
        when(evaluationRepository.findById(10L)).thenReturn(Optional.of(evaluation("ABIERTA")));
        when(enrollmentRepository.findByStudentIdAndSectionId(5L, 1L))
                .thenReturn(Optional.of(enrollment(student())));
        when(gradeRepository.findByEvaluationIdAndStudentId(10L, 5L))
                .thenReturn(Optional.of(grade(new BigDecimal("12.00"))));
        when(requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                "REVISION_NOTA", 10L, 5L, "PENDIENTE")).thenReturn(false);
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> {
            SolicitudDocente item = invocation.getArgument(0);
            item.setId(99L);
            return item;
        });

        DtoRevisionNotaRequest dto = new DtoRevisionNotaRequest();
        dto.setReason("La rúbrica no coincide con la nota registrada.");

        DtoSolicitudDocente result = service.createReviewRequest(10L, dto, "127.0.0.1", "junit");

        assertEquals("REVISION_NOTA", result.getType());
        assertEquals("PENDIENTE", result.getStatus());
        assertEquals(new BigDecimal("12.00"), result.getOldScore());
        assertNull(result.getNewScore());
        assertEquals("Carlos Santana", result.getTeacherName());
        verify(notificationService).notificarDocente(any(Docente.class), eq("SOLICITUD"), anyString(), anyString(), anyString());
    }

    @Test
    void estudianteNoPuedeDuplicarRevisionPendiente() {
        authenticate("lucia");
        mockStudentSession();
        when(evaluationRepository.findById(10L)).thenReturn(Optional.of(evaluation("ABIERTA")));
        when(enrollmentRepository.findByStudentIdAndSectionId(5L, 1L))
                .thenReturn(Optional.of(enrollment(student())));
        when(gradeRepository.findByEvaluationIdAndStudentId(10L, 5L))
                .thenReturn(Optional.of(grade(new BigDecimal("12.00"))));
        when(requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                "REVISION_NOTA", 10L, 5L, "PENDIENTE")).thenReturn(true);

        DtoRevisionNotaRequest dto = new DtoRevisionNotaRequest();
        dto.setReason("No estoy de acuerdo con la calificación.");

        assertThrows(ExcepcionApi.class,
                () -> service.createReviewRequest(10L, dto, "127.0.0.1", "junit"));
        verify(requestRepository, never()).save(any(SolicitudDocente.class));
    }

    @Test
    void estudianteNoPuedeSolicitarRevisionDeEvaluacionNoPublicada() {
        authenticate("lucia");
        mockStudentSession();
        Evaluacion unpublished = evaluation("ABIERTA");
        unpublished.setPublished(false);
        when(evaluationRepository.findById(10L)).thenReturn(Optional.of(unpublished));

        DtoRevisionNotaRequest dto = new DtoRevisionNotaRequest();
        dto.setReason("Revisar la calificación.");

        assertThrows(ExcepcionApi.class,
                () -> service.createReviewRequest(10L, dto, "127.0.0.1", "junit"));
        verify(requestRepository, never()).save(any(SolicitudDocente.class));
    }

    @Test
    void docenteApruebaRevisionYCreaCambioDeNotaSinModificarLaNota() {
        authenticate("carlos");
        mockTeacherSession();
        SolicitudDocente review = gradeReviewRequest();
        when(requestRepository.findById(99L)).thenReturn(Optional.of(review));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
        when(requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                "CAMBIO_NOTA", 10L, 5L, "PENDIENTE")).thenReturn(false);
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> {
            SolicitudDocente item = invocation.getArgument(0);
            if (item.getId() == null) item.setId(88L);
            return item;
        });

        DtoResolucionRevisionNota dto = new DtoResolucionRevisionNota();
        dto.setApprove(true);
        dto.setNewScore(new BigDecimal("16.00"));
        dto.setResponse("La rúbrica respalda la corrección.");

        DtoSolicitudDocente result = service.resolveGradeReview(99L, dto, "127.0.0.1", "junit");

        assertEquals("APROBADA", result.getStatus());
        assertEquals("Enviada a coordinación", result.getResponse());
        verify(gradeRepository, never()).save(any(Calificacion.class));

        ArgumentCaptor<SolicitudDocente> captor = ArgumentCaptor.forClass(SolicitudDocente.class);
        verify(requestRepository, times(2)).save(captor.capture());
        SolicitudDocente change = captor.getAllValues().stream()
                .filter(item -> "CAMBIO_NOTA".equals(item.getType()))
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("12.00"), change.getOldScore());
        assertEquals(new BigDecimal("16.00"), change.getNewScore());
        assertEquals("PENDIENTE", change.getStatus());
        assertSame(review, change.getOrigin());
        verify(notificationService).notificarEstudiante(any(Estudiante.class), eq("NOTA"), anyString(), anyString(), anyString());
    }

    @Test
    void docenteRechazaRevisionYActualizaEstadoConRespuesta() {
        authenticate("carlos");
        mockTeacherSession();
        SolicitudDocente review = gradeReviewRequest();
        when(requestRepository.findById(99L)).thenReturn(Optional.of(review));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));
        when(requestRepository.save(any(SolicitudDocente.class))).thenAnswer((invocation) -> invocation.getArgument(0));

        DtoResolucionRevisionNota dto = new DtoResolucionRevisionNota();
        dto.setApprove(false);
        dto.setResponse("La nota coincide con la rúbrica registrada.");

        DtoSolicitudDocente result = service.resolveGradeReview(99L, dto, "127.0.0.1", "junit");

        assertEquals("RECHAZADA", result.getStatus());
        assertEquals("carlos", result.getReviewedBy());
        assertEquals("La nota coincide con la rúbrica registrada.", result.getResponse());
        verify(gradeRepository, never()).save(any(Calificacion.class));
        ArgumentCaptor<SolicitudDocente> captor = ArgumentCaptor.forClass(SolicitudDocente.class);
        verify(requestRepository, times(1)).save(captor.capture());
        assertEquals("REVISION_NOTA", captor.getValue().getType());
    }

    @Test
    void revisionAprobadaValidaRangoDeLaNuevaNota() {
        authenticate("carlos");
        mockTeacherSession();
        SolicitudDocente review = gradeReviewRequest();
        when(requestRepository.findById(99L)).thenReturn(Optional.of(review));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section()));

        DtoResolucionRevisionNota dto = new DtoResolucionRevisionNota();
        dto.setApprove(true);
        dto.setNewScore(new BigDecimal("25.00"));

        assertThrows(ExcepcionApi.class,
                () -> service.resolveGradeReview(99L, dto, "127.0.0.1", "junit"));
        verify(requestRepository, never()).save(any(SolicitudDocente.class));
    }

    private void mockTeacherSession() {
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user()));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher()));
    }

    private void mockStudentSession() {
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(studentUser()));
        when(studentRepository.findByUserId(3L)).thenReturn(Optional.of(student()));
    }

    private static void authenticate(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(username, null, List.of()));
    }

    private static Usuario user() {
        Usuario user = new Usuario();
        user.setId(2L);
        user.setUsername("carlos");
        return user;
    }

    private static Usuario studentUser() {
        Usuario user = new Usuario();
        user.setId(3L);
        user.setUsername("lucia");
        return user;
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
        student.setUserId(3L);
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

    private static Evaluacion evaluation(String actaStatus) {
        Evaluacion evaluation = new Evaluacion();
        evaluation.setId(10L);
        evaluation.setName("Examen final");
        evaluation.setMaxScore(new BigDecimal("20.00"));
        evaluation.setSection(section());
        return evaluation;
    }

    private static Matricula enrollment(Estudiante student) {
        Matricula enrollment = new Matricula();
        enrollment.setStudent(student);
        enrollment.setStatus("MATRICULADO");
        enrollment.setActive(true);
        return enrollment;
    }

    private static Calificacion grade(BigDecimal score) {
        Calificacion grade = new Calificacion();
        grade.setId(1L);
        grade.setEvaluation(evaluation("ABIERTA"));
        grade.setStudent(student());
        grade.setScore(score);
        return grade;
    }

    private static SolicitudDocente gradeChangeRequest(BigDecimal newScore) {
        SolicitudDocente request = new SolicitudDocente();
        request.setId(99L);
        request.setType("CAMBIO_NOTA");
        request.setSection(section());
        request.setTeacher(teacher());
        request.setEvaluation(evaluation("ABIERTA"));
        request.setStudent(student());
        request.setOldScore(new BigDecimal("12.00"));
        request.setNewScore(newScore);
        request.setReason("Revisión de la rúbrica aplicada.");
        request.setStatus("PENDIENTE");
        request.setActive(true);
        return request;
    }

    private static SolicitudDocente actClosureRequest() {
        SolicitudDocente request = new SolicitudDocente();
        request.setId(77L);
        request.setType("CIERRE_ACTA");
        request.setSection(section());
        request.setTeacher(teacher());
        request.setReason("Cierre del periodo académico.");
        request.setStatus("PENDIENTE");
        request.setActive(true);
        return request;
    }

    private static SolicitudDocente gradeReviewRequest() {
        SolicitudDocente request = new SolicitudDocente();
        request.setId(99L);
        request.setType("REVISION_NOTA");
        request.setSection(section());
        request.setTeacher(teacher());
        request.setEvaluation(evaluation("ABIERTA"));
        request.setStudent(student());
        request.setOldScore(new BigDecimal("12.00"));
        request.setReason("La rúbrica no coincide con la nota registrada.");
        request.setStatus("PENDIENTE");
        request.setActive(true);
        return request;
    }

    private static DtoActa.DtoActaDetalle actaDetail(Long studentId, String code, String name,
                                                     BigDecimal average, boolean approved, int credits) {
        DtoActa.DtoActaDetalle detail = new DtoActa.DtoActaDetalle();
        detail.setStudentId(studentId);
        detail.setStudentCode(code);
        detail.setStudentName(name);
        detail.setAverage(average);
        detail.setApproved(approved);
        detail.setCredits(credits);
        return detail;
    }

    private static DtoActa acta(String status) {
        DtoActa acta = new DtoActa();
        acta.setId(1L);
        acta.setSectionId(1L);
        acta.setStatus(status);
        return acta;
    }
}
