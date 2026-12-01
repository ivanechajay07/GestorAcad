package com.gestoracad.service;

import com.gestoracad.dto.DtoCompetenciaNivel;
import com.gestoracad.dto.DtoRubricaEvaluacion;
import com.gestoracad.dto.DtoRubricaNota;
import com.gestoracad.dto.DtoRubricaNotaRequest;
import com.gestoracad.dto.DtoRubricaRequest;
import com.gestoracad.entity.Acta;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.CalificacionCriterio;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.RubricaCriterio;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.repository.RepositorioActa;
import com.gestoracad.repository.RepositorioCalificacion;
import com.gestoracad.repository.RepositorioCalificacionCriterio;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioRubricaCriterio;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioRubricasImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de rúbricas por evaluación: cálculo ponderado, competencias,
 * validaciones de pesos, acta cerrada y actualización de calificaciones.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioRubricasTest {

    private static final Long EVALUATION_ID = 10L;
    private static final Long SECTION_ID = 1L;
    private static final Long STUDENT_ID = 100L;
    private static final Long TEACHER_ID = 5L;

    @Mock private RepositorioEvaluacion evaluationRepository;
    @Mock private RepositorioSeccion sectionRepository;
    @Mock private RepositorioDocente teacherRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private RepositorioCalificacion gradeRepository;
    @Mock private RepositorioRubricaCriterio rubricRepository;
    @Mock private RepositorioCalificacionCriterio criterionScoreRepository;
    @Mock private RepositorioActa actaRepository;
    @Mock private RepositorioUsuario userRepository;
    @Mock private ServicioAuditoria auditService;

    private ServicioRubricasImpl service;

    @BeforeEach
    void setUp() {
        service = new ServicioRubricasImpl(evaluationRepository, sectionRepository, teacherRepository,
                studentRepository, enrollmentRepository, gradeRepository, rubricRepository,
                criterionScoreRepository, actaRepository, userRepository, auditService);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("docente.test", null,
                        List.of(new SimpleGrantedAuthority("ROLE_DOCENTE"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /* ------------------------------------------------------------------ */
    /* Datos de apoyo                                                     */
    /* ------------------------------------------------------------------ */

    private Docente teacher() {
        Docente teacher = new Docente();
        teacher.setId(TEACHER_ID);
        teacher.setCode("DOC-001");
        teacher.setFirstName("Carla");
        teacher.setLastName("Ríos");
        teacher.setActive(true);
        return teacher;
    }

    private Seccion section() {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(1L);
        period.setCode("2026-II");
        Curso course = new Curso();
        course.setId(1L);
        course.setCode("MAT-101");
        course.setName("Matemática I");
        course.setCredits(4);
        Seccion section = new Seccion();
        section.setId(SECTION_ID);
        section.setPeriod(period);
        section.setCourse(course);
        section.setTeacher(teacher());
        section.setCode("A");
        section.setCapacity(30);
        section.setActive(true);
        return section;
    }

    private Evaluacion evaluation() {
        Evaluacion evaluation = new Evaluacion();
        evaluation.setId(EVALUATION_ID);
        evaluation.setSection(section());
        evaluation.setName("Examen final");
        evaluation.setType("FINAL");
        evaluation.setWeight(new BigDecimal("100"));
        evaluation.setMaxScore(new BigDecimal("20"));
        evaluation.setPublished(true);
        evaluation.setActive(true);
        return evaluation;
    }

    private Estudiante student() {
        Estudiante student = new Estudiante();
        student.setId(STUDENT_ID);
        student.setCode("2026-0001");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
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

    private RubricaCriterio criterion(Long id, String name, String competency, String weight, int order) {
        RubricaCriterio criterion = new RubricaCriterio();
        criterion.setId(id);
        criterion.setEvaluation(evaluation());
        criterion.setName(name);
        criterion.setCompetency(competency);
        criterion.setWeight(new BigDecimal(weight));
        criterion.setOrder(order);
        criterion.setActive(true);
        return criterion;
    }

    private Calificacion grade(Estudiante student, String score) {
        Calificacion grade = new Calificacion();
        grade.setId(50L);
        grade.setEvaluation(evaluation());
        grade.setStudent(student);
        grade.setScore(new BigDecimal(score));
        grade.setActive(true);
        return grade;
    }

    private CalificacionCriterio detail(Calificacion grade, RubricaCriterio criterion, String score) {
        CalificacionCriterio detail = new CalificacionCriterio();
        detail.setGrade(grade);
        detail.setCriterion(criterion);
        detail.setScore(new BigDecimal(score));
        detail.setActive(true);
        return detail;
    }

    private DtoRubricaNotaRequest.Criterio score(Long criterionId, String value) {
        DtoRubricaNotaRequest.Criterio item = new DtoRubricaNotaRequest.Criterio();
        item.setCriterionId(criterionId);
        item.setScore(new BigDecimal(value));
        return item;
    }

    private DtoRubricaNotaRequest notePayload(DtoRubricaNotaRequest.Criterio... criteria) {
        DtoRubricaNotaRequest dto = new DtoRubricaNotaRequest();
        dto.setCriteria(List.of(criteria));
        return dto;
    }

    private void stubTeacherOwnership() {
        Usuario user = new Usuario();
        user.setId(7L);
        user.setUsername("docente.test");
        when(userRepository.findByUsername("docente.test")).thenReturn(Optional.of(user));
        when(teacherRepository.findByUserId(7L)).thenReturn(Optional.of(teacher()));
        when(sectionRepository.findById(SECTION_ID)).thenReturn(Optional.of(section()));
        when(evaluationRepository.findById(EVALUATION_ID)).thenReturn(Optional.of(evaluation()));
    }

    private void stubOpenActa() {
        when(actaRepository.findBySectionId(SECTION_ID)).thenReturn(Optional.empty());
    }

    /* ------------------------------------------------------------------ */
    /* Cálculo ponderado y competencias                                   */
    /* ------------------------------------------------------------------ */

    @Test
    @DisplayName("Calcula la nota final ponderada y el resumen por competencia")
    void calculatesWeightedFinalScoreAndCompetencies() {
        Estudiante student = student();
        RubricaCriterio critical = criterion(1L, "Análisis", "Pensamiento crítico", "60", 1);
        RubricaCriterio communication = criterion(2L, "Sustentación", "Comunicación", "40", 2);
        Calificacion existing = grade(student, "10");
        stubTeacherOwnership();
        stubOpenActa();
        when(enrollmentRepository.findByStudentIdAndSectionId(STUDENT_ID, SECTION_ID))
                .thenReturn(Optional.of(enrollment(student)));
        when(rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(EVALUATION_ID))
                .thenReturn(List.of(critical, communication));
        when(gradeRepository.findByEvaluationIdAndStudentId(EVALUATION_ID, STUDENT_ID))
                .thenReturn(Optional.of(existing));
        when(gradeRepository.save(any(Calificacion.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(criterionScoreRepository.findByGradeIdAndCriterionId(any(), any())).thenReturn(Optional.empty());

        DtoRubricaNota result = service.saveStudentRubric(EVALUATION_ID, STUDENT_ID,
                notePayload(score(1L, "18"), score(2L, "14")), "127.0.0.1", "JUnit");

        // (18 * 60 + 14 * 40) / 2000 * 20 = 16.40
        assertEquals(new BigDecimal("16.40"), existing.getScore());
        assertEquals(new BigDecimal("16.40"), result.getFinalScore());
        assertEquals(List.of(new BigDecimal("18.00"), new BigDecimal("14.00")),
                result.getCriteria().stream().map(DtoRubricaNota.Criterio::getScore).toList());
        assertEquals(2, result.getCompetencies().size());
        assertEquals("Pensamiento crítico", result.getCompetencies().get(0).getCompetency());
        assertEquals(new BigDecimal("18.00"), result.getCompetencies().get(0).getAverage());
        assertEquals(new BigDecimal("60.00"), result.getCompetencies().get(0).getWeight());
        assertEquals("Comunicación", result.getCompetencies().get(1).getCompetency());
        assertEquals(new BigDecimal("14.00"), result.getCompetencies().get(1).getAverage());
        assertEquals(new BigDecimal("40.00"), result.getCompetencies().get(1).getWeight());
        verify(criterionScoreRepository, times(2)).save(any(CalificacionCriterio.class));
    }

    @Test
    @DisplayName("Agrupa por competencia y promedia ponderando el peso de cada criterio")
    void groupsAndWeightsCompetencies() {
        Estudiante student = student();
        RubricaCriterio first = criterion(1L, "Comprensión", "Pensamiento crítico", "30", 1);
        RubricaCriterio second = criterion(2L, "Aplicación", "Pensamiento crítico", "20", 2);
        RubricaCriterio third = criterion(3L, "Redacción", "Comunicación", "50", 3);
        Calificacion grade = grade(student, "16");
        stubTeacherOwnership();
        when(enrollmentRepository.findByStudentIdAndSectionId(STUDENT_ID, SECTION_ID))
                .thenReturn(Optional.of(enrollment(student)));
        when(rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(EVALUATION_ID))
                .thenReturn(List.of(first, second, third));
        when(gradeRepository.findByEvaluationIdAndStudentId(EVALUATION_ID, STUDENT_ID))
                .thenReturn(Optional.of(grade));
        when(criterionScoreRepository.findByGradeIdAndActiveTrue(grade.getId()))
                .thenReturn(List.of(detail(grade, first, "20"), detail(grade, second, "10"),
                        detail(grade, third, "15")));

        DtoRubricaNota result = service.getStudentRubric(EVALUATION_ID, STUDENT_ID);

        assertEquals(2, result.getCompetencies().size());
        DtoCompetenciaNivel critical = result.getCompetencies().get(0);
        assertEquals("Pensamiento crítico", critical.getCompetency());
        // (20 * 30 + 10 * 20) / 50 = 16.00
        assertEquals(new BigDecimal("16.00"), critical.getAverage());
        assertEquals(new BigDecimal("50.00"), critical.getWeight());
        DtoCompetenciaNivel communication = result.getCompetencies().get(1);
        assertEquals("Comunicación", communication.getCompetency());
        assertEquals(new BigDecimal("15.00"), communication.getAverage());
        assertEquals(new BigDecimal("50.00"), communication.getWeight());
    }

    /* ------------------------------------------------------------------ */
    /* Validaciones de pesos y acta                                      */
    /* ------------------------------------------------------------------ */

    @Test
    @DisplayName("Rechaza una rúbrica cuyos pesos no suman exactamente 100")
    void rejectsRubricWithWeightsNotSummingHundred() {
        stubTeacherOwnership();
        stubOpenActa();
        DtoRubricaRequest.Criterio first = new DtoRubricaRequest.Criterio();
        first.setName("Análisis");
        first.setWeight(new BigDecimal("60"));
        DtoRubricaRequest.Criterio second = new DtoRubricaRequest.Criterio();
        second.setName("Sustentación");
        second.setWeight(new BigDecimal("30"));
        DtoRubricaRequest dto = new DtoRubricaRequest();
        dto.setCriteria(List.of(first, second));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveTeacherRubric(EVALUATION_ID, dto, "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("exactamente 100"));
        verify(rubricRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Rechaza editar la rúbrica cuando el acta está cerrada")
    void rejectsClosedActa() {
        stubTeacherOwnership();
        Acta acta = new Acta();
        acta.setId(9L);
        acta.setSection(section());
        acta.setStatus("CERRADA");
        when(actaRepository.findBySectionId(SECTION_ID)).thenReturn(Optional.of(acta));
        DtoRubricaRequest.Criterio criterion = new DtoRubricaRequest.Criterio();
        criterion.setName("Análisis");
        criterion.setWeight(new BigDecimal("100"));
        DtoRubricaRequest dto = new DtoRubricaRequest();
        dto.setCriteria(List.of(criterion));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveTeacherRubric(EVALUATION_ID, dto, "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("acta está cerrada"));
        verify(rubricRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Rechaza puntuar un criterio que no pertenece a la evaluación")
    void rejectsForeignCriterion() {
        Estudiante student = student();
        RubricaCriterio own = criterion(1L, "Análisis", "Pensamiento crítico", "100", 1);
        stubTeacherOwnership();
        stubOpenActa();
        when(enrollmentRepository.findByStudentIdAndSectionId(STUDENT_ID, SECTION_ID))
                .thenReturn(Optional.of(enrollment(student)));
        when(rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(EVALUATION_ID))
                .thenReturn(List.of(own));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveStudentRubric(EVALUATION_ID, STUDENT_ID,
                        notePayload(score(99L, "15")), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("no pertenece a la evaluación"));
        verify(gradeRepository, never()).save(any(Calificacion.class));
    }

    @Test
    @DisplayName("Exige puntuar todos los criterios activos de la rúbrica")
    void rejectsMissingCriteria() {
        Estudiante student = student();
        RubricaCriterio first = criterion(1L, "Análisis", "Pensamiento crítico", "50", 1);
        RubricaCriterio second = criterion(2L, "Sustentación", "Comunicación", "50", 2);
        stubTeacherOwnership();
        stubOpenActa();
        when(enrollmentRepository.findByStudentIdAndSectionId(STUDENT_ID, SECTION_ID))
                .thenReturn(Optional.of(enrollment(student)));
        when(rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(EVALUATION_ID))
                .thenReturn(List.of(first, second));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.saveStudentRubric(EVALUATION_ID, STUDENT_ID,
                        notePayload(score(1L, "15")), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("faltan 1"));
        verify(gradeRepository, never()).save(any(Calificacion.class));
    }

    /* ------------------------------------------------------------------ */
    /* Alta y actualización de calificación                              */
    /* ------------------------------------------------------------------ */

    @Test
    @DisplayName("Actualiza la calificación existente en lugar de duplicarla")
    void updatesExistingGrade() {
        Estudiante student = student();
        RubricaCriterio criterion = criterion(1L, "Análisis", "Pensamiento crítico", "100", 1);
        Calificacion existing = grade(student, "05");
        stubTeacherOwnership();
        stubOpenActa();
        when(enrollmentRepository.findByStudentIdAndSectionId(STUDENT_ID, SECTION_ID))
                .thenReturn(Optional.of(enrollment(student)));
        when(rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(EVALUATION_ID))
                .thenReturn(List.of(criterion));
        when(gradeRepository.findByEvaluationIdAndStudentId(EVALUATION_ID, STUDENT_ID))
                .thenReturn(Optional.of(existing));
        when(gradeRepository.save(any(Calificacion.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(criterionScoreRepository.findByGradeIdAndCriterionId(50L, 1L)).thenReturn(Optional.empty());

        service.saveStudentRubric(EVALUATION_ID, STUDENT_ID,
                notePayload(score(1L, "17.50")), "127.0.0.1", "JUnit");

        ArgumentCaptor<Calificacion> captor = ArgumentCaptor.forClass(Calificacion.class);
        verify(gradeRepository, times(1)).save(captor.capture());
        assertSame(existing, captor.getValue());
        assertEquals(new BigDecimal("17.50"), existing.getScore());
        assertTrue(existing.isActive());
    }

    @Test
    @DisplayName("Crea la calificación cuando todavía no existe")
    void createsGradeWhenMissing() {
        Estudiante student = student();
        RubricaCriterio first = criterion(1L, "Análisis", "Pensamiento crítico", "60", 1);
        RubricaCriterio second = criterion(2L, "Sustentación", "Comunicación", "40", 2);
        stubTeacherOwnership();
        stubOpenActa();
        when(enrollmentRepository.findByStudentIdAndSectionId(STUDENT_ID, SECTION_ID))
                .thenReturn(Optional.of(enrollment(student)));
        when(rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(EVALUATION_ID))
                .thenReturn(List.of(first, second));
        when(gradeRepository.findByEvaluationIdAndStudentId(EVALUATION_ID, STUDENT_ID))
                .thenReturn(Optional.empty());
        when(gradeRepository.save(any(Calificacion.class))).thenAnswer(invocation -> {
            Calificacion saved = invocation.getArgument(0);
            saved.setId(77L);
            return saved;
        });
        when(criterionScoreRepository.findByGradeIdAndCriterionId(77L, 1L)).thenReturn(Optional.empty());
        when(criterionScoreRepository.findByGradeIdAndCriterionId(77L, 2L)).thenReturn(Optional.empty());

        DtoRubricaNota result = service.saveStudentRubric(EVALUATION_ID, STUDENT_ID,
                notePayload(score(1L, "20"), score(2L, "10")), "127.0.0.1", "JUnit");

        ArgumentCaptor<Calificacion> captor = ArgumentCaptor.forClass(Calificacion.class);
        verify(gradeRepository, times(1)).save(captor.capture());
        Calificacion created = captor.getValue();
        assertNotNull(created);
        // (20 * 60 + 10 * 40) / 2000 * 20 = 16.00
        assertEquals(new BigDecimal("16.00"), created.getScore());
        assertSame(student, created.getStudent());
        assertEquals(new BigDecimal("16.00"), result.getFinalScore());
        verify(criterionScoreRepository, times(2)).save(any(CalificacionCriterio.class));
    }

    @Test
    @DisplayName("Reemplaza los criterios anteriores con borrado lógico y crea los nuevos")
    void replacesPreviousCriteriaWithSoftDelete() {
        stubTeacherOwnership();
        stubOpenActa();
        RubricaCriterio previous = criterion(1L, "Criterio anterior", "General", "100", 1);
        when(rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(EVALUATION_ID))
                .thenReturn(List.of(previous));
        when(rubricRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        DtoRubricaRequest.Criterio criterion = new DtoRubricaRequest.Criterio();
        criterion.setName("Nuevo criterio");
        criterion.setCompetency("Comunicación");
        criterion.setWeight(new BigDecimal("100"));
        DtoRubricaRequest dto = new DtoRubricaRequest();
        dto.setCriteria(List.of(criterion));

        DtoRubricaEvaluacion result = service.saveTeacherRubric(EVALUATION_ID, dto, "127.0.0.1", "JUnit");

        assertFalse(previous.isActive());
        assertNotNull(previous.getDeletedAt());
        ArgumentCaptor<List<RubricaCriterio>> captor = ArgumentCaptor.forClass(List.class);
        verify(rubricRepository, times(2)).saveAll(captor.capture());
        RubricaCriterio created = captor.getAllValues().get(1).get(0);
        assertEquals("Nuevo criterio", created.getName());
        assertEquals(new BigDecimal("100.00"), result.getTotalWeight());
        assertEquals(1, result.getCriteria().size());
        assertEquals("Comunicación", result.getCriteria().get(0).getCompetency());
    }
}
