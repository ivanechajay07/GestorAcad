package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoCompetenciaNivel;
import com.gestoracad.dto.DtoRubricaCriterio;
import com.gestoracad.dto.DtoRubricaEvaluacion;
import com.gestoracad.dto.DtoRubricaNota;
import com.gestoracad.dto.DtoRubricaNotaRequest;
import com.gestoracad.dto.DtoRubricaRequest;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.CalificacionCriterio;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.RubricaCriterio;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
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
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioRubricas;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementación de rúbricas por evaluación y evaluación por competencias.
 * La nota final se obtiene como suma ponderada de los criterios y actualiza la
 * calificación única de la evaluación y el estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioRubricasImpl implements ServicioRubricas {

    private static final String MODULE = "EVALUACION";
    private static final String ENTITY_CRITERIA = "tb_rubrica_criterios";
    private static final String ENTITY_SCORES = "tb_calificacion_criterios";
    private static final String NO_COMPETENCY = "Sin competencia";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWENTY = new BigDecimal("20");
    private static final BigDecimal TWO_THOUSAND = new BigDecimal("2000");

    private final RepositorioEvaluacion evaluationRepository;
    private final RepositorioSeccion sectionRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioCalificacion gradeRepository;
    private final RepositorioRubricaCriterio rubricRepository;
    private final RepositorioCalificacionCriterio criterionScoreRepository;
    private final RepositorioActa actaRepository;
    private final RepositorioUsuario userRepository;
    private final ServicioAuditoria auditService;

    public ServicioRubricasImpl(RepositorioEvaluacion evaluationRepository,
                                RepositorioSeccion sectionRepository,
                                RepositorioDocente teacherRepository,
                                RepositorioEstudiante studentRepository,
                                RepositorioMatricula enrollmentRepository,
                                RepositorioCalificacion gradeRepository,
                                RepositorioRubricaCriterio rubricRepository,
                                RepositorioCalificacionCriterio criterionScoreRepository,
                                RepositorioActa actaRepository,
                                RepositorioUsuario userRepository,
                                ServicioAuditoria auditService) {
        this.evaluationRepository = evaluationRepository;
        this.sectionRepository = sectionRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.rubricRepository = rubricRepository;
        this.criterionScoreRepository = criterionScoreRepository;
        this.actaRepository = actaRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoRubricaEvaluacion getTeacherRubric(Long evaluationId) {
        Evaluacion evaluation = ownedEvaluation(evaluationId);
        return buildDefinition(evaluation.getId(),
                rubricRepository.findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(evaluationId));
    }

    @Override
    @Transactional
    public DtoRubricaEvaluacion saveTeacherRubric(Long evaluationId, DtoRubricaRequest dto,
                                                   String clientIp, String userAgent) {
        Evaluacion evaluation = ownedEvaluation(evaluationId);
        ensureOpen(evaluation.getSection().getId());
        if (dto == null || dto.getCriteria() == null || dto.getCriteria().isEmpty()) {
            throw new ExcepcionApi("La rúbrica debe tener al menos un criterio");
        }

        BigDecimal total = BigDecimal.ZERO;
        for (DtoRubricaRequest.Criterio criterion : dto.getCriteria()) {
            if (criterion.getName() == null || criterion.getName().isBlank()) {
                throw new ExcepcionApi("El nombre del criterio es obligatorio");
            }
            if (criterion.getWeight() == null) {
                throw new ExcepcionApi("El peso del criterio es obligatorio");
            }
            if (criterion.getWeight().compareTo(BigDecimal.ZERO) < 0
                    || criterion.getWeight().compareTo(HUNDRED) > 0) {
                throw new ExcepcionApi("El peso del criterio debe estar entre 0 y 100");
            }
            total = total.add(criterion.getWeight().setScale(2, RoundingMode.HALF_UP));
        }
        if (total.compareTo(HUNDRED) != 0) {
            throw new ExcepcionApi("La suma de los pesos de la rúbrica debe ser exactamente 100 (actual: "
                    + total.stripTrailingZeros().toPlainString() + ")");
        }

        List<RubricaCriterio> previous = rubricRepository
                .findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(evaluationId);
        LocalDateTime now = LocalDateTime.now();
        for (RubricaCriterio criterion : previous) {
            criterion.setActive(false);
            criterion.setDeletedAt(now);
        }
        if (!previous.isEmpty()) {
            rubricRepository.saveAll(previous);
        }

        List<RubricaCriterio> created = new ArrayList<>();
        int index = 1;
        for (DtoRubricaRequest.Criterio item : dto.getCriteria()) {
            RubricaCriterio entity = new RubricaCriterio();
            entity.setEvaluation(evaluation);
            entity.setName(item.getName().trim());
            entity.setDescription(trimToNull(item.getDescription()));
            entity.setCompetency(trimToNull(item.getCompetency()));
            entity.setWeight(item.getWeight().setScale(2, RoundingMode.HALF_UP));
            entity.setOrder(item.getOrder() == null ? index : item.getOrder());
            entity.setActive(true);
            entity.setDeletedAt(null);
            created.add(entity);
            index++;
        }
        List<RubricaCriterio> saved = rubricRepository.saveAll(created);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Rúbrica actualizada con " + saved.size() + " criterios en la evaluación " + evaluation.getName(),
                "/api/v1/portal/teacher/evaluations/" + evaluationId + "/rubric", "PUT",
                clientIp, "SUCCESS", userAgent, ENTITY_CRITERIA, evaluationId);

        return buildDefinition(evaluationId, saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoRubricaNota getStudentRubric(Long evaluationId, Long studentId) {
        Evaluacion evaluation = ownedEvaluation(evaluationId);
        Estudiante student = enrolledStudent(evaluation.getSection(), studentId);
        return loadStudentRubric(evaluation, student, false);
    }

    @Override
    @Transactional
    public DtoRubricaNota saveStudentRubric(Long evaluationId, Long studentId, DtoRubricaNotaRequest dto,
                                            String clientIp, String userAgent) {
        Evaluacion evaluation = ownedEvaluation(evaluationId);
        ensureOpen(evaluation.getSection().getId());
        Estudiante student = enrolledStudent(evaluation.getSection(), studentId);

        List<RubricaCriterio> criteria = rubricRepository
                .findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(evaluationId);
        if (criteria.isEmpty()) {
            throw new ExcepcionApi("La evaluación no tiene una rúbrica configurada");
        }
        if (sumWeights(criteria).compareTo(HUNDRED) != 0) {
            throw new ExcepcionApi("La rúbrica no está correctamente ponderada: los pesos deben sumar 100");
        }
        Map<Long, BigDecimal> scores = validateScores(dto, criteria);
        String observation = normalizeObservation(dto.getObservation());
        BigDecimal finalScore = calculateFinalScore(criteria, scores, evaluation.getMaxScore());

        Calificacion grade = gradeRepository.findByEvaluationIdAndStudentId(evaluationId, student.getId())
                .orElseGet(Calificacion::new);
        grade.setEvaluation(evaluation);
        grade.setStudent(student);
        grade.setScore(finalScore);
        grade.setObservation(observation);
        grade.setActive(true);
        grade.setDeletedAt(null);
        Calificacion savedGrade = gradeRepository.save(grade);

        for (RubricaCriterio criterion : criteria) {
            CalificacionCriterio detail = criterionScoreRepository
                    .findByGradeIdAndCriterionId(savedGrade.getId(), criterion.getId())
                    .orElseGet(CalificacionCriterio::new);
            detail.setGrade(savedGrade);
            detail.setCriterion(criterion);
            detail.setScore(scores.get(criterion.getId()));
            detail.setActive(true);
            detail.setDeletedAt(null);
            criterionScoreRepository.save(detail);
        }

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Rúbrica puntuada para " + student.getCode() + " en la evaluación " + evaluation.getName()
                        + " (nota " + finalScore.toPlainString() + ")",
                "/api/v1/portal/teacher/evaluations/" + evaluationId + "/students/" + studentId + "/rubric",
                "PUT", clientIp, "SUCCESS", userAgent, ENTITY_SCORES, evaluationId);

        return buildStudentRubric(evaluation, student, criteria, scores, savedGrade, false);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoRubricaNota getMyRubric(Long evaluationId) {
        Evaluacion evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        ensureActive(evaluation);
        Estudiante student = currentStudent();
        boolean enrolled = enrollmentRepository
                .findByStudentIdAndSectionId(student.getId(), evaluation.getSection().getId())
                .filter(Matricula::isActive)
                .isPresent();
        if (!enrolled) {
            throw new ExcepcionApi("No estás matriculado en la sección de esta evaluación", HttpStatus.FORBIDDEN);
        }
        return loadStudentRubric(evaluation, student, !evaluation.isPublished());
    }

    private DtoRubricaNota loadStudentRubric(Evaluacion evaluation, Estudiante student, boolean hideScores) {
        List<RubricaCriterio> criteria = rubricRepository
                .findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(evaluation.getId());
        Calificacion grade = gradeRepository
                .findByEvaluationIdAndStudentId(evaluation.getId(), student.getId())
                .filter(Calificacion::isActive)
                .orElse(null);

        Map<Long, BigDecimal> scores = new LinkedHashMap<>();
        if (grade != null) {
            for (CalificacionCriterio detail : criterionScoreRepository.findByGradeIdAndActiveTrue(grade.getId())) {
                if (detail.getCriterion() != null) {
                    scores.put(detail.getCriterion().getId(), detail.getScore());
                }
            }
        }
        return buildStudentRubric(evaluation, student, criteria, scores, grade, hideScores);
    }

    private DtoRubricaEvaluacion buildDefinition(Long evaluationId, List<RubricaCriterio> criteria) {
        DtoRubricaEvaluacion dto = new DtoRubricaEvaluacion();
        dto.setEvaluationId(evaluationId);
        BigDecimal total = BigDecimal.ZERO;
        for (RubricaCriterio criterion : criteria) {
            dto.getCriteria().add(toCriterionDto(evaluationId, criterion));
            total = total.add(weightOf(criterion));
        }
        dto.setTotalWeight(total.setScale(2, RoundingMode.HALF_UP));
        dto.setCompetencies(buildCompetencies(criteria, Map.of()));
        return dto;
    }

    private DtoRubricaNota buildStudentRubric(Evaluacion evaluation, Estudiante student,
                                              List<RubricaCriterio> criteria,
                                              Map<Long, BigDecimal> scores,
                                              Calificacion grade,
                                              boolean hideScores) {
        DtoRubricaNota dto = new DtoRubricaNota();
        dto.setEvaluationId(evaluation.getId());
        dto.setStudentId(student.getId());
        dto.setStudentCode(student.getCode());
        dto.setStudentName(((student.getFirstName() == null ? "" : student.getFirstName()) + " "
                + (student.getLastName() == null ? "" : student.getLastName())).trim());
        for (RubricaCriterio criterion : criteria) {
            DtoRubricaNota.Criterio item = new DtoRubricaNota.Criterio();
            item.setCriterionId(criterion.getId());
            item.setName(criterion.getName());
            item.setDescription(criterion.getDescription());
            item.setCompetency(criterion.getCompetency());
            item.setWeight(weightOf(criterion));
            item.setOrder(criterion.getOrder());
            item.setScore(hideScores ? null
                    : (criterion.getId() == null ? null : scores.get(criterion.getId())));
            dto.getCriteria().add(item);
        }
        if (!hideScores && grade != null) {
            dto.setFinalScore(grade.getScore());
            dto.setObservation(grade.getObservation());
        }
        dto.setCompetencies(buildCompetencies(criteria, hideScores ? Map.of() : scores));
        return dto;
    }

    private DtoRubricaCriterio toCriterionDto(Long evaluationId, RubricaCriterio criterion) {
        DtoRubricaCriterio dto = new DtoRubricaCriterio();
        dto.setId(criterion.getId());
        dto.setEvaluationId(evaluationId);
        dto.setName(criterion.getName());
        dto.setDescription(criterion.getDescription());
        dto.setCompetency(criterion.getCompetency());
        dto.setWeight(weightOf(criterion));
        dto.setOrder(criterion.getOrder());
        return dto;
    }

    private List<DtoCompetenciaNivel> buildCompetencies(List<RubricaCriterio> criteria,
                                                        Map<Long, BigDecimal> scores) {
        Map<String, List<RubricaCriterio>> grouped = new LinkedHashMap<>();
        for (RubricaCriterio criterion : criteria) {
            grouped.computeIfAbsent(competencyName(criterion), key -> new ArrayList<>()).add(criterion);
        }

        List<DtoCompetenciaNivel> result = new ArrayList<>();
        for (Map.Entry<String, List<RubricaCriterio>> entry : grouped.entrySet()) {
            BigDecimal weight = BigDecimal.ZERO;
            BigDecimal weighted = BigDecimal.ZERO;
            BigDecimal scoredWeight = BigDecimal.ZERO;
            for (RubricaCriterio criterion : entry.getValue()) {
                BigDecimal criterionWeight = weightOf(criterion);
                weight = weight.add(criterionWeight);
                BigDecimal score = criterion.getId() == null ? null : scores.get(criterion.getId());
                if (score != null) {
                    weighted = weighted.add(score.multiply(criterionWeight));
                    scoredWeight = scoredWeight.add(criterionWeight);
                }
            }
            DtoCompetenciaNivel level = new DtoCompetenciaNivel();
            level.setCompetency(entry.getKey());
            level.setWeight(weight.setScale(2, RoundingMode.HALF_UP));
            level.setAverage(scoredWeight.compareTo(BigDecimal.ZERO) > 0
                    ? weighted.divide(scoredWeight, 2, RoundingMode.HALF_UP)
                    : null);
            result.add(level);
        }
        return result;
    }

    private Map<Long, BigDecimal> validateScores(DtoRubricaNotaRequest dto, List<RubricaCriterio> criteria) {
        if (dto == null || dto.getCriteria() == null || dto.getCriteria().isEmpty()) {
            throw new ExcepcionApi("Debes puntuar todos los criterios de la rúbrica");
        }
        Map<Long, RubricaCriterio> byId = criteria.stream()
                .collect(Collectors.toMap(RubricaCriterio::getId, criterion -> criterion));
        Map<Long, BigDecimal> scores = new LinkedHashMap<>();
        for (DtoRubricaNotaRequest.Criterio item : dto.getCriteria()) {
            if (item.getCriterionId() == null) {
                throw new ExcepcionApi("El criterio es obligatorio");
            }
            if (!byId.containsKey(item.getCriterionId())) {
                throw new ExcepcionApi("El criterio " + item.getCriterionId()
                        + " no pertenece a la evaluación");
            }
            if (item.getScore() == null) {
                throw new ExcepcionApi("El puntaje del criterio es obligatorio");
            }
            if (item.getScore().compareTo(BigDecimal.ZERO) < 0
                    || item.getScore().compareTo(TWENTY) > 0) {
                throw new ExcepcionApi("El puntaje del criterio debe estar entre 0 y 20");
            }
            if (scores.containsKey(item.getCriterionId())) {
                throw new ExcepcionApi("El criterio " + item.getCriterionId() + " está duplicado");
            }
            scores.put(item.getCriterionId(), item.getScore().setScale(2, RoundingMode.HALF_UP));
        }
        Set<Long> missing = new LinkedHashSet<>(byId.keySet());
        missing.removeAll(scores.keySet());
        if (!missing.isEmpty()) {
            throw new ExcepcionApi("Debes puntuar todos los criterios de la rúbrica (faltan "
                    + missing.size() + ")");
        }
        return scores;
    }

    private BigDecimal calculateFinalScore(List<RubricaCriterio> criteria,
                                           Map<Long, BigDecimal> scores,
                                           BigDecimal maxScore) {
        BigDecimal total = BigDecimal.ZERO;
        for (RubricaCriterio criterion : criteria) {
            BigDecimal score = scores.get(criterion.getId());
            if (score == null) {
                continue;
            }
            total = total.add(score.multiply(weightOf(criterion)));
        }
        BigDecimal maximum = maxScore == null ? TWENTY : maxScore;
        return total.multiply(maximum).divide(TWO_THOUSAND, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal sumWeights(List<RubricaCriterio> criteria) {
        return criteria.stream()
                .map(this::weightOf)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal weightOf(RubricaCriterio criterion) {
        return criterion.getWeight() == null ? BigDecimal.ZERO : criterion.getWeight();
    }

    private String competencyName(RubricaCriterio criterion) {
        if (criterion.getCompetency() == null || criterion.getCompetency().isBlank()) {
            return NO_COMPETENCY;
        }
        return criterion.getCompetency().trim();
    }

    private String normalizeObservation(String observation) {
        if (observation == null) {
            return null;
        }
        String trimmed = observation.trim();
        if (trimmed.length() > 255) {
            throw new ExcepcionApi("La observación no puede exceder 255 caracteres");
        }
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Estudiante enrolledStudent(Seccion section, Long studentId) {
        Matricula enrollment = enrollmentRepository
                .findByStudentIdAndSectionId(studentId, section.getId())
                .filter(Matricula::isActive)
                .orElseThrow(() -> new ExcepcionApi(
                        "El estudiante " + studentId + " no está matriculado en la sección", HttpStatus.FORBIDDEN));
        return enrollment.getStudent();
    }

    private Evaluacion ownedEvaluation(Long evaluationId) {
        Evaluacion evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        ensureActive(evaluation);
        Docente teacher = currentTeacher();
        Seccion section = sectionRepository.findById(evaluation.getSection().getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Sección", "id", evaluation.getSection().getId()));
        if (section.getTeacher() == null || !Objects.equals(section.getTeacher().getId(), teacher.getId())) {
            throw new ExcepcionApi("No tienes acceso a una evaluación que no pertenece a tus secciones",
                    HttpStatus.FORBIDDEN);
        }
        return evaluation;
    }

    private void ensureActive(Evaluacion evaluation) {
        if (!evaluation.isActive()) {
            throw new ExcepcionApi("La evaluación está inactiva y no admite rúbricas");
        }
    }

    private void ensureOpen(Long sectionId) {
        actaRepository.findBySectionId(sectionId)
                .filter(acta -> "CERRADA".equals(acta.getStatus()))
                .ifPresent(acta -> {
                    throw new ExcepcionApi("El acta está cerrada: no se puede editar la rúbrica ni puntuar");
                });
    }

    private Docente currentTeacher() {
        Usuario user = currentUser();
        return teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionApi(
                        "La cuenta no tiene una ficha de docente vinculada", HttpStatus.FORBIDDEN));
    }

    private Estudiante currentStudent() {
        Usuario user = currentUser();
        return studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Ficha de estudiante", "usuario", user.getUsername()));
    }

    private Usuario currentUser() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }
}
