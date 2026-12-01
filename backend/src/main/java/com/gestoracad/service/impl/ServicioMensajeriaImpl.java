package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoConversacionMensaje;
import com.gestoracad.dto.DtoLecturaMensaje;
import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.dto.DtoMensajeRequest;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.MensajeDirecto;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioMensajeDirecto;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioArchivos;
import com.gestoracad.service.ServicioEventosMensajeria;
import com.gestoracad.service.ServicioMensajeria;
import com.gestoracad.service.ServicioNotificacion;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ServicioMensajeriaImpl implements ServicioMensajeria {

    private final RepositorioMensajeDirecto messageRepository;
    private final RepositorioUsuario userRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioSeccion sectionRepository;
    private final ServicioNotificacion notificationService;
    private final ServicioArchivos fileService;
    private final ServicioEventosMensajeria eventService;

    public ServicioMensajeriaImpl(RepositorioMensajeDirecto messageRepository,
                                  RepositorioUsuario userRepository,
                                  RepositorioDocente teacherRepository,
                                  RepositorioEstudiante studentRepository,
                                  RepositorioMatricula enrollmentRepository,
                                  RepositorioSeccion sectionRepository,
                                  ServicioNotificacion notificationService,
                                  ServicioArchivos fileService,
                                  ServicioEventosMensajeria eventService) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.sectionRepository = sectionRepository;
        this.notificationService = notificationService;
        this.fileService = fileService;
        this.eventService = eventService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoConversacionMensaje> getTeacherConversations(Long sectionId) {
        Usuario user = currentUser();
        Docente teacher = currentTeacher(user);
        Seccion section = ownedSection(sectionId, teacher);
        List<MensajeDirecto> messages = messageRepository
                .findBySectionIdAndTeacherIdAndActiveTrueOrderByCreatedAtAsc(sectionId, teacher.getId());

        List<DtoConversacionMensaje> conversations = new ArrayList<>();
        for (Matricula enrollment : enrollmentRepository.findActiveBySectionId(sectionId)) {
            Estudiante student = enrollment.getStudent();
            List<MensajeDirecto> studentMessages = messages.stream()
                    .filter(message -> message.getStudent().getId().equals(student.getId()))
                    .toList();
            DtoConversacionMensaje conversation = baseConversation(section, teacher, student);
            if (!studentMessages.isEmpty()) {
                MensajeDirecto last = studentMessages.get(studentMessages.size() - 1);
                conversation.setLastMessage(last.getContent());
                conversation.setLastMessageAt(toInstant(last.getCreatedAt()));
            }
            conversation.setUnreadCount(studentMessages.stream()
                    .filter(message -> message.getSender().getId().equals(student.getUserId()) && !message.isRead())
                    .count());
            conversations.add(conversation);
        }
        conversations.sort(Comparator
                .comparing(DtoConversacionMensaje::getLastMessageAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(DtoConversacionMensaje::getStudentName));
        return conversations;
    }

    @Override
    @Transactional
    public List<DtoMensajeDirecto> getTeacherConversation(Long sectionId, Long studentId) {
        Usuario user = currentUser();
        Docente teacher = currentTeacher(user);
        Seccion section = ownedSection(sectionId, teacher);
        Estudiante student = ensureEnrolled(sectionId, studentId);
        List<MensajeDirecto> messages = messageRepository
                .findBySectionIdAndTeacherIdAndStudentIdAndActiveTrueOrderByCreatedAtAsc(
                        sectionId, teacher.getId(), studentId);
        markIncomingRead(messages, teacher.getUserId());
        return messages.stream().map(message -> toMessageDto(message, section, teacher, student)).toList();
    }

    @Override
    @Transactional
    public DtoMensajeDirecto sendTeacherMessage(Long sectionId, Long studentId, DtoMensajeRequest dto) {
        return deliverTeacherMessage(sectionId, studentId, dto == null ? null : dto.getContent(), null);
    }

    @Override
    @Transactional
    public DtoMensajeDirecto sendTeacherMessageWithAttachment(Long sectionId, Long studentId, String content,
                                                              MultipartFile file) {
        return deliverTeacherMessage(sectionId, studentId, content, file);
    }

    @Override
    @Transactional
    public int sendTeacherBroadcast(Long sectionId, String content, MultipartFile file) {
        Usuario user = currentUser();
        Docente teacher = currentTeacher(user);
        Seccion section = ownedSection(sectionId, teacher);
        List<Matricula> enrollments = enrollmentRepository.findActiveBySectionId(sectionId);
        if (enrollments.isEmpty()) {
            throw new ExcepcionApi("La sección no tiene estudiantes matriculados");
        }
        String normalized = normalizeContent(content, hasFile(file));
        ServicioArchivos.ArchivoGuardado attachment = storeAttachment(file);
        for (Matricula enrollment : enrollments) {
            Estudiante student = enrollment.getStudent();
            MensajeDirecto message = createMessage(section, teacher, student, user, normalized, attachment);
            notificationService.notificarEstudiante(
                    student,
                    "MENSAJE",
                    "Mensaje para la sección " + section.getCourse().getCode() + "-" + section.getCode(),
                    snippet(normalized, attachment == null ? null : attachment.originalName()),
                    "/my-progress?view=bandeja&tab=mensajes");
            eventService.publishToUser(student.getUserId(), toMessageDto(message, section, teacher, student));
        }
        return enrollments.size();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoConversacionMensaje> getStudentConversations() {
        Usuario user = currentUser();
        Estudiante student = currentStudent(user);
        List<MensajeDirecto> messages = messageRepository.findByStudentIdAndActiveTrueOrderByCreatedAtDesc(student.getId());
        List<DtoConversacionMensaje> conversations = new ArrayList<>();

        for (Matricula enrollment : enrollmentRepository.findActiveByStudentId(student.getId())) {
            Seccion section = enrollment.getSection();
            Docente teacher = section.getTeacher();
            if (teacher == null || !section.getPeriod().isCurrent()) {
                continue;
            }
            List<MensajeDirecto> sectionMessages = messages.stream()
                    .filter(message -> message.getSection().getId().equals(section.getId())
                            && message.getTeacher().getId().equals(teacher.getId()))
                    .toList();
            DtoConversacionMensaje conversation = baseConversation(section, teacher, student);
            if (!sectionMessages.isEmpty()) {
                MensajeDirecto last = sectionMessages.get(0);
                conversation.setLastMessage(last.getContent());
                conversation.setLastMessageAt(toInstant(last.getCreatedAt()));
            }
            conversation.setUnreadCount(sectionMessages.stream()
                    .filter(message -> message.getSender().getId().equals(teacher.getUserId()) && !message.isRead())
                    .count());
            conversations.add(conversation);
        }
        conversations.sort(Comparator
                .comparing(DtoConversacionMensaje::getLastMessageAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(DtoConversacionMensaje::getCourseName));
        return conversations;
    }

    @Override
    @Transactional
    public List<DtoMensajeDirecto> getStudentConversation(Long sectionId, Long teacherId) {
        Usuario user = currentUser();
        Estudiante student = currentStudent(user);
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        Docente teacher = section.getTeacher();
        if (teacher == null || !teacher.getId().equals(teacherId)) {
            throw new ExcepcionRecursoNoEncontrado("Conversación", "docente", teacherId);
        }
        ensureEnrolled(sectionId, student.getId());
        List<MensajeDirecto> messages = messageRepository
                .findBySectionIdAndTeacherIdAndStudentIdAndActiveTrueOrderByCreatedAtAsc(
                        sectionId, teacherId, student.getId());
        markIncomingRead(messages, student.getUserId());
        return messages.stream().map(message -> toMessageDto(message, section, teacher, student)).toList();
    }

    @Override
    @Transactional
    public DtoMensajeDirecto sendStudentMessage(Long sectionId, Long teacherId, DtoMensajeRequest dto) {
        return deliverStudentMessage(sectionId, teacherId, dto == null ? null : dto.getContent(), null);
    }

    @Override
    @Transactional
    public DtoMensajeDirecto sendStudentMessageWithAttachment(Long sectionId, Long teacherId, String content,
                                                              MultipartFile file) {
        return deliverStudentMessage(sectionId, teacherId, content, file);
    }

    private DtoMensajeDirecto deliverTeacherMessage(Long sectionId, Long studentId, String content,
                                                    MultipartFile file) {
        Usuario user = currentUser();
        Docente teacher = currentTeacher(user);
        Seccion section = ownedSection(sectionId, teacher);
        Estudiante student = ensureEnrolled(sectionId, studentId);
        String normalized = normalizeContent(content, hasFile(file));
        MensajeDirecto message = createMessage(section, teacher, student, user, normalized, storeAttachment(file));
        notificationService.notificarEstudiante(
                student,
                "MENSAJE",
                "Nuevo mensaje de " + teacherName(teacher),
                snippet(normalized, message.getAttachmentName()),
                "/my-progress?view=bandeja&tab=mensajes");
        DtoMensajeDirecto dto = toMessageDto(message, section, teacher, student);
        eventService.publishToUser(student.getUserId(), dto);
        return dto;
    }

    private DtoMensajeDirecto deliverStudentMessage(Long sectionId, Long teacherId, String content,
                                                    MultipartFile file) {
        Usuario user = currentUser();
        Estudiante student = currentStudent(user);
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        Docente teacher = section.getTeacher();
        if (teacher == null || !teacher.getId().equals(teacherId)) {
            throw new ExcepcionRecursoNoEncontrado("Conversación", "docente", teacherId);
        }
        ensureEnrolled(sectionId, student.getId());
        String normalized = normalizeContent(content, hasFile(file));
        MensajeDirecto message = createMessage(section, teacher, student, user, normalized, storeAttachment(file));
        notificationService.notificarDocente(
                teacher,
                "MENSAJE",
                "Nuevo mensaje de " + studentName(student),
                snippet(normalized, message.getAttachmentName()),
                "/my-sections/" + sectionId + "?tab=messages");
        DtoMensajeDirecto dto = toMessageDto(message, section, teacher, student);
        eventService.publishToUser(teacher.getUserId(), dto);
        return dto;
    }

    private MensajeDirecto createMessage(Seccion section, Docente teacher, Estudiante student,
                                          Usuario sender, String content,
                                          ServicioArchivos.ArchivoGuardado attachment) {
        MensajeDirecto message = new MensajeDirecto();
        message.setSection(section);
        message.setTeacher(teacher);
        message.setStudent(student);
        message.setSender(sender);
        message.setContent(content);
        message.setRead(false);
        message.setActive(true);
        if (attachment != null) {
            message.setAttachmentName(attachment.originalName());
            message.setAttachmentPath(attachment.storedPath());
            message.setAttachmentType(attachment.contentType());
            message.setAttachmentSize(attachment.size());
        }
        return messageRepository.save(message);
    }

    private boolean hasFile(MultipartFile file) {
        return file != null && !file.isEmpty();
    }

    private ServicioArchivos.ArchivoGuardado storeAttachment(MultipartFile file) {
        return hasFile(file) ? fileService.guardar(file, "messages") : null;
    }

    private void markIncomingRead(List<MensajeDirecto> messages, Long readerUserId) {
        boolean changed = false;
        LocalDateTime readAt = LocalDateTime.now();
        for (MensajeDirecto message : messages) {
            if (!message.getSender().getId().equals(readerUserId) && !message.isRead()) {
                message.setRead(true);
                message.setReadAt(readAt);
                changed = true;
            }
        }
        if (!changed || messages.isEmpty()) {
            return;
        }
        messageRepository.saveAll(messages);

        MensajeDirecto sample = messages.get(0);
        boolean readerIsTeacher = sample.getTeacher().getUserId().equals(readerUserId);
        Long recipientUserId = readerIsTeacher
                ? sample.getStudent().getUserId()
                : sample.getTeacher().getUserId();
        DtoLecturaMensaje receipt = new DtoLecturaMensaje();
        receipt.setSectionId(sample.getSection().getId());
        receipt.setTeacherId(sample.getTeacher().getId());
        receipt.setStudentId(sample.getStudent().getId());
        receipt.setReaderRole(readerIsTeacher ? "DOCENTE" : "ESTUDIANTE");
        receipt.setReadAt(toInstant(readAt));
        eventService.publishRead(recipientUserId, receipt);
    }

    private DtoConversacionMensaje baseConversation(Seccion section, Docente teacher, Estudiante student) {
        DtoConversacionMensaje conversation = new DtoConversacionMensaje();
        conversation.setSectionId(section.getId());
        conversation.setPeriodCode(section.getPeriod().getCode());
        conversation.setCourseCode(section.getCourse().getCode());
        conversation.setCourseName(section.getCourse().getName());
        conversation.setSectionCode(section.getCode());
        conversation.setTeacherId(teacher.getId());
        conversation.setTeacherName(teacherName(teacher));
        conversation.setStudentId(student.getId());
        conversation.setStudentCode(student.getCode());
        conversation.setStudentName(studentName(student));
        return conversation;
    }

    private DtoMensajeDirecto toMessageDto(MensajeDirecto message, Seccion section,
                                            Docente teacher, Estudiante student) {
        DtoMensajeDirecto dto = new DtoMensajeDirecto();
        dto.setId(message.getId());
        dto.setSectionId(section.getId());
        dto.setStudentId(student.getId());
        dto.setStudentCode(student.getCode());
        dto.setStudentName(studentName(student));
        dto.setTeacherId(teacher.getId());
        dto.setTeacherName(teacherName(teacher));
        dto.setSenderRole(message.getSender().getId().equals(teacher.getUserId()) ? "DOCENTE" : "ESTUDIANTE");
        dto.setContent(message.getContent());
        dto.setRead(message.isRead());
        dto.setReadAt(toInstant(message.getReadAt()));
        dto.setAttachmentName(message.getAttachmentName());
        dto.setAttachmentType(message.getAttachmentType());
        dto.setAttachmentSize(message.getAttachmentSize());
        dto.setHasAttachment(message.getAttachmentPath() != null && !message.getAttachmentPath().isBlank());
        dto.setCreatedAt(toInstant(message.getCreatedAt()));
        return dto;
    }

    private Usuario currentUser() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }

    private Docente currentTeacher(Usuario user) {
        return teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Ficha de docente", "usuario", user.getUsername()));
    }

    private Estudiante currentStudent(Usuario user) {
        return studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Ficha de estudiante", "usuario", user.getUsername()));
    }

    private Seccion ownedSection(Long sectionId, Docente teacher) {
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
            throw new ExcepcionApi("No tienes acceso a esta sección", HttpStatus.FORBIDDEN);
        }
        return section;
    }

    private Estudiante ensureEnrolled(Long sectionId, Long studentId) {
        Matricula enrollment = enrollmentRepository.findByStudentIdAndSectionId(studentId, sectionId)
                .filter(Matricula::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Matrícula", "sección", sectionId));
        return enrollment.getStudent();
    }

    private String normalizeContent(String content, boolean hasAttachment) {
        String text = content == null ? "" : content.trim();
        if (text.isEmpty() && !hasAttachment) {
            throw new ExcepcionApi("El mensaje no puede estar vacío");
        }
        if (text.length() > 1000) {
            throw new ExcepcionApi("El mensaje no puede exceder 1000 caracteres");
        }
        return text;
    }

    private String teacherName(Docente teacher) {
        return (teacher.getFirstName() + " " + teacher.getLastName()).trim();
    }

    private String studentName(Estudiante student) {
        return (student.getFirstName() + " " + student.getLastName()).trim();
    }

    private String snippet(String content, String attachmentName) {
        String value = content == null ? "" : content.trim();
        if (value.isEmpty()) {
            value = attachmentName == null ? "Adjunto" : "Adjunto: " + attachmentName;
        }
        return value.length() <= 120 ? value : value.substring(0, 117) + "...";
    }

    private Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toInstant();
    }
}
