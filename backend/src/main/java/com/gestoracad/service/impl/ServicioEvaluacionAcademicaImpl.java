package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoAsistencia;
import com.gestoracad.dto.DtoCalificacion;
import com.gestoracad.dto.DtoEvaluacion;
import com.gestoracad.dto.DtoGuardarLibroNotas;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoLibroNotasActualizado;
import com.gestoracad.entity.Acta;
import com.gestoracad.entity.ActaDetalle;
import com.gestoracad.entity.Asistencia;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.ParametroSistema;
import com.gestoracad.entity.Seccion;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorAsistencia;
import com.gestoracad.mapper.MapeadorCalificacion;
import com.gestoracad.mapper.MapeadorEvaluacion;
import com.gestoracad.repository.RepositorioActa;
import com.gestoracad.repository.RepositorioActaDetalle;
import com.gestoracad.repository.RepositorioAsistencia;
import com.gestoracad.repository.RepositorioCalificacion;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioParametroSistema;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioEvaluacionAcademica;
import com.gestoracad.service.ServicioExpedienteAcademico;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementación del ciclo de evaluación: evaluaciones, notas, asistencia y actas.
 * Una vez cerrada el acta, las notas, evaluaciones y asistencia quedan bloqueadas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioEvaluacionAcademicaImpl implements ServicioEvaluacionAcademica {

    private static final String MODULE = "EVALUACION";
    private static final String ENTITY = "tb_evaluaciones";
    private static final String PARAM_MIN_GRADE = "NOTA_MINIMA_APROBATORIA";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWENTY = new BigDecimal("20");
    private static final Set<String> ATTENDANCE_STATUS = Set.of("PRESENTE", "AUSENTE", "TARDANZA", "JUSTIFICADO");

    private final RepositorioSeccion sectionRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioEvaluacion evaluationRepository;
    private final RepositorioCalificacion gradeRepository;
    private final RepositorioAsistencia attendanceRepository;
    private final RepositorioActa actaRepository;
    private final RepositorioActaDetalle actaDetailRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioParametroSistema parameterRepository;
    private final MapeadorEvaluacion evaluationMapper;
    private final MapeadorCalificacion gradeMapper;
    private final MapeadorAsistencia attendanceMapper;
    private final ServicioAuditoria auditService;
    private final ServicioExpedienteAcademico expedienteService;

    public ServicioEvaluacionAcademicaImpl(RepositorioSeccion sectionRepository,
                                            RepositorioMatricula enrollmentRepository,
                                            RepositorioEvaluacion evaluationRepository,
                                            RepositorioCalificacion gradeRepository,
                                            RepositorioAsistencia attendanceRepository,
                                            RepositorioActa actaRepository,
                                            RepositorioActaDetalle actaDetailRepository,
                                            RepositorioEstudiante studentRepository,
                                            RepositorioParametroSistema parameterRepository,
                                            MapeadorEvaluacion evaluationMapper,
                                            MapeadorCalificacion gradeMapper,
                                            MapeadorAsistencia attendanceMapper,
                                            ServicioAuditoria auditService,
                                            ServicioExpedienteAcademico expedienteService) {
        this.sectionRepository = sectionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.evaluationRepository = evaluationRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
        this.actaRepository = actaRepository;
        this.actaDetailRepository = actaDetailRepository;
        this.studentRepository = studentRepository;
        this.parameterRepository = parameterRepository;
        this.evaluationMapper = evaluationMapper;
        this.gradeMapper = gradeMapper;
        this.attendanceMapper = attendanceMapper;
        this.auditService = auditService;
        this.expedienteService = expedienteService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoEvaluacion> getEvaluations(Long sectionId) {
        ensureSection(sectionId);
        return evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(sectionId)
                .stream()
                .map(evaluationMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DtoEvaluacion createEvaluation(Long sectionId, DtoEvaluacion dto, String clientIp, String userAgent) {
        Seccion section = ensureSection(sectionId);
        ensureOpen(sectionId);
        if (evaluationRepository.existsBySectionIdAndNameIgnoreCase(sectionId, dto.getName().trim())) {
            throw new ExcepcionApi("Ya existe una evaluación con ese nombre en la sección");
        }
        BigDecimal total = evaluationRepository.sumWeightBySectionId(sectionId).add(dto.getWeight());
        if (total.compareTo(HUNDRED) > 0) {
            throw new ExcepcionApi("La suma de pesos no puede exceder 100 (actual: " + total + ")");
        }

        Evaluacion entity = new Evaluacion();
        entity.setSection(section);
        evaluationMapper.updateEntity(entity, dto);
        entity.setType(dto.getType().toUpperCase());
        entity.setActive(true);
        Evaluacion saved = evaluationRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, MODULE,
                "Evaluación creada: " + saved.getName() + " (" + section.getCourse().getCode() + "-" + section.getCode() + ")",
                "/api/v1/sections/" + sectionId + "/evaluations", "POST", clientIp, "SUCCESS", userAgent,
                ENTITY, saved.getId());

        return evaluationMapper.toDto(saved);
    }

    @Override
    @Transactional
    public DtoEvaluacion updateEvaluation(Long evaluationId, DtoEvaluacion dto, String clientIp, String userAgent) {
        Evaluacion entity = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        Long sectionId = entity.getSection().getId();
        ensureOpen(sectionId);
        if (!entity.getName().equalsIgnoreCase(dto.getName())
                && evaluationRepository.existsBySectionIdAndNameIgnoreCase(sectionId, dto.getName().trim())) {
            throw new ExcepcionApi("Ya existe una evaluación con ese nombre en la sección");
        }
        BigDecimal total = evaluationRepository.sumWeightBySectionId(sectionId)
                .subtract(entity.getWeight())
                .add(dto.getWeight());
        if (total.compareTo(HUNDRED) > 0) {
            throw new ExcepcionApi("La suma de pesos no puede exceder 100 (actual: " + total + ")");
        }

        evaluationMapper.updateEntity(entity, dto);
        entity.setType(dto.getType().toUpperCase());
        Evaluacion saved = evaluationRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Evaluación actualizada: " + saved.getName(),
                "/api/v1/evaluations/" + evaluationId, "PUT", clientIp, "SUCCESS", userAgent, ENTITY, evaluationId);

        return evaluationMapper.toDto(saved);
    }

    @Override
    @Transactional
    public void deleteEvaluation(Long evaluationId, String clientIp, String userAgent) {
        Evaluacion entity = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        ensureOpen(entity.getSection().getId());

        LocalDateTime now = LocalDateTime.now();
        List<Calificacion> grades = gradeRepository.findByEvaluationIdAndActiveTrue(evaluationId);
        for (Calificacion grade : grades) {
            grade.setActive(false);
            grade.setDeletedAt(now);
        }
        if (!grades.isEmpty()) {
            gradeRepository.saveAll(grades);
        }

        entity.setActive(false);
        entity.setDeletedAt(now);
        evaluationRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.DELETE, MODULE,
                "Evaluación desactivada: " + entity.getName() + " (" + grades.size() + " calificaciones retiradas)",
                "/api/v1/evaluations/" + evaluationId, "DELETE", clientIp, "SUCCESS", userAgent, ENTITY, evaluationId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoCalificacion> getGrades(Long evaluationId) {
        Evaluacion evaluation = requireActiveEvaluation(evaluationId);
        Map<Long, Calificacion> grades = gradeRepository.findByEvaluationIdAndActiveTrue(evaluationId)
                .stream()
                .collect(Collectors.toMap(g -> g.getStudent().getId(), g -> g));

        return enrollmentRepository.findActiveBySectionId(evaluation.getSection().getId())
                .stream()
                .map(Matricula::getStudent)
                .map(student -> {
                    Calificacion grade = grades.get(student.getId());
                    DtoCalificacion dto = new DtoCalificacion();
                    dto.setEvaluationId(evaluationId);
                    dto.setStudentId(student.getId());
                    dto.setStudentCode(student.getCode());
                    dto.setStudentName((student.getFirstName() + " " + student.getLastName()).trim());
                    dto.setScore(grade == null ? null : grade.getScore());
                    dto.setObservation(grade == null ? null : grade.getObservation());
                    dto.setActive(grade == null || grade.isActive());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void saveGrades(Long evaluationId, List<DtoCalificacion> grades, String clientIp, String userAgent) {
        Evaluacion evaluation = requireActiveEvaluation(evaluationId);
        Long sectionId = evaluation.getSection().getId();
        ensureOpen(sectionId);
        Set<Long> enrolled = enrolledIds(sectionId);
        BigDecimal max = evaluation.getMaxScore();

        for (DtoCalificacion dto : grades) {
            if (!enrolled.contains(dto.getStudentId())) {
                throw new ExcepcionApi("El estudiante " + dto.getStudentId() + " no está matriculado en la sección");
            }
            if (dto.getScore() == null) {
                gradeRepository.findByEvaluationIdAndStudentId(evaluationId, dto.getStudentId())
                        .filter(Calificacion::isActive)
                        .ifPresent(existing -> {
                            existing.setActive(false);
                            existing.setDeletedAt(LocalDateTime.now());
                            gradeRepository.save(existing);
                        });
                continue;
            }
            if (dto.getScore().compareTo(BigDecimal.ZERO) < 0 || dto.getScore().compareTo(max) > 0) {
                throw new ExcepcionApi("La nota debe estar entre 0 y " + max);
            }
            Estudiante student = studentRepository.findById(dto.getStudentId())
                    .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Estudiante", "id", dto.getStudentId()));
            Calificacion entity = gradeRepository.findByEvaluationIdAndStudentId(evaluationId, student.getId())
                    .orElseGet(Calificacion::new);
            entity.setEvaluation(evaluation);
            entity.setStudent(student);
            entity.setScore(dto.getScore());
            entity.setObservation(dto.getObservation());
            entity.setActive(true);
            entity.setDeletedAt(null);
            gradeRepository.save(entity);
        }

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Notas registradas en evaluación " + evaluation.getName(),
                "/api/v1/evaluations/" + evaluationId + "/grades", "PUT", clientIp, "SUCCESS", userAgent,
                "tb_calificaciones", evaluationId);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoLibroNotas getGradebook(Long sectionId) {
        Seccion section = ensureSection(sectionId);
        return buildGradebook(section);
    }

    @Override
    @Transactional
    public DtoLibroNotasActualizado saveGradebook(Long sectionId, DtoGuardarLibroNotas dto,
                                                  String clientIp, String userAgent) {
        Seccion section = ensureSection(sectionId);
        ensureOpen(sectionId);

        List<Evaluacion> evaluations = evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(sectionId);
        Map<Long, Evaluacion> evaluationsById = evaluations.stream()
                .collect(Collectors.toMap(Evaluacion::getId, evaluation -> evaluation));
        List<Matricula> enrollments = enrollmentRepository.findActiveBySectionId(sectionId);
        Map<Long, Estudiante> studentsById = enrollments.stream()
                .map(Matricula::getStudent)
                .collect(Collectors.toMap(Estudiante::getId, student -> student));
        Map<String, Calificacion> existing = gradeRepository.findAllBySectionId(sectionId).stream()
                .collect(Collectors.toMap(
                        grade -> gradeKey(grade.getEvaluation().getId(), grade.getStudent().getId()),
                        grade -> grade,
                        (first, second) -> first));

        Set<String> seen = new HashSet<>();
        Map<Long, int[]> countsByEvaluation = new HashMap<>();
        List<Calificacion> toSave = new ArrayList<>();
        int created = 0;
        int updated = 0;
        int cleared = 0;
        int reactivated = 0;
        int unchanged = 0;

        for (DtoGuardarLibroNotas.CambioNota change : dto.getChanges()) {
            String key = gradeKey(change.getEvaluationId(), change.getStudentId());
            if (!seen.add(key)) {
                throw new ExcepcionApi("La celda del estudiante " + change.getStudentId()
                        + " en la evaluación " + change.getEvaluationId() + " está duplicada");
            }
            Evaluacion evaluation = evaluationsById.get(change.getEvaluationId());
            if (evaluation == null) {
                throw new ExcepcionApi("La evaluación " + change.getEvaluationId()
                        + " no pertenece a esta sección o está inactiva");
            }
            Estudiante student = studentsById.get(change.getStudentId());
            if (student == null) {
                throw new ExcepcionApi("El estudiante " + change.getStudentId() + " no está matriculado en la sección");
            }
            if (change.getObservation() != null && change.getObservation().trim().length() > 255) {
                throw new ExcepcionApi("La observación no puede exceder 255 caracteres");
            }

            int[] counts = countsByEvaluation.computeIfAbsent(evaluation.getId(), id -> new int[4]);
            Calificacion grade = existing.get(key);

            if (change.getScore() == null) {
                if (grade != null && grade.isActive()) {
                    grade.setActive(false);
                    grade.setDeletedAt(LocalDateTime.now());
                    toSave.add(grade);
                    cleared++;
                    counts[2]++;
                } else {
                    unchanged++;
                }
                continue;
            }

            BigDecimal score = change.getScore();
            if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(evaluation.getMaxScore()) > 0) {
                throw new ExcepcionApi("La nota debe estar entre 0 y " + evaluation.getMaxScore()
                        + " en la evaluación " + evaluation.getName());
            }
            score = score.setScale(2, RoundingMode.HALF_UP);
            String observation = normalizeObservation(change.getObservation());

            if (grade == null) {
                grade = new Calificacion();
                grade.setEvaluation(evaluation);
                grade.setStudent(student);
                grade.setScore(score);
                grade.setObservation(observation);
                grade.setActive(true);
                grade.setDeletedAt(null);
                toSave.add(grade);
                existing.put(key, grade);
                created++;
                counts[0]++;
                continue;
            }

            boolean wasActive = grade.isActive();
            boolean changed = !wasActive
                    || grade.getScore() == null
                    || grade.getScore().compareTo(score) != 0
                    || !Objects.equals(observation, grade.getObservation());
            grade.setScore(score);
            grade.setObservation(observation);
            grade.setActive(true);
            grade.setDeletedAt(null);
            if (!changed) {
                unchanged++;
                continue;
            }
            toSave.add(grade);
            if (wasActive) {
                updated++;
                counts[1]++;
            } else {
                reactivated++;
                counts[3]++;
            }
        }

        if (!toSave.isEmpty()) {
            gradeRepository.saveAll(toSave);
            for (Map.Entry<Long, int[]> entry : countsByEvaluation.entrySet()) {
                int[] counts = entry.getValue();
                int total = counts[0] + counts[1] + counts[2] + counts[3];
                if (total == 0) continue;
                Evaluacion evaluation = evaluationsById.get(entry.getKey());
                String detail = counts[0] + " nuevas, " + counts[1] + " modificadas y "
                        + counts[2] + " retiradas";
                if (counts[3] > 0) {
                    detail += " (" + counts[3] + " reactivadas)";
                }
                auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                        "Libro de notas actualizado: " + detail + " en " + evaluation.getName(),
                        "/api/v1/portal/teacher/sections/" + sectionId + "/gradebook", "PUT",
                        clientIp, "SUCCESS", userAgent, "tb_calificaciones", evaluation.getId());
            }
        }

        DtoLibroNotasActualizado result = new DtoLibroNotasActualizado();
        result.setCreated(created);
        result.setUpdated(updated);
        result.setCleared(cleared);
        result.setReactivated(reactivated);
        result.setUnchanged(unchanged);
        result.setSavedAt(LocalDateTime.now());
        result.setGradebook(buildGradebook(section));
        return result;
    }

    private DtoLibroNotas buildGradebook(Seccion section) {
        Long sectionId = section.getId();
        List<Evaluacion> evaluations = evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(sectionId);
        List<Matricula> enrollments = enrollmentRepository.findActiveBySectionId(sectionId);
        List<Calificacion> grades = gradeRepository.findAllBySectionId(sectionId)
                .stream()
                .filter(Calificacion::isActive)
                .collect(Collectors.toList());
        Acta acta = actaRepository.findBySectionId(sectionId).orElse(null);
        boolean closed = acta != null && "CERRADA".equals(acta.getStatus());
        BigDecimal minimum = minGrade();
        BigDecimal totalWeight = evaluations.stream()
                .map(Evaluacion::getWeight)
                .filter(weight -> weight != null && weight.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Calificacion> gradesByKey = grades.stream()
                .collect(Collectors.toMap(
                        grade -> gradeKey(grade.getEvaluation().getId(), grade.getStudent().getId()),
                        grade -> grade,
                        (first, second) -> first));
        Map<Long, ActaDetalle> detailsByStudent = closed
                ? actaDetailRepository.findByActaId(acta.getId()).stream()
                        .collect(Collectors.toMap(detail -> detail.getStudent().getId(), detail -> detail,
                                (first, second) -> first))
                : Map.of();

        DtoLibroNotas book = new DtoLibroNotas();
        book.setSectionId(sectionId);
        book.setPeriodCode(section.getPeriod() == null ? null : section.getPeriod().getCode());
        book.setCourseCode(section.getCourse().getCode());
        book.setCourseName(section.getCourse().getName());
        book.setSectionCode(section.getCode());
        book.setSchedule(section.getSchedule());
        book.setActaStatus(closed ? "CERRADA" : "ABIERTA");
        if (acta != null) {
            book.setClosedAt(acta.getClosedAt());
            book.setClosedBy(acta.getClosedBy());
        }
        book.setMinimumGrade(minimum);
        book.setTotalWeight(totalWeight);
        book.setWeightsComplete(totalWeight.compareTo(HUNDRED) == 0);
        book.setEditable(!closed);
        book.setStudentCount(enrollments.size());
        book.setEvaluationCount(evaluations.size());

        Map<Long, Integer> gradedByEvaluation = new HashMap<>();
        for (Calificacion grade : grades) {
            gradedByEvaluation.merge(grade.getEvaluation().getId(), 1, Integer::sum);
        }

        for (Evaluacion evaluation : evaluations) {
            DtoLibroNotas.EvaluacionLibro item = new DtoLibroNotas.EvaluacionLibro();
            item.setId(evaluation.getId());
            item.setName(evaluation.getName());
            item.setType(evaluation.getType());
            item.setWeight(evaluation.getWeight());
            item.setMaxScore(evaluation.getMaxScore());
            item.setDate(evaluation.getDate());
            item.setPublished(evaluation.isPublished());
            int graded = gradedByEvaluation.getOrDefault(evaluation.getId(), 0);
            item.setGradedCount(graded);
            item.setPendingCount(Math.max(0, enrollments.size() - graded));
            book.getEvaluations().add(item);
        }

        for (Matricula enrollment : enrollments) {
            Estudiante student = enrollment.getStudent();
            DtoLibroNotas.FilaLibro row = new DtoLibroNotas.FilaLibro();
            row.setStudentId(student.getId());
            row.setStudentCode(student.getCode());
            row.setStudentName(((student.getFirstName() == null ? "" : student.getFirstName()) + " "
                    + (student.getLastName() == null ? "" : student.getLastName())).trim());

            BigDecimal weighted = BigDecimal.ZERO;
            int graded = 0;
            for (Evaluacion evaluation : evaluations) {
                Calificacion grade = gradesByKey.get(gradeKey(evaluation.getId(), student.getId()));
                DtoLibroNotas.CeldaNota cell = new DtoLibroNotas.CeldaNota();
                cell.setEvaluationId(evaluation.getId());
                if (grade != null && grade.getScore() != null) {
                    cell.setScore(grade.getScore());
                    cell.setObservation(grade.getObservation());
                    cell.setGraded(true);
                    graded++;
                    if (evaluation.getMaxScore() != null
                            && evaluation.getMaxScore().compareTo(BigDecimal.ZERO) > 0
                            && evaluation.getWeight() != null
                            && evaluation.getWeight().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal normalized = grade.getScore()
                                .divide(evaluation.getMaxScore(), 4, RoundingMode.HALF_UP)
                                .multiply(TWENTY);
                        weighted = weighted.add(normalized
                                .multiply(evaluation.getWeight())
                                .divide(HUNDRED, 4, RoundingMode.HALF_UP));
                    }
                }
                row.getGrades().add(cell);
            }

            BigDecimal average;
            Boolean approved;
            ActaDetalle detail = detailsByStudent.get(student.getId());
            if (closed) {
                average = detail == null ? null : detail.getAverage();
                approved = detail == null ? null : detail.isApproved();
            } else {
                average = totalWeight.compareTo(BigDecimal.ZERO) > 0 && graded > 0
                        ? weighted.divide(totalWeight.divide(HUNDRED, 4, RoundingMode.HALF_UP),
                                2, RoundingMode.HALF_UP)
                        : null;
                approved = average == null ? null : average.compareTo(minimum) >= 0;
            }

            row.setAverage(average);
            row.setApproved(approved);
            row.setGradedCount(graded);
            row.setPendingCount(Math.max(0, evaluations.size() - graded));
            row.setComplete(graded == evaluations.size());
            row.setHasGrades(graded > 0);
            book.getStudents().add(row);
        }

        return book;
    }

    private String gradeKey(Long evaluationId, Long studentId) {
        return evaluationId + ":" + studentId;
    }

    private String normalizeObservation(String observation) {
        if (observation == null) return null;
        String trimmed = observation.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoAsistencia> getAttendance(Long sectionId, LocalDate date) {
        ensureSection(sectionId);
        LocalDate target = date == null ? LocalDate.now() : date;
        Map<Long, Asistencia> attendance = attendanceRepository
                .findBySectionIdAndDateAndActiveTrue(sectionId, target)
                .stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), a -> a));

        return enrollmentRepository.findActiveBySectionId(sectionId)
                .stream()
                .map(Matricula::getStudent)
                .map(student -> {
                    Asistencia record = attendance.get(student.getId());
                    DtoAsistencia dto = new DtoAsistencia();
                    if (record != null) {
                        dto.setId(record.getId());
                    }
                    dto.setSectionId(sectionId);
                    dto.setStudentId(student.getId());
                    dto.setStudentCode(student.getCode());
                    dto.setStudentName((student.getFirstName() + " " + student.getLastName()).trim());
                    dto.setDate(target);
                    dto.setStatus(record == null ? "PRESENTE" : record.getStatus());
                    dto.setObservation(record == null ? null : record.getObservation());
                    dto.setActive(record == null || record.isActive());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void saveAttendance(Long sectionId, LocalDate date, List<DtoAsistencia> attendance,
                               String clientIp, String userAgent) {
        Seccion section = ensureSection(sectionId);
        ensureOpen(sectionId);
        LocalDate target = date == null ? LocalDate.now() : date;
        if (target.isAfter(LocalDate.now())) {
            throw new ExcepcionApi("No se puede registrar asistencia para una fecha futura (" + target + ")");
        }
        Set<Long> enrolled = enrolledIds(sectionId);

        for (DtoAsistencia dto : attendance) {
            if (!enrolled.contains(dto.getStudentId())) {
                throw new ExcepcionApi("El estudiante " + dto.getStudentId() + " no está matriculado en la sección");
            }
            String status = dto.getStatus().toUpperCase();
            if (!ATTENDANCE_STATUS.contains(status)) {
                throw new ExcepcionApi("Estado de asistencia inválido: " + dto.getStatus());
            }
            Estudiante student = studentRepository.findById(dto.getStudentId())
                    .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Estudiante", "id", dto.getStudentId()));
            Asistencia entity = attendanceRepository
                    .findBySectionIdAndStudentIdAndDate(sectionId, student.getId(), target)
                    .orElseGet(Asistencia::new);
            entity.setSection(section);
            entity.setStudent(student);
            entity.setDate(target);
            entity.setStatus(status);
            entity.setObservation(dto.getObservation());
            entity.setActive(true);
            entity.setDeletedAt(null);
            attendanceRepository.save(entity);
        }

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Asistencia registrada para " + section.getCourse().getCode() + "-" + section.getCode() + " (" + target + ")",
                "/api/v1/sections/" + sectionId + "/attendance", "PUT", clientIp, "SUCCESS", userAgent,
                "tb_asistencias", sectionId);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoActa getActa(Long sectionId) {
        Seccion section = ensureSection(sectionId);
        Acta acta = actaRepository.findBySectionId(sectionId).orElse(null);
        return buildActa(section, acta);
    }

    @Override
    @Transactional(readOnly = true)
    public void validateActaClosure(Long sectionId) {
        prepareActaClosure(ensureSection(sectionId));
    }

    @Override
    @Transactional(readOnly = true)
    public void validateActaOpen(Long sectionId) {
        ensureOpen(sectionId);
    }

    @Override
    @Transactional
    public DtoActa closeActa(Long sectionId, String clientIp, String userAgent) {
        Seccion section = ensureSection(sectionId);
        ActaClosureContext context = prepareActaClosure(section);
        List<Evaluacion> evaluations = context.evaluations();
        List<Matricula> enrolled = context.enrolled();
        Map<String, BigDecimal> scores = context.scores();

        BigDecimal minGrade = minGrade();
        Acta target = context.acta() != null ? context.acta() : new Acta();
        target.setSection(section);
        Acta savedActa = actaRepository.save(target);

        int credits = section.getCourse().getCredits();
        for (Matricula enrollment : enrolled) {
            Estudiante student = enrollment.getStudent();
            BigDecimal weighted = BigDecimal.ZERO;
            for (Evaluacion evaluation : evaluations) {
                BigDecimal score = scores.get(student.getId() + ":" + evaluation.getId());
                BigDecimal normalized = score
                        .divide(evaluation.getMaxScore(), 4, RoundingMode.HALF_UP)
                        .multiply(TWENTY);
                weighted = weighted.add(
                        normalized.multiply(evaluation.getWeight()).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            }
            BigDecimal average = weighted.setScale(2, RoundingMode.HALF_UP);
            boolean approved = average.compareTo(minGrade) >= 0;

            ActaDetalle detail = new ActaDetalle();
            detail.setActa(savedActa);
            detail.setStudent(student);
            detail.setAverage(average);
            detail.setApproved(approved);
            detail.setCredits(credits);
            detail.setActive(true);
            actaDetailRepository.save(detail);
        }

        savedActa.setStatus("CERRADA");
        savedActa.setClosedAt(java.time.LocalDateTime.now());
        savedActa.setClosedBy(UtilidadesSeguridad.getCurrentUsername());
        actaRepository.save(savedActa);

        expedienteService.recalcularPorSeccion(sectionId);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Acta cerrada: " + section.getCourse().getCode() + "-" + section.getCode(),
                "/api/v1/sections/" + sectionId + "/act/close", "POST", clientIp, "SUCCESS", userAgent,
                "tb_actas", savedActa.getId());

        return buildActa(section, savedActa);
    }

    @Override
    @Transactional
    public DtoActa reopenActa(Long sectionId, String reason, String clientIp, String userAgent) {
        Seccion section = ensureSection(sectionId);
        Acta acta = actaRepository.findBySectionId(sectionId)
                .orElseThrow(() -> new ExcepcionApi("La sección todavía no tiene un acta registrada"));
        if (!"CERRADA".equals(acta.getStatus())) {
            throw new ExcepcionApi("El acta de esta sección no está cerrada");
        }
        if (reason == null || reason.isBlank()) {
            throw new ExcepcionApi("El motivo de la reapertura es obligatorio");
        }

        List<ActaDetalle> details = actaDetailRepository.findByActaId(acta.getId());
        List<Long> affectedStudents = details.stream()
                .map(detail -> detail.getStudent() == null ? null : detail.getStudent().getId())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        actaDetailRepository.deleteAll(details);

        acta.setStatus("ABIERTA");
        acta.setClosedAt(null);
        acta.setClosedBy(null);
        acta.setSignatureHash(null);
        acta.setSignedBy(null);
        acta.setSignedAt(null);
        actaRepository.save(acta);

        for (Long studentId : affectedStudents) {
            expedienteService.recalcularEstudiante(studentId);
        }

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Acta reabierta: " + section.getCourse().getCode() + "-" + section.getCode()
                        + ". Motivo: " + reason.trim(),
                "/api/v1/portal/teacher/sections/" + sectionId + "/act/reopen", "POST",
                clientIp, "SUCCESS", userAgent, "tb_actas", acta.getId());

        return buildActa(section, acta);
    }

    private DtoActa buildActa(Seccion section, Acta acta) {
        DtoActa dto = new DtoActa();
        dto.setSectionId(section.getId());
        dto.setSectionCode(section.getCode());
        dto.setPeriodCode(section.getPeriod() == null ? null : section.getPeriod().getCode());
        dto.setCourseCode(section.getCourse().getCode());
        dto.setCourseName(section.getCourse().getName());
        if (acta == null) {
            dto.setStatus("ABIERTA");
            return dto;
        }
        dto.setId(acta.getId());
        dto.setStatus(acta.getStatus());
        dto.setClosedAt(acta.getClosedAt());
        dto.setClosedBy(acta.getClosedBy());
        dto.setSignatureHash(acta.getSignatureHash());
        dto.setSignedBy(acta.getSignedBy());
        dto.setSignedAt(acta.getSignedAt());
        dto.setDetails(actaDetailRepository.findByActaId(acta.getId())
                .stream()
                .map(detail -> {
                    DtoActa.DtoActaDetalle item = new DtoActa.DtoActaDetalle();
                    item.setStudentId(detail.getStudent().getId());
                    item.setStudentCode(detail.getStudent().getCode());
                    item.setStudentName((detail.getStudent().getFirstName() + " "
                            + detail.getStudent().getLastName()).trim());
                    item.setAverage(detail.getAverage());
                    item.setApproved(detail.isApproved());
                    item.setCredits(detail.getCredits());
                    return item;
                })
                .collect(Collectors.toList()));
        return dto;
    }

    private ActaClosureContext prepareActaClosure(Seccion section) {
        Long sectionId = section.getId();
        Acta acta = actaRepository.findBySectionId(sectionId).orElse(null);
        if (acta != null && "CERRADA".equals(acta.getStatus())) {
            throw new ExcepcionApi("El acta de esta sección ya está cerrada y no puede modificarse");
        }
        List<Evaluacion> evaluations = evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(sectionId);
        if (evaluations.isEmpty()) {
            throw new ExcepcionApi("No se puede cerrar el acta sin evaluaciones registradas");
        }
        BigDecimal weight = evaluationRepository.sumWeightBySectionId(sectionId);
        if (weight.compareTo(HUNDRED) != 0) {
            throw new ExcepcionApi("La suma de pesos debe ser exactamente 100 para cerrar el acta (actual: " + weight + ")");
        }
        List<Matricula> enrolled = enrollmentRepository.findActiveBySectionId(sectionId);
        if (enrolled.isEmpty()) {
            throw new ExcepcionApi("No hay estudiantes matriculados en la sección");
        }

        Map<String, BigDecimal> scores = new HashMap<>();
        gradeRepository.findActiveBySectionId(sectionId).forEach(grade ->
                scores.put(grade.getStudent().getId() + ":" + grade.getEvaluation().getId(), grade.getScore()));

        List<String> missing = new ArrayList<>();
        int missingCount = 0;
        for (Matricula enrollment : enrolled) {
            Estudiante student = enrollment.getStudent();
            for (Evaluacion evaluation : evaluations) {
                if (scores.get(student.getId() + ":" + evaluation.getId()) == null) {
                    missingCount++;
                    if (missing.size() < 10) {
                        missing.add(((student.getFirstName() == null ? "" : student.getFirstName()) + " "
                                + (student.getLastName() == null ? "" : student.getLastName())).trim()
                                + " · " + evaluation.getName());
                    }
                }
            }
        }
        if (missingCount > 0) {
            StringBuilder message = new StringBuilder("No se puede cerrar el acta: faltan ")
                    .append(missingCount)
                    .append(missingCount == 1 ? " calificación por registrar" : " calificaciones por registrar");
            message.append(" (").append(String.join(", ", missing));
            if (missingCount > missing.size()) {
                message.append(" y ").append(missingCount - missing.size()).append(" más");
            }
            message.append(")");
            throw new ExcepcionApi(message.toString());
        }

        return new ActaClosureContext(acta, evaluations, enrolled, scores);
    }

    private record ActaClosureContext(Acta acta,
                                      List<Evaluacion> evaluations,
                                      List<Matricula> enrolled,
                                      Map<String, BigDecimal> scores) {
    }

    private Seccion ensureSection(Long sectionId) {
        return sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
    }

    /**
     * Recupera una evaluación existente y rechaza las que fueron desactivadas.
     * Evita que un recurso eliminado siga exponiendo o admitiendo notas.
     */
    private Evaluacion requireActiveEvaluation(Long evaluationId) {
        Evaluacion evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        if (!evaluation.isActive()) {
            throw new ExcepcionApi("La evaluación con id " + evaluationId + " está desactivada",
                    HttpStatus.NOT_FOUND);
        }
        return evaluation;
    }

    private void ensureOpen(Long sectionId) {
        actaRepository.findBySectionId(sectionId)
                .filter(acta -> "CERRADA".equals(acta.getStatus()))
                .ifPresent(acta -> {
                    throw new ExcepcionApi("El acta está cerrada: no se pueden modificar notas, asistencia ni evaluaciones");
                });
    }

    private Set<Long> enrolledIds(Long sectionId) {
        return enrollmentRepository.findActiveBySectionId(sectionId)
                .stream()
                .map(Matricula::getStudent)
                .map(Estudiante::getId)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private BigDecimal minGrade() {
        return parameterRepository.findByKey(PARAM_MIN_GRADE)
                .map(ParametroSistema::getValue)
                .map(String::trim)
                .map(value -> {
                    try {
                        return new BigDecimal(value);
                    } catch (NumberFormatException ex) {
                        return new BigDecimal("11");
                    }
                })
                .orElse(new BigDecimal("11"));
    }
}
