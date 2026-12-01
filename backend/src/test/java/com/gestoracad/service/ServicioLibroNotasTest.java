package com.gestoracad.service;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoGuardarLibroNotas;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoLibroNotasActualizado;
import com.gestoracad.entity.Acta;
import com.gestoracad.entity.ActaDetalle;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.mapper.MapeadorAsistencia;
import com.gestoracad.mapper.MapeadorCalificacion;
import com.gestoracad.mapper.MapeadorEvaluacion;
import com.gestoracad.repository.RepositorioActa;
import com.gestoracad.repository.RepositorioActaDetalle;
import com.gestoracad.repository.RepositorioAsistencia;
import com.gestoracad.repository.RepositorioCalificacion;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioParametroSistema;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.service.impl.ServicioEvaluacionAcademicaImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias del libro de notas consolidado del portal docente:
 * matriz de calificaciones y guardado atómico por lote.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioLibroNotasTest {

    private static final Long SECTION_ID = 1L;

    @Mock private RepositorioSeccion sectionRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private RepositorioEvaluacion evaluationRepository;
    @Mock private RepositorioCalificacion gradeRepository;
    @Mock private RepositorioAsistencia attendanceRepository;
    @Mock private RepositorioActa actaRepository;
    @Mock private RepositorioActaDetalle actaDetailRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioParametroSistema parameterRepository;
    @Mock private ServicioAuditoria auditService;
    @Mock private ServicioExpedienteAcademico expedienteService;

    private ServicioEvaluacionAcademicaImpl service;

    @BeforeEach
    void setUp() {
        service = new ServicioEvaluacionAcademicaImpl(sectionRepository, enrollmentRepository, evaluationRepository,
                gradeRepository, attendanceRepository, actaRepository, actaDetailRepository, studentRepository,
                parameterRepository, new MapeadorEvaluacion(), new MapeadorCalificacion(),
                new MapeadorAsistencia(), auditService, expedienteService);
    }

    /* ------------------------------------------------------------------ */
    /* Datos de apoyo                                                     */
    /* ------------------------------------------------------------------ */

    private PeriodoAcademico period() {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(1L);
        period.setCode("2026-II");
        period.setName("Periodo 2026-II");
        return period;
    }

    private Curso course() {
        Curso course = new Curso();
        course.setId(1L);
        course.setCode("MAT-101");
        course.setName("Matemática I");
        course.setCredits(4);
        course.setActive(true);
        return course;
    }

    private Seccion section() {
        Seccion section = new Seccion();
        section.setId(SECTION_ID);
        section.setPeriod(period());
        section.setCourse(course());
        section.setCode("A");
        section.setCapacity(30);
        section.setSchedule("LUN-MIE 08:00-10:00");
        section.setActive(true);
        return section;
    }

    private Estudiante student(Long id, String code, String firstName, String lastName) {
        Estudiante student = new Estudiante();
        student.setId(id);
        student.setCode(code);
        student.setFirstName(firstName);
        student.setLastName(lastName);
        student.setActive(true);
        return student;
    }

    private Matricula enrollment(Estudiante student) {
        Matricula enrollment = new Matricula();
        enrollment.setStudent(student);
        enrollment.setSection(section());
        enrollment.setActive(true);
        return enrollment;
    }

    private Evaluacion evaluation(Long id, String name, String weight, String maxScore) {
        Evaluacion evaluation = new Evaluacion();
        evaluation.setId(id);
        evaluation.setSection(section());
        evaluation.setName(name);
        evaluation.setType("PRACTICA");
        evaluation.setWeight(new BigDecimal(weight));
        evaluation.setMaxScore(new BigDecimal(maxScore));
        evaluation.setActive(true);
        evaluation.setPublished(true);
        return evaluation;
    }

    private Calificacion grade(Evaluacion evaluation, Estudiante student, String score, boolean active) {
        Calificacion grade = new Calificacion();
        grade.setEvaluation(evaluation);
        grade.setStudent(student);
        grade.setScore(score == null ? null : new BigDecimal(score));
        grade.setActive(active);
        grade.setDeletedAt(active ? null : LocalDateTime.now());
        return grade;
    }

    private DtoGuardarLibroNotas.CambioNota change(Long evaluationId, Long studentId, String score) {
        return change(evaluationId, studentId, score, null);
    }

    private DtoGuardarLibroNotas.CambioNota change(Long evaluationId, Long studentId, String score,
                                                   String observation) {
        DtoGuardarLibroNotas.CambioNota change = new DtoGuardarLibroNotas.CambioNota();
        change.setEvaluationId(evaluationId);
        change.setStudentId(studentId);
        change.setScore(score == null ? null : new BigDecimal(score));
        change.setObservation(observation);
        return change;
    }

    private DtoGuardarLibroNotas payload(DtoGuardarLibroNotas.CambioNota... changes) {
        DtoGuardarLibroNotas dto = new DtoGuardarLibroNotas();
        dto.setChanges(List.of(changes));
        return dto;
    }

    private void stubOpenSection(List<Evaluacion> evaluations, List<Matricula> enrollments,
                                 List<Calificacion> existing) {
        when(sectionRepository.findById(SECTION_ID)).thenReturn(Optional.of(section()));
        when(actaRepository.findBySectionId(SECTION_ID)).thenReturn(Optional.empty());
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(SECTION_ID))
                .thenReturn(evaluations);
        when(enrollmentRepository.findActiveBySectionId(SECTION_ID)).thenReturn(enrollments);
        when(gradeRepository.findAllBySectionId(SECTION_ID)).thenReturn(existing);
    }

    private DtoLibroNotas gradebook(List<Evaluacion> evaluations, List<Matricula> enrollments,
                                    List<Calificacion> grades) {
        when(sectionRepository.findById(SECTION_ID)).thenReturn(Optional.of(section()));
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(SECTION_ID))
                .thenReturn(evaluations);
        when(enrollmentRepository.findActiveBySectionId(SECTION_ID)).thenReturn(enrollments);
        when(gradeRepository.findAllBySectionId(SECTION_ID)).thenReturn(grades);
        when(actaRepository.findBySectionId(SECTION_ID)).thenReturn(Optional.empty());
        return service.getGradebook(SECTION_ID);
    }

    /* ------------------------------------------------------------------ */
    /* getGradebook                                                       */
    /* ------------------------------------------------------------------ */

    @Test
    @DisplayName("Construye la matriz 2x2 respetando el orden de evaluaciones y estudiantes")
    void buildsMatrixInOrder() {
        Estudiante first = student(1L, "2026-0001", "Lucía", "Vega");
        Estudiante second = student(2L, "2026-0002", "Luis", "Gómez");
        Evaluacion practice = evaluation(10L, "Práctica 1", "50", "20");
        Evaluacion exam = evaluation(11L, "Examen final", "50", "20");
        exam.setPublished(false);
        Calificacion firstPractice = grade(practice, first, "15", true);
        Calificacion firstExam = grade(exam, first, "18", true);
        Calificacion secondPractice = grade(practice, second, "10", true);

        DtoLibroNotas book = gradebook(List.of(practice, exam),
                List.of(enrollment(first), enrollment(second)),
                List.of(firstPractice, firstExam, secondPractice));

        assertEquals(SECTION_ID, book.getSectionId());
        assertEquals("2026-II", book.getPeriodCode());
        assertEquals("MAT-101", book.getCourseCode());
        assertEquals("A", book.getSectionCode());
        assertEquals(2, book.getEvaluationCount());
        assertEquals(2, book.getStudentCount());
        assertEquals(new BigDecimal("100"), book.getTotalWeight());
        assertTrue(book.isWeightsComplete());
        assertTrue(book.isEditable());
        assertEquals("ABIERTA", book.getActaStatus());

        assertEquals(List.of(10L, 11L),
                book.getEvaluations().stream().map(DtoLibroNotas.EvaluacionLibro::getId).toList());
        assertEquals(List.of("Práctica 1", "Examen final"),
                book.getEvaluations().stream().map(DtoLibroNotas.EvaluacionLibro::getName).toList());
        assertTrue(book.getEvaluations().get(0).isPublished());
        assertFalse(book.getEvaluations().get(1).isPublished());
        assertEquals(2, book.getEvaluations().get(0).getGradedCount());
        assertEquals(0, book.getEvaluations().get(0).getPendingCount());
        assertEquals(1, book.getEvaluations().get(1).getGradedCount());
        assertEquals(1, book.getEvaluations().get(1).getPendingCount());

        assertEquals(List.of(1L, 2L),
                book.getStudents().stream().map(DtoLibroNotas.FilaLibro::getStudentId).toList());

        DtoLibroNotas.FilaLibro firstRow = book.getStudents().get(0);
        assertEquals("Lucía Vega", firstRow.getStudentName());
        assertEquals(2, firstRow.getGrades().size());
        assertEquals(10L, firstRow.getGrades().get(0).getEvaluationId());
        assertEquals(new BigDecimal("15"), firstRow.getGrades().get(0).getScore());
        assertTrue(firstRow.getGrades().get(0).isGraded());
        assertEquals(11L, firstRow.getGrades().get(1).getEvaluationId());
        assertEquals(new BigDecimal("18"), firstRow.getGrades().get(1).getScore());
        assertEquals(new BigDecimal("16.50"), firstRow.getAverage());
        assertTrue(firstRow.getApproved());
        assertTrue(firstRow.isComplete());
        assertTrue(firstRow.isHasGrades());

        DtoLibroNotas.FilaLibro secondRow = book.getStudents().get(1);
        assertEquals(new BigDecimal("10"), secondRow.getGrades().get(0).getScore());
        assertNull(secondRow.getGrades().get(1).getScore());
        assertFalse(secondRow.getGrades().get(1).isGraded());
        // 10 * 50 % sobre el 100 % de peso configurado.
        assertEquals(new BigDecimal("5.00"), secondRow.getAverage());
        assertFalse(secondRow.getApproved());
        assertEquals(1, secondRow.getGradedCount());
        assertEquals(1, secondRow.getPendingCount());
        assertFalse(secondRow.isComplete());
    }

    @Test
    @DisplayName("Una nota faltante produce promedio preliminar y estado según la nota mínima")
    void calculatesPreliminaryAverageForMissingScore() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion practice = evaluation(10L, "Práctica 1", "40", "20");
        Evaluacion exam = evaluation(11L, "Examen final", "60", "20");
        Calificacion practiceGrade = grade(practice, student, "18", true);

        DtoLibroNotas book = gradebook(List.of(practice, exam), List.of(enrollment(student)),
                List.of(practiceGrade));

        DtoLibroNotas.FilaLibro row = book.getStudents().get(0);
        assertEquals(new BigDecimal("18"), row.getGrades().get(0).getScore());
        assertNull(row.getGrades().get(1).getScore());
        assertFalse(row.getGrades().get(1).isGraded());
        assertEquals(1, row.getGradedCount());
        assertEquals(1, row.getPendingCount());
        assertFalse(row.isComplete());
        // 18/20 * 20 * 40/100 = 7.2, normalizado por el 100 % de peso configurado.
        assertEquals(new BigDecimal("7.20"), row.getAverage());
        assertFalse(row.getApproved());
    }

    @Test
    @DisplayName("Un estudiante sin notas conserva promedio nulo y estado pendiente")
    void studentWithoutGradesHasNullAverage() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion practice = evaluation(10L, "Práctica 1", "50", "20");
        Evaluacion exam = evaluation(11L, "Examen final", "50", "20");

        DtoLibroNotas book = gradebook(List.of(practice, exam), List.of(enrollment(student)), List.of());

        DtoLibroNotas.FilaLibro row = book.getStudents().get(0);
        assertNull(row.getAverage());
        assertNull(row.getApproved());
        assertEquals(0, row.getGradedCount());
        assertEquals(2, row.getPendingCount());
        assertFalse(row.isComplete());
        assertFalse(row.isHasGrades());
        assertEquals(0, book.getEvaluations().get(0).getGradedCount());
        assertEquals(1, book.getEvaluations().get(0).getPendingCount());
    }

    @Test
    @DisplayName("Normaliza el promedio cuando los pesos configurados son parciales e ignora pesos en cero")
    void normalizesPartialWeightsAndIgnoresZeroWeight() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion first = evaluation(10L, "Práctica", "30", "20");
        Evaluacion second = evaluation(11L, "Taller", "10", "20");
        Evaluacion zero = evaluation(12L, "Participación", "0", "20");
        Calificacion firstGrade = grade(first, student, "20", true);
        Calificacion secondGrade = grade(second, student, "10", true);
        Calificacion zeroGrade = grade(zero, student, "0", true);

        DtoLibroNotas book = gradebook(List.of(first, second, zero), List.of(enrollment(student)),
                List.of(firstGrade, secondGrade, zeroGrade));

        DtoLibroNotas.FilaLibro row = book.getStudents().get(0);
        assertEquals(new BigDecimal("40"), book.getTotalWeight());
        assertFalse(book.isWeightsComplete());
        // (20 * 0.30) + (10 * 0.10) = 7; 7 / 0.40 = 17.5. La evaluación con peso 0 no altera.
        assertEquals(new BigDecimal("17.50"), row.getAverage());
        assertTrue(row.getApproved());
        assertTrue(row.isComplete());
        assertEquals(3, row.getGradedCount());
    }

    @Test
    @DisplayName("Con acta cerrada el libro es solo lectura y usa el promedio del acta")
    void closedActaUsesActaDetail() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        Calificacion grade = grade(evaluation, student, "5", true);
        Acta acta = new Acta();
        acta.setId(9L);
        acta.setSection(section());
        acta.setStatus("CERRADA");
        acta.setClosedAt(LocalDateTime.of(2026, 7, 1, 10, 0));
        acta.setClosedBy("docente.test");
        ActaDetalle detail = new ActaDetalle();
        detail.setActa(acta);
        detail.setStudent(student);
        detail.setAverage(new BigDecimal("17.50"));
        detail.setApproved(true);
        detail.setCredits(4);

        when(sectionRepository.findById(SECTION_ID)).thenReturn(Optional.of(section()));
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(SECTION_ID))
                .thenReturn(List.of(evaluation));
        when(enrollmentRepository.findActiveBySectionId(SECTION_ID)).thenReturn(List.of(enrollment(student)));
        when(gradeRepository.findAllBySectionId(SECTION_ID)).thenReturn(List.of(grade));
        when(actaRepository.findBySectionId(SECTION_ID)).thenReturn(Optional.of(acta));
        when(actaDetailRepository.findByActaId(9L)).thenReturn(List.of(detail));

        DtoLibroNotas book = service.getGradebook(SECTION_ID);

        assertFalse(book.isEditable());
        assertEquals("CERRADA", book.getActaStatus());
        assertEquals(acta.getClosedAt(), book.getClosedAt());
        assertEquals("docente.test", book.getClosedBy());
        DtoLibroNotas.FilaLibro row = book.getStudents().get(0);
        // Se prioriza el promedio congelado del acta, no la nota viva (5).
        assertEquals(new BigDecimal("17.50"), row.getAverage());
        assertTrue(row.getApproved());
        assertEquals(new BigDecimal("5"), row.getGrades().get(0).getScore());
    }

    @Test
    @DisplayName("Acta cerrada sin detalle no inventa un promedio vivo")
    void closedActaWithoutDetailReturnsNullAverage() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        Calificacion grade = grade(evaluation, student, "5", true);
        Acta acta = new Acta();
        acta.setId(9L);
        acta.setSection(section());
        acta.setStatus("CERRADA");

        when(sectionRepository.findById(SECTION_ID)).thenReturn(Optional.of(section()));
        when(evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(SECTION_ID))
                .thenReturn(List.of(evaluation));
        when(enrollmentRepository.findActiveBySectionId(SECTION_ID)).thenReturn(List.of(enrollment(student)));
        when(gradeRepository.findAllBySectionId(SECTION_ID)).thenReturn(List.of(grade));
        when(actaRepository.findBySectionId(SECTION_ID)).thenReturn(Optional.of(acta));
        when(actaDetailRepository.findByActaId(9L)).thenReturn(List.of());

        DtoLibroNotas book = service.getGradebook(SECTION_ID);

        DtoLibroNotas.FilaLibro row = book.getStudents().get(0);
        assertNull(row.getAverage());
        assertNull(row.getApproved());
        assertTrue(row.isHasGrades());
    }

    /* ------------------------------------------------------------------ */
    /* saveGradebook: altas, cambios y bajas                              */
    /* ------------------------------------------------------------------ */

    @Test
    @DisplayName("Guarda una nota nueva y devuelve la matriz recalculada")
    void createsNewGrade() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        List<Calificacion> persisted = new ArrayList<>();

        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), persisted);
        when(gradeRepository.saveAll(anyList())).thenAnswer(invocation -> {
            for (Calificacion saved : invocation.<List<Calificacion>>getArgument(0)) {
                if (!persisted.contains(saved)) {
                    persisted.add(saved);
                }
            }
            return invocation.getArgument(0);
        });

        DtoLibroNotasActualizado result = service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, "15.456")), "127.0.0.1", "JUnit");

        assertEquals(1, result.getCreated());
        assertEquals(0, result.getUpdated());
        assertEquals(0, result.getCleared());
        assertEquals(0, result.getUnchanged());
        assertNotNull(result.getSavedAt());

        ArgumentCaptor<List<Calificacion>> captor = ArgumentCaptor.forClass(List.class);
        verify(gradeRepository).saveAll(captor.capture());
        Calificacion saved = captor.getValue().get(0);
        assertEquals(new BigDecimal("15.46"), saved.getScore());
        assertTrue(saved.isActive());
        assertNull(saved.getDeletedAt());
        assertSame(evaluation, saved.getEvaluation());
        assertSame(student, saved.getStudent());

        DtoLibroNotas.FilaLibro row = result.getGradebook().getStudents().get(0);
        assertEquals(new BigDecimal("15.46"), row.getGrades().get(0).getScore());
        assertEquals(new BigDecimal("15.46"), row.getAverage());
        assertTrue(row.getApproved());
    }

    @Test
    @DisplayName("Actualiza una nota existente y contabiliza un cambio")
    void updatesExistingGrade() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        Calificacion existing = grade(evaluation, student, "10", true);
        List<Calificacion> persisted = new ArrayList<>(List.of(existing));

        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), persisted);
        when(gradeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        DtoLibroNotasActualizado result = service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, "16", "Revisión")), "127.0.0.1", "JUnit");

        assertEquals(0, result.getCreated());
        assertEquals(1, result.getUpdated());
        assertEquals(0, result.getCleared());
        assertEquals(0, result.getUnchanged());
        assertEquals(new BigDecimal("16.00"), existing.getScore());
        assertEquals("Revisión", existing.getObservation());
        assertTrue(existing.isActive());
        assertNull(existing.getDeletedAt());
        verify(gradeRepository).saveAll(anyList());
    }

    @Test
    @DisplayName("Limpiar una nota aplica soft delete y la excluye de la matriz")
    void clearsGradeWithSoftDelete() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        Calificacion existing = grade(evaluation, student, "12", true);
        List<Calificacion> persisted = new ArrayList<>(List.of(existing));

        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), persisted);
        when(gradeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        DtoLibroNotasActualizado result = service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, null)), "127.0.0.1", "JUnit");

        assertEquals(0, result.getCreated());
        assertEquals(0, result.getUpdated());
        assertEquals(1, result.getCleared());
        assertEquals(0, result.getUnchanged());
        assertFalse(existing.isActive());
        assertNotNull(existing.getDeletedAt());
        verify(gradeRepository).saveAll(anyList());

        DtoLibroNotas.FilaLibro row = result.getGradebook().getStudents().get(0);
        assertNull(row.getGrades().get(0).getScore());
        assertFalse(row.getGrades().get(0).isGraded());
        assertNull(row.getAverage());
        assertNull(row.getApproved());
        assertEquals(0, row.getGradedCount());
        assertEquals(1, row.getPendingCount());
    }

    @Test
    @DisplayName("Reactivar una fila inactiva se contabiliza como nota reactivada")
    void reactivatesInactiveGrade() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        Calificacion inactive = grade(evaluation, student, "8", false);
        List<Calificacion> persisted = new ArrayList<>(List.of(inactive));

        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), persisted);
        when(gradeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        DtoLibroNotasActualizado result = service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, "12")), "127.0.0.1", "JUnit");

        assertEquals(0, result.getCreated());
        assertEquals(0, result.getUpdated());
        assertEquals(0, result.getCleared());
        assertEquals(1, result.getReactivated());
        assertEquals(0, result.getUnchanged());
        assertEquals(new BigDecimal("12.00"), inactive.getScore());
        assertTrue(inactive.isActive());
        assertNull(inactive.getDeletedAt());
        verify(gradeRepository).saveAll(anyList());

        DtoLibroNotas.FilaLibro row = result.getGradebook().getStudents().get(0);
        assertEquals(new BigDecimal("12.00"), row.getGrades().get(0).getScore());
        assertEquals(new BigDecimal("12.00"), row.getAverage());
        assertTrue(row.getApproved());
    }

    /* ------------------------------------------------------------------ */
    /* saveGradebook: validaciones y atomicidad                           */
    /* ------------------------------------------------------------------ */

    @Test
    @DisplayName("Rechaza guardar si el acta está cerrada")
    void rejectsClosedActa() {
        Acta acta = new Acta();
        acta.setId(9L);
        acta.setSection(section());
        acta.setStatus("CERRADA");
        when(sectionRepository.findById(SECTION_ID)).thenReturn(Optional.of(section()));
        when(actaRepository.findBySectionId(SECTION_ID)).thenReturn(Optional.of(acta));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveGradebook(SECTION_ID, payload(change(10L, 1L, "15")), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("acta está cerrada"));
        verify(gradeRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Rechaza una evaluación que no pertenece a la sección o está inactiva")
    void rejectsEvaluationFromAnotherSection() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion own = evaluation(10L, "Práctica 1", "100", "20");
        stubOpenSection(List.of(own), List.of(enrollment(student)), List.of());

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveGradebook(SECTION_ID, payload(change(99L, 1L, "15")), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("no pertenece a esta sección"));
        verify(gradeRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Rechaza un estudiante no matriculado en la sección")
    void rejectsStudentNotEnrolled() {
        Estudiante enrolled = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        stubOpenSection(List.of(evaluation), List.of(enrollment(enrolled)), List.of());

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveGradebook(SECTION_ID, payload(change(10L, 99L, "15")), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("no está matriculado"));
        verify(gradeRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Rechaza una nota fuera del rango de la evaluación")
    void rejectsScoreOutOfRange() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), List.of());

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveGradebook(SECTION_ID, payload(change(10L, 1L, "20.01")), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("La nota debe estar entre 0 y 20"));
        verify(gradeRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Rechaza celdas duplicadas para el mismo estudiante y evaluación")
    void rejectsDuplicatedCell() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), List.of());

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveGradebook(SECTION_ID,
                        payload(change(10L, 1L, "15"), change(10L, 1L, "16")), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("está duplicada"));
        verify(gradeRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Rechaza una observación de más de 255 caracteres")
    void rejectsTooLongObservation() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), List.of());

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveGradebook(SECTION_ID,
                        payload(change(10L, 1L, "15", "x".repeat(256))), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("255"));
        verify(gradeRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Un lote con una celda inválida no guarda ninguna celda válida")
    void invalidCellAbortsWholeBatch() {
        Estudiante first = student(1L, "2026-0001", "Lucía", "Vega");
        Estudiante second = student(2L, "2026-0002", "Luis", "Gómez");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        stubOpenSection(List.of(evaluation), List.of(enrollment(first), enrollment(second)), List.of());

        assertThrows(ExcepcionApi.class, () -> service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, "15"), change(99L, 2L, "12")), "127.0.0.1", "JUnit"));

        verify(gradeRepository, never()).saveAll(anyList());
        verify(auditService, never()).log(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any());
    }

    /* ------------------------------------------------------------------ */
    /* saveGradebook: idempotencia y auditoría                            */
    /* ------------------------------------------------------------------ */

    @Test
    @DisplayName("El mismo valor no genera escritura ni auditoría")
    void sameValueIsUnchanged() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        Calificacion existing = grade(evaluation, student, "15.00", true);
        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), List.of(existing));

        DtoLibroNotasActualizado result = service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, "15")), "127.0.0.1", "JUnit");

        assertEquals(0, result.getCreated());
        assertEquals(0, result.getUpdated());
        assertEquals(0, result.getCleared());
        assertEquals(1, result.getUnchanged());
        verify(gradeRepository, never()).saveAll(anyList());
        verify(auditService, never()).log(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any());
    }

    @Test
    @DisplayName("Limpiar una celda inexistente cuenta como sin cambios")
    void clearingMissingCellIsUnchanged() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion evaluation = evaluation(10L, "Examen final", "100", "20");
        stubOpenSection(List.of(evaluation), List.of(enrollment(student)), List.of());

        DtoLibroNotasActualizado result = service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, null)), "127.0.0.1", "JUnit");

        assertEquals(0, result.getCreated());
        assertEquals(0, result.getUpdated());
        assertEquals(0, result.getCleared());
        assertEquals(1, result.getUnchanged());
        verify(gradeRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Audita una sola vez por cada evaluación afectada usando su id")
    void auditsEachAffectedEvaluation() {
        Estudiante student = student(1L, "2026-0001", "Lucía", "Vega");
        Evaluacion first = evaluation(10L, "Práctica 1", "40", "20");
        Evaluacion second = evaluation(11L, "Examen final", "60", "20");
        List<Calificacion> persisted = new ArrayList<>();
        stubOpenSection(List.of(first, second), List.of(enrollment(student)), persisted);
        when(gradeRepository.saveAll(anyList())).thenAnswer(invocation -> {
            for (Calificacion saved : invocation.<List<Calificacion>>getArgument(0)) {
                if (!persisted.contains(saved)) {
                    persisted.add(saved);
                }
            }
            return invocation.getArgument(0);
        });

        service.saveGradebook(SECTION_ID,
                payload(change(10L, 1L, "15"), change(11L, 1L, "18")), "127.0.0.1", "JUnit");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Long> entityIds = ArgumentCaptor.forClass(Long.class);
        verify(auditService, times(2)).log(any(), eq(AccionAuditoria.UPDATE), eq("EVALUACION"), anyString(),
                eq("/api/v1/portal/teacher/sections/1/gradebook"), eq("PUT"), any(), eq("SUCCESS"), any(),
                eq("tb_calificaciones"), entityIds.capture());
        assertEquals(Set.of(10L, 11L), new HashSet<>(entityIds.getAllValues()));
    }
}
