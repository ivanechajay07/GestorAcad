package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoArchivoDescarga;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.EntregaTarea;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.JustificacionAsistencia;
import com.gestoracad.entity.MaterialCurso;
import com.gestoracad.entity.MensajeDirecto;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEntregaTarea;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioJustificacionAsistencia;
import com.gestoracad.repository.RepositorioMaterialCurso;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioMensajeDirecto;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAccesoArchivos;
import com.gestoracad.service.ServicioArchivos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Validación de acceso a los archivos adjuntos del portal.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioAccesoArchivosImpl implements ServicioAccesoArchivos {

    private final RepositorioUsuario userRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioMaterialCurso materialRepository;
    private final RepositorioEntregaTarea submissionRepository;
    private final RepositorioJustificacionAsistencia justificationRepository;
    private final RepositorioMensajeDirecto messageRepository;
    private final ServicioArchivos fileService;

    public ServicioAccesoArchivosImpl(RepositorioUsuario userRepository,
                                      RepositorioEstudiante studentRepository,
                                      RepositorioDocente teacherRepository,
                                      RepositorioMatricula enrollmentRepository,
                                      RepositorioMaterialCurso materialRepository,
                                      RepositorioEntregaTarea submissionRepository,
                                      RepositorioJustificacionAsistencia justificationRepository,
                                      RepositorioMensajeDirecto messageRepository,
                                      ServicioArchivos fileService) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.materialRepository = materialRepository;
        this.submissionRepository = submissionRepository;
        this.justificationRepository = justificationRepository;
        this.messageRepository = messageRepository;
        this.fileService = fileService;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoArchivoDescarga getMaterialFile(Long materialId) {
        MaterialCurso material = materialRepository.findById(materialId)
                .filter(MaterialCurso::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Material", "id", materialId));
        Usuario user = currentUser();
        if (!isTeacherOf(user, material.getSection().getTeacher())
                && !isEnrolledStudent(user, material.getSection().getId())) {
            throw new ExcepcionRecursoNoEncontrado("Material", "id", materialId);
        }
        return download(material.getAttachmentPath(), material.getAttachmentName(),
                material.getAttachmentType());
    }

    @Override
    @Transactional(readOnly = true)
    public DtoArchivoDescarga getMessageFile(Long messageId) {
        MensajeDirecto message = messageRepository.findById(messageId)
                .filter(MensajeDirecto::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Mensaje", "id", messageId));
        Usuario user = currentUser();
        boolean teacher = message.getTeacher().getUserId().equals(user.getId());
        boolean student = message.getStudent().getUserId().equals(user.getId());
        if (!teacher && !student) {
            throw new ExcepcionRecursoNoEncontrado("Mensaje", "id", messageId);
        }
        return download(message.getAttachmentPath(), message.getAttachmentName(),
                message.getAttachmentType());
    }

    @Override
    @Transactional(readOnly = true)
    public DtoArchivoDescarga getSubmissionFile(Long submissionId) {
        EntregaTarea submission = submissionRepository.findById(submissionId)
                .filter(EntregaTarea::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Entrega", "id", submissionId));
        Usuario user = currentUser();
        Estudiante student = studentRepository.findByUserId(user.getId()).orElse(null);
        boolean owner = student != null && submission.getStudent().getId().equals(student.getId());
        boolean teacher = isTeacherOf(user, submission.getTask().getSection().getTeacher());
        if (!owner && !teacher) {
            throw new ExcepcionRecursoNoEncontrado("Entrega", "id", submissionId);
        }
        return download(submission.getAttachmentPath(), submission.getAttachmentName(),
                submission.getAttachmentType());
    }

    @Override
    @Transactional(readOnly = true)
    public DtoArchivoDescarga getJustificationFile(Long justificationId) {
        JustificacionAsistencia justification = justificationRepository.findById(justificationId)
                .filter(JustificacionAsistencia::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Justificación", "id", justificationId));
        Usuario user = currentUser();
        Estudiante student = studentRepository.findByUserId(user.getId()).orElse(null);
        boolean owner = student != null && justification.getStudent().getId().equals(student.getId());
        boolean teacher = isTeacherOf(user, justification.getSection().getTeacher());
        if (!owner && !teacher) {
            throw new ExcepcionRecursoNoEncontrado("Justificación", "id", justificationId);
        }
        return download(justification.getAttachmentPath(), justification.getAttachmentName(),
                justification.getAttachmentType());
    }

    private DtoArchivoDescarga download(String path, String name, String type) {
        if (path == null || path.isBlank()) {
            throw new ExcepcionRecursoNoEncontrado("Archivo adjunto", "id", null);
        }
        return new DtoArchivoDescarga(fileService.leer(path),
                name == null ? "adjunto" : name,
                type == null ? "application/octet-stream" : type);
    }

    private boolean isTeacherOf(Usuario user, Docente teacher) {
        if (teacher == null) return false;
        return teacherRepository.findByUserId(user.getId())
                .map(current -> current.getId().equals(teacher.getId()))
                .orElse(false);
    }

    private boolean isEnrolledStudent(Usuario user, Long sectionId) {
        return studentRepository.findByUserId(user.getId())
                .map(student -> enrollmentRepository.findActiveBySectionId(sectionId)
                        .stream()
                        .anyMatch(enrollment -> enrollment.getStudent().getId().equals(student.getId())))
                .orElse(false);
    }

    private Usuario currentUser() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }
}
