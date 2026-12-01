package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoEvaluacionDocente;
import com.gestoracad.dto.DtoEvaluacionDocenteRequest;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.EvaluacionDocente;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorEvaluacionDocente;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacionDocente;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioEvaluacionDocente;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Evaluación docente con validación de matrícula y propiedad de la sección.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioEvaluacionDocenteImpl implements ServicioEvaluacionDocente {

    private final RepositorioUsuario userRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioSeccion sectionRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioEvaluacionDocente evaluationRepository;
    private final MapeadorEvaluacionDocente evaluationMapper;
    private final ServicioAuditoria auditService;

    public ServicioEvaluacionDocenteImpl(RepositorioUsuario userRepository,
                                         RepositorioEstudiante studentRepository,
                                         RepositorioDocente teacherRepository,
                                         RepositorioSeccion sectionRepository,
                                         RepositorioMatricula enrollmentRepository,
                                         RepositorioEvaluacionDocente evaluationRepository,
                                         MapeadorEvaluacionDocente evaluationMapper,
                                         ServicioAuditoria auditService) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.sectionRepository = sectionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.evaluationRepository = evaluationRepository;
        this.evaluationMapper = evaluationMapper;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoEvaluacionDocente> getMyEvaluations() {
        Estudiante student = currentStudent();
        return evaluationRepository.findByStudentIdAndActiveTrueOrderByEvaluatedAtDesc(student.getId())
                .stream()
                .map(evaluationMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DtoEvaluacionDocente saveEvaluation(Long sectionId, DtoEvaluacionDocenteRequest dto,
                                               String clientIp, String userAgent) {
        Estudiante student = currentStudent();
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        Docente teacher = section.getTeacher();
        if (teacher == null) {
            throw new ExcepcionApi("La sección no tiene un docente asignado");
        }
        boolean enrolled = enrollmentRepository.findActiveBySectionId(sectionId)
                .stream()
                .map(Matricula::getStudent)
                .anyMatch(item -> item.getId().equals(student.getId()));
        if (!enrolled) {
            throw new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId);
        }

        EvaluacionDocente evaluation = evaluationRepository
                .findByStudentIdAndSectionIdAndActiveTrue(student.getId(), sectionId)
                .orElseGet(() -> {
                    EvaluacionDocente created = new EvaluacionDocente();
                    created.setStudent(student);
                    created.setSection(section);
                    created.setTeacher(teacher);
                    created.setActive(true);
                    return created;
                });
        boolean isNew = evaluation.getId() == null;

        evaluation.setClarity(dto.getClarity());
        evaluation.setMastery(dto.getMastery());
        evaluation.setMethodology(dto.getMethodology());
        evaluation.setTreatment(dto.getTreatment());
        evaluation.setPunctuality(dto.getPunctuality());
        evaluation.setComment(trimToNull(dto.getComment()));
        evaluation.setEvaluatedAt(LocalDateTime.now());
        BigDecimal sum = BigDecimal.valueOf(
                dto.getClarity() + dto.getMastery() + dto.getMethodology()
                        + dto.getTreatment() + dto.getPunctuality());
        evaluation.setAverage(sum.divide(BigDecimal.valueOf(5), 2, RoundingMode.HALF_UP));

        EvaluacionDocente saved = evaluationRepository.save(evaluation);
        auditService.log(UtilidadesSeguridad.getCurrentUsername(),
                isNew ? AccionAuditoria.CREATE : AccionAuditoria.UPDATE,
                "EVALUACION_DOCENTE",
                "Evaluación docente de " + section.getCourse().getCode() + "-" + section.getCode(),
                "/api/v1/portal/student/sections/" + sectionId + "/teacher-evaluation",
                "POST", clientIp, "SUCCESS", userAgent,
                "tb_evaluaciones_docentes", saved.getId());
        return evaluationMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoEvaluacionDocente> getSectionEvaluations(Long sectionId) {
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        Long teacherId = currentTeacher().getId();
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacherId)) {
            throw new ExcepcionApi("No tienes acceso a esta sección", HttpStatus.FORBIDDEN);
        }
        return evaluationRepository.findBySectionIdAndActiveTrueOrderByEvaluatedAtDesc(sectionId)
                .stream()
                .map(evaluationMapper::toDto)
                .toList();
    }

    private Estudiante currentStudent() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        Usuario user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
        return studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Ficha de estudiante", "usuario", username));
    }

    private Docente currentTeacher() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        Usuario user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
        return teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionApi(
                        "La cuenta no tiene una ficha de docente vinculada", HttpStatus.FORBIDDEN));
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
