package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoArchivoDescarga;
import com.gestoracad.dto.DtoAsistencia;
import com.gestoracad.dto.DtoCalificacion;
import com.gestoracad.dto.DtoCalificacionEntrega;
import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.dto.DtoComunicadoRequest;
import com.gestoracad.dto.DtoEntregaTarea;
import com.gestoracad.dto.DtoEvaluacion;
import com.gestoracad.dto.DtoGuardarLibroNotas;
import com.gestoracad.dto.DtoJustificacionAsistencia;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoLibroNotasActualizado;
import com.gestoracad.dto.DtoMaterial;
import com.gestoracad.dto.DtoMaterialRequest;
import com.gestoracad.dto.DtoRegistroAuditoria;
import com.gestoracad.dto.DtoResolucionJustificacion;
import com.gestoracad.dto.DtoSeccionDocente;
import com.gestoracad.dto.DtoTarea;
import com.gestoracad.dto.DtoTareaRequest;
import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.entity.Asistencia;
import com.gestoracad.entity.Comunicado;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.EntregaTarea;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.JustificacionAsistencia;
import com.gestoracad.entity.MaterialCurso;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.RegistroAuditoria;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.TareaCurso;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorAsistencia;
import com.gestoracad.mapper.MapeadorComunicado;
import com.gestoracad.mapper.MapeadorEntregaTarea;
import com.gestoracad.mapper.MapeadorJustificacionAsistencia;
import com.gestoracad.mapper.MapeadorMaterialCurso;
import com.gestoracad.mapper.MapeadorTareaCurso;
import com.gestoracad.repository.RepositorioAsistencia;
import com.gestoracad.repository.RepositorioComunicado;
import com.gestoracad.repository.RepositorioComunicadoLectura;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEntregaTarea;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioJustificacionAsistencia;
import com.gestoracad.repository.RepositorioMaterialCurso;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioRegistroAuditoria;
import com.gestoracad.repository.RepositorioTareaCurso;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioArchivos;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioEvaluacionAcademica;
import com.gestoracad.service.ServicioNotificacion;
import com.gestoracad.service.ServicioPortalDocente;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Portal operativo del docente con validación de propiedad por sección.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioPortalDocenteImpl implements ServicioPortalDocente {

    private final RepositorioUsuario userRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioSeccion sectionRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioEvaluacion evaluationRepository;
    private final RepositorioAsistencia attendanceRepository;
    private final RepositorioJustificacionAsistencia justificationRepository;
    private final RepositorioComunicado announcementRepository;
    private final RepositorioComunicadoLectura announcementReadRepository;
    private final RepositorioMaterialCurso materialRepository;
    private final RepositorioTareaCurso taskRepository;
    private final RepositorioEntregaTarea submissionRepository;
    private final MapeadorAsistencia attendanceMapper;
    private final MapeadorJustificacionAsistencia justificationMapper;
    private final MapeadorComunicado announcementMapper;
    private final MapeadorMaterialCurso materialMapper;
    private final MapeadorTareaCurso taskMapper;
    private final MapeadorEntregaTarea submissionMapper;
    private final ServicioEvaluacionAcademica evaluationService;
    private final ServicioAuditoria auditService;
    private final ServicioNotificacion notificationService;
    private final ServicioArchivos fileService;
    private final RepositorioRegistroAuditoria historyRepository;
    private final GeneradorLibroNotasExcel gradebookExcel;

    public ServicioPortalDocenteImpl(RepositorioUsuario userRepository,
                                     RepositorioDocente teacherRepository,
                                     RepositorioSeccion sectionRepository,
                                     RepositorioMatricula enrollmentRepository,
                                     RepositorioEvaluacion evaluationRepository,
                                     RepositorioAsistencia attendanceRepository,
                                     RepositorioJustificacionAsistencia justificationRepository,
                                     RepositorioComunicado announcementRepository,
                                     RepositorioComunicadoLectura announcementReadRepository,
                                     RepositorioMaterialCurso materialRepository,
                                     RepositorioTareaCurso taskRepository,
                                     RepositorioEntregaTarea submissionRepository,
                                     MapeadorAsistencia attendanceMapper,
                                     MapeadorJustificacionAsistencia justificationMapper,
                                     MapeadorComunicado announcementMapper,
                                     MapeadorMaterialCurso materialMapper,
                                     MapeadorTareaCurso taskMapper,
                                     MapeadorEntregaTarea submissionMapper,
                                     ServicioEvaluacionAcademica evaluationService,
                                     ServicioAuditoria auditService,
                                     ServicioNotificacion notificationService,
                                     ServicioArchivos fileService,
                                     RepositorioRegistroAuditoria historyRepository,
                                     GeneradorLibroNotasExcel gradebookExcel) {
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.sectionRepository = sectionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.evaluationRepository = evaluationRepository;
        this.attendanceRepository = attendanceRepository;
        this.justificationRepository = justificationRepository;
        this.announcementRepository = announcementRepository;
        this.announcementReadRepository = announcementReadRepository;
        this.materialRepository = materialRepository;
        this.taskRepository = taskRepository;
        this.submissionRepository = submissionRepository;
        this.attendanceMapper = attendanceMapper;
        this.justificationMapper = justificationMapper;
        this.announcementMapper = announcementMapper;
        this.materialMapper = materialMapper;
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.evaluationService = evaluationService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.fileService = fileService;
        this.historyRepository = historyRepository;
        this.gradebookExcel = gradebookExcel;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoSeccionDocente getSection(Long sectionId) {
        Seccion section = ownedSection(sectionId);
        DtoSeccionDocente dto = new DtoSeccionDocente();
        dto.setId(section.getId());
        dto.setPeriodCode(section.getPeriod().getCode());
        dto.setCourseCode(section.getCourse().getCode());
        dto.setCourseName(section.getCourse().getName());
        dto.setSectionCode(section.getCode());
        dto.setSchedule(section.getSchedule());
        for (Matricula enrollment : enrollmentRepository.findActiveBySectionId(sectionId)) {
            Estudiante student = enrollment.getStudent();
            DtoSeccionDocente.Alumno item = new DtoSeccionDocente.Alumno();
            item.setId(student.getId());
            item.setCode(student.getCode());
            item.setName((student.getFirstName() + " " + student.getLastName()).trim());
            item.setEmail(student.getEmail());
            item.setPhone(student.getPhone());
            dto.getStudents().add(item);
        }
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoEvaluacion> getEvaluations(Long sectionId) {
        ownedSection(sectionId);
        return evaluationService.getEvaluations(sectionId);
    }

    @Override
    @Transactional
    public DtoEvaluacion createEvaluation(Long sectionId, DtoEvaluacion dto,
                                          String clientIp, String userAgent) {
        ownedSection(sectionId);
        dto.setSectionId(sectionId);
        dto.setActive(true);
        return evaluationService.createEvaluation(sectionId, dto, clientIp, userAgent);
    }

    @Override
    @Transactional
    public DtoEvaluacion updateEvaluation(Long evaluationId, DtoEvaluacion dto,
                                          String clientIp, String userAgent) {
        Evaluacion evaluation = ownedEvaluation(evaluationId);
        dto.setSectionId(evaluation.getSection().getId());
        dto.setActive(true);
        return evaluationService.updateEvaluation(evaluationId, dto, clientIp, userAgent);
    }

    @Override
    @Transactional
    public void publishEvaluation(Long evaluationId, boolean published,
                                  String clientIp, String userAgent) {
        Evaluacion evaluation = ownedEvaluation(evaluationId);
        if (!evaluation.isActive()) {
            throw new ExcepcionApi("La evaluación con id " + evaluationId + " está desactivada",
                    HttpStatus.NOT_FOUND);
        }
        evaluationService.validateActaOpen(evaluation.getSection().getId());
        evaluation.setPublished(published);
        evaluationRepository.save(evaluation);
        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "EVALUACION",
                (published ? "Notas publicadas: " : "Notas ocultas: ") + evaluation.getName(),
                "/api/v1/portal/teacher/evaluations/" + evaluationId + "/publish",
                "PUT", clientIp, "SUCCESS", userAgent, "tb_evaluaciones", evaluationId);
        if (published) {
            notificationService.notificarEstudiantesDeSeccion(
                    evaluation.getSection().getId(),
                    "NOTA",
                    "Notas publicadas: " + evaluation.getName(),
                    "Ya puedes revisar tus calificaciones en el portal.",
                    "/my-progress?view=cursos");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoCalificacion> getGrades(Long evaluationId) {
        ownedEvaluation(evaluationId);
        return evaluationService.getGrades(evaluationId);
    }

    @Override
    @Transactional
    public void saveGrades(Long evaluationId, List<DtoCalificacion> grades, String clientIp, String userAgent) {
        ownedEvaluation(evaluationId);
        evaluationService.saveGrades(evaluationId, grades, clientIp, userAgent);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoLibroNotas getGradebook(Long sectionId) {
        ownedSection(sectionId);
        return evaluationService.getGradebook(sectionId);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoArchivoDescarga exportGradebookXlsx(Long sectionId, String clientIp, String userAgent) {
        ownedSection(sectionId);
        DtoLibroNotas book = evaluationService.getGradebook(sectionId);
        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.EXPORT, "EVALUACION",
                "Libro de notas exportado en Excel: " + book.getCourseCode() + "-" + book.getSectionCode(),
                "/api/v1/portal/teacher/sections/" + sectionId + "/gradebook.xlsx", "GET",
                clientIp, "SUCCESS", userAgent, "tb_calificaciones", sectionId);
        return new DtoArchivoDescarga(gradebookExcel.generate(book), gradebookExcel.filename(book),
                gradebookExcel.contentType());
    }

    @Override
    @Transactional
    public DtoLibroNotasActualizado saveGradebook(Long sectionId, DtoGuardarLibroNotas dto,
                                                  String clientIp, String userAgent) {
        ownedSection(sectionId);
        return evaluationService.saveGradebook(sectionId, dto, clientIp, userAgent);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoAsistencia> getAttendance(Long sectionId, LocalDate date) {
        ownedSection(sectionId);
        return evaluationService.getAttendance(sectionId, date);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoAsistencia> getAttendanceHistory(Long sectionId) {
        ownedSection(sectionId);
        return attendanceRepository.findBySectionIdAndActiveTrueOrderByDateDesc(sectionId)
                .stream()
                .map(attendanceMapper::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoJustificacionAsistencia> getJustifications(Long sectionId) {
        ownedSection(sectionId);
        return justificationRepository.findBySectionIdAndActiveTrueOrderByCreatedAtDesc(sectionId)
                .stream()
                .map(justificationMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DtoJustificacionAsistencia resolveJustification(Long justificationId,
                                                           DtoResolucionJustificacion dto,
                                                           String clientIp, String userAgent) {
        JustificacionAsistencia justification = justificationRepository.findById(justificationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Justificación", "id", justificationId));
        ownedSection(justification.getSection().getId());
        if (!"PENDIENTE".equals(justification.getStatus())) {
            throw new ExcepcionApi("La justificación ya fue resuelta");
        }
        evaluationService.validateActaOpen(justification.getSection().getId());

        String status = dto.getStatus().toUpperCase();
        justification.setStatus(status);
        justification.setResponse(dto.getResponse() == null ? null : dto.getResponse().trim());
        justification.setResolvedBy(UtilidadesSeguridad.getCurrentUsername());
        justification.setResolvedAt(LocalDateTime.now());

        if ("APROBADA".equals(status)) {
            Asistencia attendance = justification.getAttendance();
            attendance.setStatus("JUSTIFICADO");
            attendanceRepository.save(attendance);
        }

        JustificacionAsistencia saved = justificationRepository.save(justification);
        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "ASISTENCIA",
                "Justificación " + status.toLowerCase() + ": " + justification.getStudent().getCode(),
                "/api/v1/portal/teacher/justifications/" + justificationId,
                "PUT", clientIp, "SUCCESS", userAgent,
                "tb_justificaciones_asistencia", saved.getId());

        notificationService.notificarEstudiante(justification.getStudent(), "JUSTIFICACION",
                "Justificación " + ("APROBADA".equals(status) ? "aprobada" : "rechazada"),
                saved.getResponse() == null
                        ? "Revisa el estado de tu justificación en el portal."
                        : saved.getResponse(),
                "/my-progress?view=cursos");

        return justificationMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoComunicado> getAnnouncements(Long sectionId) {
        ownedSection(sectionId);
        long recipients = enrollmentRepository.findActiveBySectionId(sectionId).size();
        return announcementRepository.findBySectionIdAndActiveTrueOrderByPublishedAtDesc(sectionId)
                .stream()
                .map(announcement -> {
                    DtoComunicado dto = announcementMapper.toDto(announcement);
                    dto.setRecipients(recipients);
                    dto.setReadCount(announcementReadRepository
                            .countByAnnouncementIdAndActiveTrue(announcement.getId()));
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional
    public DtoComunicado createAnnouncement(Long sectionId, DtoComunicadoRequest dto,
                                            String clientIp, String userAgent) {
        Seccion section = ownedSection(sectionId);
        Comunicado announcement = new Comunicado();
        announcement.setSection(section);
        announcement.setTitle(dto.getTitle().trim());
        announcement.setMessage(dto.getMessage().trim());
        announcement.setType(dto.getType().toUpperCase());
        announcement.setPublishedBy(UtilidadesSeguridad.getCurrentUsername());
        announcement.setPublishedAt(LocalDateTime.now());
        announcement.setActive(true);
        Comunicado saved = announcementRepository.save(announcement);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "COMUNICADOS",
                "Comunicado publicado: " + saved.getTitle() + " (" + section.getCourse().getCode()
                        + "-" + section.getCode() + ")",
                "/api/v1/portal/teacher/sections/" + sectionId + "/announcements",
                "POST", clientIp, "SUCCESS", userAgent, "tb_comunicados", saved.getId());

        notificationService.notificarEstudiantesDeSeccion(sectionId, "COMUNICADO",
                "Nuevo comunicado: " + saved.getTitle(), saved.getMessage(),
                "/my-progress?view=bandeja");

        DtoComunicado result = announcementMapper.toDto(saved);
        result.setRecipients(enrollmentRepository.findActiveBySectionId(sectionId).size());
        result.setReadCount(0);
        return result;
    }

    @Override
    @Transactional
    public DtoComunicado updateAnnouncement(Long announcementId, DtoComunicadoRequest dto,
                                            String clientIp, String userAgent) {
        Comunicado announcement = announcementRepository.findById(announcementId)
                .filter(Comunicado::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Comunicado", "id", announcementId));
        ownedSection(announcement.getSection().getId());

        announcement.setTitle(dto.getTitle().trim());
        announcement.setMessage(dto.getMessage().trim());
        announcement.setType(dto.getType().toUpperCase());
        Comunicado saved = announcementRepository.save(announcement);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "COMUNICADOS",
                "Comunicado actualizado: " + saved.getTitle(),
                "/api/v1/portal/teacher/announcements/" + announcementId,
                "PUT", clientIp, "SUCCESS", userAgent, "tb_comunicados", announcementId);

        DtoComunicado result = announcementMapper.toDto(saved);
        result.setRecipients(enrollmentRepository.findActiveBySectionId(saved.getSection().getId()).size());
        result.setReadCount(announcementReadRepository.countByAnnouncementIdAndActiveTrue(announcementId));
        return result;
    }

    @Override
    @Transactional
    public void deleteAnnouncement(Long announcementId, String clientIp, String userAgent) {
        Comunicado announcement = announcementRepository.findById(announcementId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Comunicado", "id", announcementId));
        ownedSection(announcement.getSection().getId());
        announcement.setActive(false);
        announcementRepository.save(announcement);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.DELETE, "COMUNICADOS",
                "Comunicado retirado: " + announcement.getTitle(),
                "/api/v1/portal/teacher/announcements/" + announcementId,
                "DELETE", clientIp, "SUCCESS", userAgent, "tb_comunicados", announcementId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoMaterial> getMaterials(Long sectionId) {
        ownedSection(sectionId);
        return materialRepository.findBySectionIdAndActiveTrueOrderByPublishedAtDesc(sectionId)
                .stream()
                .map(materialMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DtoMaterial createMaterial(Long sectionId, DtoMaterialRequest dto, MultipartFile file,
                                      String clientIp, String userAgent) {
        Seccion section = ownedSection(sectionId);
        String link = trimToNull(dto.getLink());
        validateLink(link);

        MaterialCurso material = new MaterialCurso();
        material.setSection(section);
        material.setTitle(dto.getTitle().trim());
        material.setDescription(trimToNull(dto.getDescription()));
        material.setLink(link);
        material.setPublishedBy(UtilidadesSeguridad.getCurrentUsername());
        material.setPublishedAt(LocalDateTime.now());
        material.setActive(true);

        ServicioArchivos.ArchivoGuardado attachment = fileService.guardar(file, "materiales");
        if (attachment != null) {
            material.setAttachmentName(attachment.originalName());
            material.setAttachmentPath(attachment.storedPath());
            material.setAttachmentType(attachment.contentType());
            material.setAttachmentSize(attachment.size());
        }
        MaterialCurso saved = materialRepository.save(material);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "MATERIALES",
                "Material publicado: " + saved.getTitle(),
                "/api/v1/portal/teacher/sections/" + sectionId + "/materials",
                "POST", clientIp, "SUCCESS", userAgent, "tb_materiales", saved.getId());
        notificationService.notificarEstudiantesDeSeccion(sectionId, "MATERIAL",
                "Nuevo material: " + saved.getTitle(),
                saved.getDescription() == null ? "Revisa el material publicado en el curso." : saved.getDescription(),
                "/my-progress?view=trabajo");
        return materialMapper.toDto(saved);
    }

    @Override
    @Transactional
    public DtoMaterial updateMaterial(Long materialId, DtoMaterialRequest dto,
                                      String clientIp, String userAgent) {
        MaterialCurso material = materialRepository.findById(materialId)
                .filter(MaterialCurso::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Material", "id", materialId));
        ownedSection(material.getSection().getId());

        String link = trimToNull(dto.getLink());
        validateLink(link);
        material.setTitle(dto.getTitle().trim());
        material.setDescription(trimToNull(dto.getDescription()));
        material.setLink(link);
        MaterialCurso saved = materialRepository.save(material);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "MATERIALES",
                "Material actualizado: " + saved.getTitle(),
                "/api/v1/portal/teacher/materials/" + materialId,
                "PUT", clientIp, "SUCCESS", userAgent, "tb_materiales", materialId);

        return materialMapper.toDto(saved);
    }

    @Override
    @Transactional
    public void deleteMaterial(Long materialId, String clientIp, String userAgent) {
        MaterialCurso material = materialRepository.findById(materialId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Material", "id", materialId));
        ownedSection(material.getSection().getId());
        material.setActive(false);
        materialRepository.save(material);
        fileService.eliminar(material.getAttachmentPath());

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.DELETE, "MATERIALES",
                "Material retirado: " + material.getTitle(),
                "/api/v1/portal/teacher/materials/" + materialId,
                "DELETE", clientIp, "SUCCESS", userAgent, "tb_materiales", materialId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoTarea> getTasks(Long sectionId) {
        ownedSection(sectionId);
        return taskRepository.findBySectionIdAndActiveTrueOrderByDueDateAsc(sectionId)
                .stream()
                .map(task -> {
                    DtoTarea dto = taskMapper.toDto(task);
                    dto.setSubmissionCount(submissionRepository.countByTaskIdAndActiveTrue(task.getId()));
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional
    public DtoTarea createTask(Long sectionId, DtoTareaRequest dto,
                               String clientIp, String userAgent) {
        Seccion section = ownedSection(sectionId);
        TareaCurso task = new TareaCurso();
        task.setSection(section);
        task.setTitle(dto.getTitle().trim());
        task.setInstructions(dto.getInstructions().trim());
        task.setDueDate(dto.getDueDate());
        task.setMaxScore(dto.getMaxScore());
        task.setPublishedBy(UtilidadesSeguridad.getCurrentUsername());
        task.setPublishedAt(LocalDateTime.now());
        task.setActive(true);
        TareaCurso saved = taskRepository.save(task);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "TAREAS",
                "Tarea publicada: " + saved.getTitle(),
                "/api/v1/portal/teacher/sections/" + sectionId + "/tasks",
                "POST", clientIp, "SUCCESS", userAgent, "tb_tareas", saved.getId());
        notificationService.notificarEstudiantesDeSeccion(sectionId, "TAREA",
                "Nueva tarea: " + saved.getTitle(),
                "Fecha límite: " + saved.getDueDate() + ". Puntaje máximo: "
                        + saved.getMaxScore().stripTrailingZeros().toPlainString() + ".",
                "/my-progress?view=trabajo");
        DtoTarea result = taskMapper.toDto(saved);
        result.setSubmissionCount(0);
        return result;
    }

    @Override
    @Transactional
    public DtoTarea updateTask(Long taskId, DtoTareaRequest dto,
                               String clientIp, String userAgent) {
        TareaCurso task = ownedTask(taskId);
        task.setTitle(dto.getTitle().trim());
        task.setInstructions(dto.getInstructions().trim());
        task.setDueDate(dto.getDueDate());
        task.setMaxScore(dto.getMaxScore());
        TareaCurso saved = taskRepository.save(task);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "TAREAS",
                "Tarea actualizada: " + saved.getTitle(),
                "/api/v1/portal/teacher/tasks/" + taskId,
                "PUT", clientIp, "SUCCESS", userAgent, "tb_tareas", taskId);

        DtoTarea result = taskMapper.toDto(saved);
        result.setSubmissionCount(submissionRepository.countByTaskIdAndActiveTrue(taskId));
        return result;
    }

    @Override
    @Transactional
    public void deleteTask(Long taskId, String clientIp, String userAgent) {
        TareaCurso task = ownedTask(taskId);
        task.setActive(false);
        taskRepository.save(task);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.DELETE, "TAREAS",
                "Tarea retirada: " + task.getTitle(),
                "/api/v1/portal/teacher/tasks/" + taskId,
                "DELETE", clientIp, "SUCCESS", userAgent, "tb_tareas", taskId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoEntregaTarea> getTaskSubmissions(Long taskId) {
        TareaCurso task = ownedTask(taskId);
        return submissionRepository.findByTaskIdAndActiveTrueOrderBySubmittedAtAsc(task.getId())
                .stream()
                .map(submissionMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DtoEntregaTarea gradeSubmission(Long submissionId, DtoCalificacionEntrega dto,
                                           String clientIp, String userAgent) {
        EntregaTarea submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Entrega", "id", submissionId));
        TareaCurso task = ownedTask(submission.getTask().getId());
        if (dto.getScore().compareTo(task.getMaxScore()) > 0) {
            throw new ExcepcionApi("La nota no puede exceder el puntaje máximo de la tarea ("
                    + task.getMaxScore().stripTrailingZeros().toPlainString() + ")");
        }

        submission.setScore(dto.getScore());
        submission.setFeedback(trimToNull(dto.getFeedback()));
        submission.setGradedBy(UtilidadesSeguridad.getCurrentUsername());
        submission.setGradedAt(LocalDateTime.now());
        EntregaTarea saved = submissionRepository.save(submission);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "TAREAS",
                "Entrega calificada: " + task.getTitle(),
                "/api/v1/portal/teacher/submissions/" + submissionId,
                "PUT", clientIp, "SUCCESS", userAgent, "tb_entregas_tarea", submissionId);

        notificationService.notificarEstudiante(saved.getStudent(), "TAREA",
                "Tarea calificada: " + task.getTitle(),
                "Nota: " + saved.getScore().stripTrailingZeros().toPlainString()
                        + " / " + task.getMaxScore().stripTrailingZeros().toPlainString()
                        + (saved.getFeedback() == null ? "." : ". " + saved.getFeedback()),
                "/my-progress?view=trabajo");

        return submissionMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoRegistroAuditoria> getSectionHistory(Long sectionId) {
        ownedSection(sectionId);
        Set<Long> evaluationIds = evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(sectionId)
                .stream()
                .map(Evaluacion::getId)
                .collect(Collectors.toSet());
        if (evaluationIds.isEmpty()) {
            evaluationIds.add(-1L);
        }
        DtoActa acta = evaluationService.getActa(sectionId);
        Long actaId = acta == null || acta.getId() == null ? -1L : acta.getId();

        return historyRepository.findSectionHistory(evaluationIds, actaId, PageRequest.of(0, 50))
                .stream()
                .map(this::toHistoryDto)
                .toList();
    }

    private DtoRegistroAuditoria toHistoryDto(RegistroAuditoria record) {
        DtoRegistroAuditoria dto = new DtoRegistroAuditoria();
        dto.setId(record.getId());
        dto.setUsername(record.getUsername());
        dto.setAction(record.getAction() == null ? null : record.getAction().name());
        dto.setModule(record.getModule());
        dto.setDescription(record.getDescription());
        dto.setEndpoint(record.getEndpoint());
        dto.setHttpMethod(record.getHttpMethod());
        dto.setEntityName(record.getEntityName());
        dto.setEntityId(record.getEntityId());
        dto.setResult(record.getResult());
        dto.setTimestamp(record.getTimestamp() == null
                ? null
                : record.getTimestamp().atZone(ZoneId.systemDefault()).toInstant());
        return dto;
    }

    private TareaCurso ownedTask(Long taskId) {
        TareaCurso task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Tarea", "id", taskId));
        ownedSection(task.getSection().getId());
        return task;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void validateLink(String link) {
        if (link != null && !link.matches("(?i)^https?://.+")) {
            throw new ExcepcionApi("El enlace debe iniciar con http:// o https://");
        }
    }

    @Override
    @Transactional
    public void saveAttendance(Long sectionId, LocalDate date, List<DtoAsistencia> attendance,
                               String clientIp, String userAgent) {
        ownedSection(sectionId);
        evaluationService.saveAttendance(sectionId, date, attendance, clientIp, userAgent);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoActa getActa(Long sectionId) {
        ownedSection(sectionId);
        return evaluationService.getActa(sectionId);
    }

    @Override
    @Transactional
    public void deleteEvaluation(Long evaluationId, String clientIp, String userAgent) {
        ownedEvaluation(evaluationId);
        evaluationService.deleteEvaluation(evaluationId, clientIp, userAgent);
    }

    private Docente currentTeacher() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        Usuario user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
        Docente teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionApi(
                        "La cuenta no tiene una ficha de docente vinculada", HttpStatus.FORBIDDEN));
        if (!teacher.isActive()) {
            throw new ExcepcionApi(
                    "Tu ficha de docente está desactivada. Contacta a la administración.",
                    HttpStatus.FORBIDDEN);
        }
        return teacher;
    }

    private Seccion ownedSection(Long sectionId) {
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        if (!section.isActive()) {
            throw new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId);
        }
        Docente teacher = currentTeacher();
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
            throw new ExcepcionApi("No tienes acceso a una sección que no está asignada a tu cuenta",
                    HttpStatus.FORBIDDEN);
        }
        return section;
    }

    private Evaluacion ownedEvaluation(Long evaluationId) {
        Evaluacion evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        ownedSection(evaluation.getSection().getId());
        return evaluation;
    }
}
