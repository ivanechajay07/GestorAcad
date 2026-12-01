package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoAsignacionDocente;
import com.gestoracad.entity.AsignacionDocente;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Seccion;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorAsignacionDocente;
import com.gestoracad.repository.RepositorioAsignacionDocente;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioAsignacionDocente;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Implementación del servicio de gestión de asignaciones docentes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioAsignacionDocenteImpl implements ServicioAsignacionDocente {

    private static final String MODULE = "ASIGNACION";
    private static final String BASE_ENDPOINT = "/api/v1/teacher-assignments";
    private static final String DEFAULT_STATUS = "ASIGNADA";

    private final RepositorioAsignacionDocente assignmentRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioSeccion sectionRepository;
    private final MapeadorAsignacionDocente assignmentMapper;
    private final ServicioAuditoria auditService;

    public ServicioAsignacionDocenteImpl(RepositorioAsignacionDocente assignmentRepository,
                                        RepositorioDocente teacherRepository,
                                        RepositorioSeccion sectionRepository,
                                        MapeadorAsignacionDocente assignmentMapper,
                                        ServicioAuditoria auditService) {
        this.assignmentRepository = assignmentRepository;
        this.teacherRepository = teacherRepository;
        this.sectionRepository = sectionRepository;
        this.assignmentMapper = assignmentMapper;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoAsignacionDocente> getAssignmentsByTeacher(Long teacherId) {
        return assignmentRepository.findByTeacherIdOrderByPeriodDescCourseAsc(teacherId)
                .stream()
                .filter(AsignacionDocente::isActive)
                .map(assignmentMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public DtoAsignacionDocente getAssignmentById(Long id) {
        return assignmentRepository.findById(id)
                .map(assignmentMapper::toDto)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Asignación lectiva", "id", id));
    }

    @Override
    @Transactional
    public DtoAsignacionDocente createAssignment(Long teacherId, DtoAsignacionDocente dto, String clientIp, String userAgent) {
        Docente teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Docente", "id", teacherId));

        Seccion section = dto.getSectionId() == null ? null : resolveSection(dto.getSectionId());
        String period = section != null ? section.getPeriod().getCode() : normalize(dto.getPeriod());
        String courseCode = section != null
                ? normalize(section.getCourse().getCode())
                : normalize(dto.getCourseCode());

        if (section != null) {
            validateSectionAvailable(section, teacher);
            if (assignmentRepository.existsByTeacherIdAndSectionRefIdAndActiveTrue(teacherId, section.getId())) {
                registerFailure("Intento fallido de duplicar la asignación del docente en la sección "
                                + sectionLabel(section), BASE_ENDPOINT, "POST", clientIp, userAgent, null);
                throw new ExcepcionApi("El docente ya tiene asignada la sección '"
                        + sectionLabel(section) + "'");
            }
        }

        ensureNoCourseDuplicate(teacherId, period, courseCode, null, dto, clientIp, userAgent);

        AsignacionDocente entity = new AsignacionDocente();
        assignmentMapper.updateEntity(entity, dto);
        entity.setPeriod(period);
        entity.setCourseCode(courseCode);
        entity.setTeacher(teacher);
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
        entity.setActive(true);

        if (section != null) {
            applySectionData(entity, section, dto);
            entity.setSectionRef(section);
            synchronizeSectionTeacher(section, teacher);
        }

        AsignacionDocente saved = assignmentRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, MODULE,
                "Asignación lectiva registrada: " + saved.getCourse() + " (" + saved.getPeriod() + ") para "
                        + teacher.getFirstName() + " " + teacher.getLastName()
                        + (section == null ? " (sin sección vinculada)" : " [sección " + sectionLabel(section) + "]"),
                BASE_ENDPOINT, "POST", clientIp, "SUCCESS", userAgent, "tb_docente_asignaciones", saved.getId());

        return assignmentMapper.toDto(saved);
    }

    @Override
    @Transactional
    public DtoAsignacionDocente updateAssignment(Long id, DtoAsignacionDocente dto, String clientIp, String userAgent) {
        AsignacionDocente entity = assignmentRepository.findById(id)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Asignación lectiva", "id", id));

        Seccion section = dto.getSectionId() == null ? null : resolveSection(dto.getSectionId());
        if (section != null) {
            validateSectionAvailable(section, entity.getTeacher());
            boolean duplicated = assignmentRepository.findBySectionIdAndActiveTrue(section.getId()).stream()
                    .anyMatch(item -> !item.getId().equals(id)
                            && item.getTeacher() != null
                            && item.getTeacher().getId().equals(entity.getTeacher().getId()));
            if (duplicated) {
                registerFailure("Intento fallido de duplicar la asignación del docente en la sección "
                                + sectionLabel(section), BASE_ENDPOINT + "/" + id, "PUT", clientIp, userAgent, id);
                throw new ExcepcionApi("El docente ya tiene asignada la sección '"
                        + sectionLabel(section) + "'");
            }

            assignmentMapper.updateEntity(entity, dto);
            applySectionData(entity, section, dto);
            ensureNoCourseDuplicate(entity.getTeacher().getId(), entity.getPeriod(),
                    entity.getCourseCode(), id, dto, clientIp, userAgent);

            Seccion previous = entity.getSectionRef();
            entity.setSectionRef(section);
            synchronizeSectionTeacher(section, entity.getTeacher());
            if (previous != null && !previous.getId().equals(section.getId())) {
                revokeSectionTeacher(previous, entity.getTeacher(), id, clientIp, userAgent);
            }
        } else {
            revokeSectionTeacher(entity.getSectionRef(), entity.getTeacher(), id, clientIp, userAgent);
            entity.setSectionRef(null);
            assignmentMapper.updateEntity(entity, dto);
            entity.setPeriod(normalize(dto.getPeriod()));
            entity.setCourseCode(normalize(dto.getCourseCode()));
            ensureNoCourseDuplicate(entity.getTeacher().getId(), entity.getPeriod(),
                    entity.getCourseCode(), id, dto, clientIp, userAgent);
        }

        AsignacionDocente saved = assignmentRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Asignación lectiva actualizada: " + saved.getCourse() + " (" + saved.getPeriod() + ")"
                        + (saved.getSectionRef() == null ? " (sin sección vinculada)"
                        : " [sección " + sectionLabel(saved.getSectionRef()) + "]"),
                BASE_ENDPOINT + "/" + id, "PUT", clientIp, "SUCCESS", userAgent, "tb_docente_asignaciones", saved.getId());

        return assignmentMapper.toDto(saved);
    }

    @Override
    @Transactional
    public void deleteAssignment(Long id, String clientIp, String userAgent) {
        AsignacionDocente entity = assignmentRepository.findById(id)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Asignación lectiva", "id", id));

        entity.setActive(false);
        entity.setDeletedAt(LocalDateTime.now());
        assignmentRepository.save(entity);

        boolean accessRevoked = revokeSectionTeacher(entity.getSectionRef(), entity.getTeacher(),
                id, clientIp, userAgent);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.DELETE, MODULE,
                "Asignación lectiva eliminada: " + entity.getCourse() + " (" + entity.getPeriod() + ")"
                        + (accessRevoked ? "; acceso del docente a la sección revocado" : ""),
                BASE_ENDPOINT + "/" + id, "DELETE", clientIp, "SUCCESS", userAgent, "tb_docente_asignaciones", id);
    }

    private Seccion resolveSection(Long sectionId) {
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        if (!section.isActive()) {
            throw new ExcepcionApi("La sección seleccionada está desactivada");
        }
        if (section.getPeriod() == null || section.getCourse() == null) {
            throw new ExcepcionApi("La sección seleccionada no tiene periodo o curso configurado");
        }
        return section;
    }

    private void validateSectionAvailable(Seccion section, Docente teacher) {
        if (teacher == null) {
            throw new ExcepcionApi("La asignación no tiene un docente válido");
        }
        if (section.getTeacher() != null && !section.getTeacher().getId().equals(teacher.getId())) {
            throw new ExcepcionApi("La sección '" + sectionLabel(section)
                    + "' ya está asignada al docente "
                    + section.getTeacher().getFirstName() + " " + section.getTeacher().getLastName());
        }
    }

    private void ensureNoCourseDuplicate(Long teacherId, String period, String courseCode, Long currentId,
                                         DtoAsignacionDocente dto, String clientIp, String userAgent) {
        if (!StringUtils.hasText(period) || courseCode == null) {
            return;
        }
        boolean duplicated = assignmentRepository.findByTeacherIdOrderByPeriodDescCourseAsc(teacherId)
                .stream()
                .anyMatch(item -> (currentId == null || !item.getId().equals(currentId))
                        && period.equals(item.getPeriod())
                        && courseCode.equalsIgnoreCase(item.getCourseCode()));
        if (duplicated) {
            registerFailure("Intento fallido de registrar asignación duplicada: "
                            + courseCode + " (" + period + ")",
                    BASE_ENDPOINT, currentId == null ? "POST" : "PUT", clientIp, userAgent, currentId);
            throw new ExcepcionApi("El docente ya tiene asignado el curso '" + courseCode
                    + "' en el periodo '" + period + "'");
        }
    }

    private void applySectionData(AsignacionDocente entity, Seccion section, DtoAsignacionDocente dto) {
        entity.setPeriod(section.getPeriod().getCode());
        entity.setCourse(section.getCourse().getName());
        entity.setCourseCode(section.getCourse().getCode());
        entity.setSection(section.getCode());
        entity.setCredits(section.getCourse().getCredits());
        entity.setTheoryHours(dto.getTheoryHours() == null
                ? section.getCourse().getTheoryHours() : dto.getTheoryHours());
        entity.setPracticeHours(dto.getPracticeHours() == null
                ? section.getCourse().getPracticeHours() : dto.getPracticeHours());
    }

    /**
     * Sincroniza el docente de la sección: es lo que habilita el acceso al portal docente.
     */
    private void synchronizeSectionTeacher(Seccion section, Docente teacher) {
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
            section.setTeacher(teacher);
            sectionRepository.save(section);
        }
    }

    /**
     * Revoca el acceso del docente a la sección cuando la asignación deja de existir.
     * No elimina la sección; solo deja de tener docente titular.
     */
    private boolean revokeSectionTeacher(Seccion section, Docente teacher, Long assignmentId,
                                         String clientIp, String userAgent) {
        if (section == null || teacher == null || section.getTeacher() == null
                || !section.getTeacher().getId().equals(teacher.getId())) {
            return false;
        }
        section.setTeacher(null);
        sectionRepository.save(section);
        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Acceso del docente revocado en la sección: " + sectionLabel(section),
                BASE_ENDPOINT + "/" + assignmentId, "DELETE", clientIp, "SUCCESS", userAgent,
                "tb_secciones", section.getId());
        return true;
    }

    private String sectionLabel(Seccion section) {
        if (section == null) {
            return "";
        }
        if (section.getCourse() == null) {
            return section.getCode();
        }
        return section.getCourse().getCode() + "-" + section.getCode();
    }

    private void registerFailure(String description, String endpoint, String method,
                                 String clientIp, String userAgent, Long entityId) {
        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, MODULE,
                description, endpoint, method, clientIp, "FAILURE", userAgent,
                "tb_docente_asignaciones", entityId);
    }

    private String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
