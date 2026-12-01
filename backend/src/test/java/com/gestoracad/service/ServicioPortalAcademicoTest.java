package com.gestoracad.service;

import com.gestoracad.dto.DtoPortalDocente;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoActaPreview;
import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.dto.DtoEstadoCuenta;
import com.gestoracad.dto.DtoMaterial;
import com.gestoracad.dto.DtoPagoEstudiante;
import com.gestoracad.dto.DtoTarea;import com.gestoracad.entity.Acta;
import com.gestoracad.entity.ActaDetalle;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Carrera;
import com.gestoracad.entity.Comunicado;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.MaterialCurso;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PagoEstudiante;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.PlanCurso;
import com.gestoracad.entity.PlanEstudio;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.TareaCurso;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.mapper.MapeadorComunicado;
import com.gestoracad.mapper.MapeadorMaterialCurso;
import com.gestoracad.mapper.MapeadorPagoEstudiante;
import com.gestoracad.mapper.MapeadorTareaCurso;
import com.gestoracad.repository.RepositorioActa;
import com.gestoracad.repository.RepositorioActaDetalle;
import com.gestoracad.repository.RepositorioAsistencia;
import com.gestoracad.repository.RepositorioCalificacion;
import com.gestoracad.repository.RepositorioComunicado;
import com.gestoracad.repository.RepositorioComunicadoLectura;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEntregaTarea;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioHorarioSeccion;
import com.gestoracad.repository.RepositorioJustificacionAsistencia;
import com.gestoracad.repository.RepositorioMaterialCurso;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioPagoEstudiante;
import com.gestoracad.repository.RepositorioParametroSistema;
import com.gestoracad.repository.RepositorioPeriodoAcademico;
import com.gestoracad.repository.RepositorioPlanCurso;
import com.gestoracad.repository.RepositorioPlanEstudio;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioTareaCurso;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioPortalAcademicoImpl;
import com.gestoracad.service.ServicioNotificacion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioPortalAcademicoTest {

    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioDocente teacherRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private RepositorioSeccion sectionRepository;
    @Mock private RepositorioEvaluacion evaluationRepository;
    @Mock private RepositorioCalificacion gradeRepository;
    @Mock private RepositorioAsistencia attendanceRepository;
    @Mock private RepositorioActa actaRepository;
    @Mock private RepositorioActaDetalle actaDetailRepository;
    @Mock private RepositorioHorarioSeccion scheduleRepository;
    @Mock private RepositorioParametroSistema parameterRepository;
    @Mock private RepositorioPeriodoAcademico periodRepository;
    @Mock private RepositorioPlanEstudio planRepository;
    @Mock private RepositorioPlanCurso planCourseRepository;
    @Mock private RepositorioEntregaTarea submissionRepository;
    @Mock private RepositorioJustificacionAsistencia justificationRepository;
    @Mock private RepositorioPagoEstudiante paymentRepository;
    @Spy private MapeadorPagoEstudiante paymentMapper = new MapeadorPagoEstudiante();
    @Mock private RepositorioComunicado announcementRepository;
    @Mock private RepositorioComunicadoLectura announcementReadRepository;
    @Mock private RepositorioMaterialCurso materialRepository;
    @Mock private RepositorioTareaCurso taskRepository;
    @Mock private MapeadorComunicado announcementMapper;
    @Mock private MapeadorMaterialCurso materialMapper;
    @Mock private MapeadorTareaCurso taskMapper;
    @Mock private ServicioNotificacion notificationService;

    @InjectMocks private ServicioPortalAcademicoImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void resumenFiltraCursosDelPeriodoVigenteYUnificaCreditosConLaMalla() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("lucia", null, List.of()));

        Usuario user = new Usuario();
        user.setId(1L);
        user.setUsername("lucia");
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));

        Carrera career = new Carrera();
        career.setId(4L);

        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        student.setCareer(career);
        student.setCurrentCycle(6);
        student.setApprovedCredits(100);
        student.setWeightedAverage(new BigDecimal("17.50"));
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        PeriodoAcademico currentPeriod = period(2L, "2026-II", LocalDate.of(2026, 8, 10));
        PeriodoAcademico historyPeriod = period(1L, "2024-I", LocalDate.of(2024, 3, 25));
        when(periodRepository.findFirstByCurrentTrueAndActiveTrue()).thenReturn(Optional.of(currentPeriod));

        Curso currentCourse = course(1L, "MAT-101", "Matemática I", 4);
        Curso historyCourse = course(2L, "COM-101", "Comunicación I", 3);
        Seccion currentSection = section(1L, currentPeriod, currentCourse);
        Seccion historySection = section(2L, historyPeriod, historyCourse);
        Matricula currentEnrollment = enrollment(currentSection, LocalDate.of(2026, 8, 10));
        Matricula historyEnrollment = enrollment(historySection, LocalDate.of(2024, 3, 25));

        when(enrollmentRepository.findActiveByStudentId(1L))
                .thenReturn(List.of(currentEnrollment, historyEnrollment));
        when(enrollmentRepository.findAllByStudentIdDetailed(1L))
                .thenReturn(List.of(currentEnrollment, historyEnrollment));

        when(scheduleRepository.findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(anyLong()))
                .thenReturn(List.of());
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(anyLong()))
                .thenReturn(List.of());
        when(attendanceRepository.findBySectionIdAndStudentIdAndActiveTrue(anyLong(), anyLong()))
                .thenReturn(List.of());
        when(parameterRepository.findByKey(anyString())).thenReturn(Optional.empty());

        when(actaRepository.findBySectionId(1L)).thenReturn(Optional.empty());
        Acta closedActa = new Acta();
        closedActa.setId(10L);
        closedActa.setStatus("CERRADA");
        when(actaRepository.findBySectionId(2L)).thenReturn(Optional.of(closedActa));

        ActaDetalle detail = new ActaDetalle();
        detail.setActa(closedActa);
        detail.setStudent(student);
        detail.setAverage(new BigDecimal("17.66"));
        detail.setApproved(true);
        detail.setCredits(3);
        when(actaDetailRepository.findByActaId(10L)).thenReturn(List.of(detail));

        PlanEstudio plan = new PlanEstudio();
        plan.setId(1L);
        plan.setCode("PLAN-IS-2026");
        plan.setName("Plan de Estudios Ingeniería de Sistemas 2026");
        when(planRepository.findFirstByCareerIdAndActiveTrueOrderByIdDesc(4L)).thenReturn(Optional.of(plan));

        PlanCurso approvedPlanCourse = new PlanCurso();
        approvedPlanCourse.setCourse(historyCourse);
        approvedPlanCourse.setCycle(1);
        approvedPlanCourse.setMandatory(true);
        when(planCourseRepository.findByPlanIdAndActiveTrueOrderByCycleAscCourseCodeAsc(1L))
                .thenReturn(List.of(approvedPlanCourse));

        DtoPortalEstudiante summary = service.getStudentSummary();

        assertEquals(1, summary.getCourses().size());
        assertEquals("MAT-101", summary.getCourses().get(0).getCourseCode());
        assertEquals(3, summary.getApprovedCredits());
        assertEquals(3, summary.getPlan().getApprovedCredits());
        assertEquals(100, summary.getPlan().getProgressPercent());
    }

    @Test
    void resumenDocenteIncluyePendientesYHorarioPorSeccion() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("carlos", null, List.of()));

        Usuario user = new Usuario();
        user.setId(2L);
        user.setUsername("carlos");
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user));

        Docente teacher = new Docente();
        teacher.setId(1L);
        teacher.setCode("DOC-201402");
        teacher.setFirstName("Carlos");
        teacher.setLastName("Santana");
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));

        PeriodoAcademico period = period(2L, "2026-II", LocalDate.of(2026, 8, 10));
        Curso course = course(1L, "MAT-101", "Matemática I", 4);
        Seccion section = section(11L, period, course);
        section.setSchedule("LUN 08:00-10:00 · MIÉ 08:00-10:00");
        when(sectionRepository.findByTeacherIdDetailed(1L)).thenReturn(List.of(section));
        when(enrollmentRepository.countActiveBySectionId(11L)).thenReturn(4L);
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(11L))
                .thenReturn(List.of());

        Acta acta = new Acta();
        acta.setStatus("ABIERTA");
        when(actaRepository.findBySectionId(11L)).thenReturn(Optional.of(acta));
        when(submissionRepository.countPendingBySectionId(11L)).thenReturn(2L);
        when(justificationRepository.countBySectionIdAndStatusAndActiveTrue(11L, "PENDIENTE"))
                .thenReturn(1L);

        DtoPortalDocente summary = service.getTeacherSummary();

        assertEquals(1, summary.getSections().size());
        DtoPortalDocente.Seccion item = summary.getSections().get(0);
        assertEquals("MAT-101", item.getCourseCode());
        assertEquals(4, item.getStudents());
        assertEquals("ABIERTA", item.getActaStatus());
        assertEquals(2, item.getPendingSubmissions());
        assertEquals(1, item.getPendingJustifications());
        assertEquals("LUN 08:00-10:00 · MIÉ 08:00-10:00", item.getSchedule());
    }

    @Test
    void historialNoMuestraCalificacionesInactivas() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("lucia", null, List.of()));

        Usuario user = new Usuario();
        user.setId(1L);
        user.setUsername("lucia");
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));

        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        PeriodoAcademico currentPeriod = period(2L, "2026-II", LocalDate.of(2026, 8, 10));
        currentPeriod.setCurrent(true);
        Curso course = course(1L, "MAT-101", "Matemática I", 4);
        Seccion section = section(1L, currentPeriod, course);
        Matricula enrollment = enrollment(section, LocalDate.of(2026, 8, 10));
        when(enrollmentRepository.findAllByStudentIdDetailed(1L)).thenReturn(List.of(enrollment));

        Evaluacion evaluation = new Evaluacion();
        evaluation.setId(9L);
        evaluation.setSection(section);
        evaluation.setName("Examen final");
        evaluation.setType("FINAL");
        evaluation.setWeight(new BigDecimal("100"));
        evaluation.setMaxScore(new BigDecimal("20"));
        evaluation.setPublished(true);
        evaluation.setActive(true);
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(1L))
                .thenReturn(List.of(evaluation));

        when(gradeRepository.findByEvaluationIdAndStudentIdAndActiveTrueAndDeletedAtIsNull(9L, 1L))
                .thenReturn(Optional.empty());
        when(scheduleRepository.findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(anyLong()))
                .thenReturn(List.of());
        when(attendanceRepository.findBySectionIdAndStudentIdAndActiveTrue(anyLong(), anyLong()))
                .thenReturn(List.of());
        when(actaRepository.findBySectionId(1L)).thenReturn(Optional.empty());

        List<DtoPortalEstudiante.Curso> history = service.getStudentHistory();

        assertEquals(1, history.size());
        assertEquals(1, history.get(0).getGrades().size());
        assertNull(history.get(0).getGrades().get(0).getScore());
    }

    @Test
    void bandejaSoloMuestraComunicadosDelPeriodoVigente() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("lucia", null, List.of()));
        Usuario user = new Usuario();
        user.setId(1L);
        user.setUsername("lucia");
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));
        Estudiante student = new Estudiante();
        student.setId(1L);
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        PeriodoAcademico currentPeriod = period(2L, "2026-II", LocalDate.of(2026, 8, 10));
        currentPeriod.setCurrent(true);
        PeriodoAcademico historyPeriod = period(1L, "2024-I", LocalDate.of(2024, 3, 25));
        Seccion currentSection = section(1L, currentPeriod, course(1L, "MAT-101", "Matemática I", 4));
        Seccion historySection = section(2L, historyPeriod, course(2L, "COM-101", "Comunicación I", 3));
        when(enrollmentRepository.findAllByStudentIdDetailed(1L)).thenReturn(List.of(
                enrollment(currentSection, LocalDate.of(2026, 8, 10)),
                enrollment(historySection, LocalDate.of(2024, 3, 25))));

        Comunicado anuncio = new Comunicado();
        anuncio.setId(20L);
        anuncio.setSection(currentSection);
        anuncio.setTitle("Aviso vigente");
        anuncio.setActive(true);
        when(announcementRepository.findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(List.of(1L)))
                .thenReturn(List.of(anuncio));
        when(announcementReadRepository.findByStudentIdAndAnnouncementIdInAndActiveTrue(anyLong(), any()))
                .thenReturn(List.of());
        DtoComunicado dto = new DtoComunicado();
        dto.setId(20L);
        when(announcementMapper.toDto(any(Comunicado.class))).thenReturn(dto);

        List<DtoComunicado> result = service.getStudentAnnouncements();

        assertEquals(1, result.size());
        verify(announcementRepository)
                .findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(List.of(1L));
        verify(announcementRepository, never())
                .findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(List.of(1L, 2L));
    }

    @Test
    void trabajoDelCursoSoloIncluyeSeccionesDelPeriodoVigenteYElHistorialConservaAnteriores() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("lucia", null, List.of()));
        Usuario user = new Usuario();
        user.setId(1L);
        user.setUsername("lucia");
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));
        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        PeriodoAcademico currentPeriod = period(2L, "2026-II", LocalDate.of(2026, 8, 10));
        currentPeriod.setCurrent(true);
        PeriodoAcademico historyPeriod = period(1L, "2024-I", LocalDate.of(2024, 3, 25));
        Seccion currentSection = section(1L, currentPeriod, course(1L, "MAT-101", "Matemática I", 4));
        Seccion historySection = section(2L, historyPeriod, course(2L, "COM-101", "Comunicación I", 3));
        List<Matricula> enrollments = List.of(
                enrollment(currentSection, LocalDate.of(2026, 8, 10)),
                enrollment(historySection, LocalDate.of(2024, 3, 25)));
        when(enrollmentRepository.findAllByStudentIdDetailed(1L)).thenReturn(enrollments);

        MaterialCurso material = new MaterialCurso();
        material.setId(40L);
        material.setSection(currentSection);
        material.setTitle("Material vigente");
        material.setActive(true);
        DtoMaterial materialDto = new DtoMaterial();
        materialDto.setId(40L);
        materialDto.setTitle("Material vigente");
        when(materialRepository.findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(List.of(1L)))
                .thenReturn(List.of(material));
        when(materialMapper.toDto(any(MaterialCurso.class))).thenReturn(materialDto);

        TareaCurso task = new TareaCurso();
        task.setId(30L);
        task.setSection(currentSection);
        task.setTitle("Tarea vigente");
        task.setActive(true);
        DtoTarea taskDto = new DtoTarea();
        taskDto.setId(30L);
        taskDto.setTitle("Tarea vigente");
        when(taskRepository.findBySectionIdInAndActiveTrueOrderByDueDateAsc(List.of(1L)))
                .thenReturn(List.of(task));
        when(taskMapper.toDto(any(TareaCurso.class))).thenReturn(taskDto);
        when(submissionRepository.findByStudentIdAndTaskIdInAndActiveTrue(anyLong(), any()))
                .thenReturn(List.of());

        var coursework = service.getStudentCoursework();

        assertEquals(1, coursework.getMaterials().size());
        assertEquals(1, coursework.getTasks().size());
        verify(materialRepository)
                .findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(List.of(1L));
        verify(taskRepository).findBySectionIdInAndActiveTrueOrderByDueDateAsc(List.of(1L));

        when(scheduleRepository.findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(anyLong()))
                .thenReturn(List.of());
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(anyLong()))
                .thenReturn(List.of());
        when(attendanceRepository.findBySectionIdAndStudentIdAndActiveTrue(anyLong(), anyLong()))
                .thenReturn(List.of());
        when(actaRepository.findBySectionId(anyLong())).thenReturn(Optional.empty());

        List<DtoPortalEstudiante.Curso> history = service.getStudentHistory();
        assertEquals(2, history.size());
        assertTrue(history.stream().anyMatch(item -> "2024-I".equals(item.getPeriodCode())));
    }

    @Test
    void vistaPreviaDelActaEsPreliminarSiFaltaUnaNota() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("carlos", null, List.of()));
        Usuario user = new Usuario();
        user.setId(2L);
        user.setUsername("carlos");
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user));
        Docente teacher = new Docente();
        teacher.setId(1L);
        teacher.setUserId(2L);
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));

        PeriodoAcademico period = period(2L, "2026-II", LocalDate.of(2026, 8, 10));
        Curso course = course(1L, "MAT-101", "Matemática I", 4);
        Seccion section = section(3L, period, course);
        section.setTeacher(teacher);
        when(sectionRepository.findByTeacherIdDetailed(1L)).thenReturn(List.of(section));

        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        Matricula enrollment = enrollment(section, LocalDate.of(2026, 8, 10));
        enrollment.setStudent(student);

        Evaluacion evaluation = new Evaluacion();
        evaluation.setId(9L);
        evaluation.setSection(section);
        evaluation.setName("Examen final");
        evaluation.setType("FINAL");
        evaluation.setWeight(new BigDecimal("100"));
        evaluation.setMaxScore(new BigDecimal("20"));
        evaluation.setActive(true);
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(3L))
                .thenReturn(List.of(evaluation));
        when(gradeRepository.findActiveBySectionId(3L)).thenReturn(List.of());
        when(enrollmentRepository.findActiveBySectionId(3L)).thenReturn(List.of(enrollment));
        when(parameterRepository.findByKey(anyString())).thenReturn(Optional.empty());

        DtoActaPreview preview = service.getTeacherActaPreview(3L);

        assertFalse(preview.isComplete());
        assertEquals(0, preview.getStudents().get(0).getGradedCount());
    }

    @Test
    @DisplayName("El portal del estudiante rechaza una ficha desactivada con 403")
    void studentPortalRejectsInactiveProfile() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("lucia", null, List.of()));
        Usuario user = new Usuario();
        user.setId(1L);
        user.setUsername("lucia");
        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setActive(false);
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        ExcepcionApi error = assertThrows(ExcepcionApi.class, () -> service.getStudentSummary());

        assertEquals(403, error.getStatus().value());
        assertTrue(error.getMessage().contains("ficha de estudiante está desactivada"));
    }

    @Test
    @DisplayName("El estado de cuenta refleja los pagos activos registrados por administración")
    void studentAccountReflectsRegisteredPayments() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("lucia", null, List.of()));
        Usuario user = new Usuario();
        user.setId(1L);
        user.setUsername("lucia");
        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setCode("2023-010482");
        student.setActive(true);
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        PeriodoAcademico period = period(2L, "2026-II", LocalDate.of(2026, 8, 10));
        PagoEstudiante paid = new PagoEstudiante();
        paid.setId(1L);
        paid.setStudent(student);
        paid.setPeriod(period);
        paid.setConcept("Matrícula 2026-II");
        paid.setAmount(new BigDecimal("450.00"));
        paid.setDueDate(LocalDate.of(2026, 8, 5));
        paid.setStatus("PAGADO");
        PagoEstudiante pending = new PagoEstudiante();
        pending.setId(2L);
        pending.setStudent(student);
        pending.setPeriod(period);
        pending.setConcept("Pensión noviembre 2026");
        pending.setAmount(new BigDecimal("450.00"));
        pending.setDueDate(LocalDate.now().plusDays(5));
        pending.setStatus("PENDIENTE");
        when(paymentRepository.findByStudentIdAndActiveTrueOrderByDueDateAsc(1L))
                .thenReturn(List.of(paid, pending));

        DtoEstadoCuenta account = service.getStudentAccount();

        assertEquals(2, account.getPayments().size());
        assertEquals(new BigDecimal("450.00"), account.getTotalPaid());
        assertEquals(new BigDecimal("450.00"), account.getTotalPending());
        assertEquals("Pensión noviembre 2026", account.getNextConcept());
        DtoPagoEstudiante first = account.getPayments().get(0);
        assertEquals(1L, first.getStudentId());
        assertEquals("2023-010482", first.getStudentCode());
        assertEquals(2L, first.getPeriodId());
        assertEquals("2026-II", first.getPeriodCode());
    }

    private static PeriodoAcademico period(Long id, String code, LocalDate start) {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(id);
        period.setCode(code);
        period.setStartDate(start);
        period.setEndDate(start.plusMonths(4));
        return period;
    }

    private static Curso course(Long id, String code, String name, int credits) {
        Curso course = new Curso();
        course.setId(id);
        course.setCode(code);
        course.setName(name);
        course.setCredits(credits);
        return course;
    }

    private static Seccion section(Long id, PeriodoAcademico period, Curso course) {
        Seccion section = new Seccion();
        section.setId(id);
        section.setPeriod(period);
        section.setCourse(course);
        section.setCode("A");
        return section;
    }

    private static Matricula enrollment(Seccion section, LocalDate date) {
        Matricula enrollment = new Matricula();
        enrollment.setSection(section);
        enrollment.setStatus("MATRICULADO");
        enrollment.setEnrollmentDate(date);
        return enrollment;
    }
}
