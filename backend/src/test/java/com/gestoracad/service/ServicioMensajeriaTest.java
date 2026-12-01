package com.gestoracad.service;

import com.gestoracad.dto.DtoConversacionMensaje;
import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.dto.DtoMensajeRequest;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.MensajeDirecto;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioMensajeDirecto;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.service.impl.ServicioMensajeriaImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioMensajeriaTest {

    @Mock private RepositorioMensajeDirecto messageRepository;
    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioDocente teacherRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private RepositorioSeccion sectionRepository;
    @Mock private ServicioNotificacion notificationService;
    @Mock private ServicioArchivos fileService;
    @Mock private ServicioEventosMensajeria eventService;

    @InjectMocks private ServicioMensajeriaImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void docenteListaConversacionesConUltimoMensajeYNoLeidos() {
        authenticate("carlos");
        Docente teacher = teacher(1L, 2L);
        Estudiante student = student(1L, 3L);
        Seccion section = section();
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user(2L, "carlos")));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section));
        when(enrollmentRepository.findActiveBySectionId(1L)).thenReturn(List.of(enrollment(student)));
        MensajeDirecto message = message(section, teacher, student, user(3L, "lucia"), "Hola, revisa la entrega.");
        when(messageRepository.findBySectionIdAndTeacherIdAndActiveTrueOrderByCreatedAtAsc(1L, 1L))
                .thenReturn(List.of(message));

        List<DtoConversacionMensaje> conversations = service.getTeacherConversations(1L);

        assertEquals(1, conversations.size());
        assertEquals("Hola, revisa la entrega.", conversations.get(0).getLastMessage());
        assertEquals(1, conversations.get(0).getUnreadCount());
        assertEquals("Lucía Vega", conversations.get(0).getStudentName());
    }

    @Test
    void docenteEnviaMensajeYNotificaAlEstudiante() {
        authenticate("carlos");
        Docente teacher = teacher(1L, 2L);
        Estudiante student = student(1L, 3L);
        Seccion section = section();
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user(2L, "carlos")));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section));
        when(enrollmentRepository.findByStudentIdAndSectionId(1L, 1L))
                .thenReturn(Optional.of(enrollment(student)));
        when(messageRepository.save(any(MensajeDirecto.class))).thenAnswer(invocation -> {
            MensajeDirecto saved = invocation.getArgument(0);
            saved.setId(10L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });
        DtoMensajeRequest request = new DtoMensajeRequest();
        request.setContent("Mensaje directo de prueba.");

        DtoMensajeDirecto result = service.sendTeacherMessage(1L, 1L, request);

        assertEquals("Mensaje directo de prueba.", result.getContent());
        assertEquals("DOCENTE", result.getSenderRole());
        assertEquals(1L, result.getSectionId());
        verify(notificationService).notificarEstudiante(
                any(Estudiante.class), any(), any(), any(), any());
        verify(eventService).publishToUser(eq(3L), any());
    }

    @Test
    void estudianteListaYLeeConversacionConDocente() {
        authenticate("lucia");
        Docente teacher = teacher(1L, 2L);
        Estudiante student = student(1L, 3L);
        Seccion section = section();
        section.setTeacher(teacher);
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user(3L, "lucia")));
        when(studentRepository.findByUserId(3L)).thenReturn(Optional.of(student));
        when(enrollmentRepository.findActiveByStudentId(1L)).thenReturn(List.of(enrollment(section, student)));
        MensajeDirecto message = message(section, teacher, student, user(2L, "carlos"), "Bienvenida al curso.");
        when(messageRepository.findByStudentIdAndActiveTrueOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(message));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section));
        when(enrollmentRepository.findByStudentIdAndSectionId(1L, 1L))
                .thenReturn(Optional.of(enrollment(section, student)));
        when(messageRepository.findBySectionIdAndTeacherIdAndStudentIdAndActiveTrueOrderByCreatedAtAsc(1L, 1L, 1L))
                .thenReturn(List.of(message));

        List<DtoConversacionMensaje> conversations = service.getStudentConversations();
        List<DtoMensajeDirecto> messages = service.getStudentConversation(1L, 1L);

        assertEquals(1, conversations.size());
        assertEquals(1, conversations.get(0).getUnreadCount());
        assertEquals(1, messages.size());
        assertTrue(message.isRead());
        verify(eventService).publishRead(eq(2L), any());
    }

    @Test
    void docenteEnviaAdjuntoYExponeMetadatos() {
        authenticate("carlos");
        Docente teacher = teacher(1L, 2L);
        Estudiante student = student(1L, 3L);
        Seccion section = section();
        MockMultipartFile file = new MockMultipartFile(
                "file", "informe.pdf", "application/pdf", new byte[]{1, 2, 3});
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user(2L, "carlos")));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section));
        when(enrollmentRepository.findByStudentIdAndSectionId(1L, 1L))
                .thenReturn(Optional.of(enrollment(student)));
        when(fileService.guardar(eq(file), eq("messages"))).thenReturn(
                new ServicioArchivos.ArchivoGuardado(
                        "informe.pdf", "messages/2026/11/informe.pdf", "application/pdf", 3L));
        when(messageRepository.save(any(MensajeDirecto.class))).thenAnswer(invocation -> {
            MensajeDirecto saved = invocation.getArgument(0);
            saved.setId(11L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        DtoMensajeDirecto result = service.sendTeacherMessageWithAttachment(1L, 1L, "", file);

        assertTrue(result.isHasAttachment());
        assertEquals("informe.pdf", result.getAttachmentName());
        assertEquals("application/pdf", result.getAttachmentType());
        assertEquals(3L, result.getAttachmentSize());
        assertEquals("", result.getContent());
        verify(fileService).guardar(file, "messages");
        verify(notificationService).notificarEstudiante(any(Estudiante.class), eq("MENSAJE"), any(), any(), any());
        verify(eventService).publishToUser(eq(3L), any());
    }

    @Test
    void docenteEnviaMensajeGrupalATodosLosMatriculados() {
        authenticate("carlos");
        Docente teacher = teacher(1L, 2L);
        Estudiante first = student(1L, 3L);
        Estudiante second = student(2L, 4L);
        Seccion section = section();
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user(2L, "carlos")));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section));
        when(enrollmentRepository.findActiveBySectionId(1L))
                .thenReturn(List.of(enrollment(first), enrollment(second)));
        when(messageRepository.save(any(MensajeDirecto.class))).thenAnswer(invocation -> {
            MensajeDirecto saved = invocation.getArgument(0);
            saved.setId(20L + saved.getStudent().getId());
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        int sent = service.sendTeacherBroadcast(1L, "Aviso para toda la sección", null);

        assertEquals(2, sent);
        verify(messageRepository, times(2)).save(any(MensajeDirecto.class));
        verify(notificationService, times(2)).notificarEstudiante(any(Estudiante.class), eq("MENSAJE"), any(), any(), any());
        verify(eventService, times(2)).publishToUser(any(), any());
    }

    @Test
    void rechazaMensajeSinTextoNiAdjunto() {
        authenticate("carlos");
        Docente teacher = teacher(1L, 2L);
        Estudiante student = student(1L, 3L);
        Seccion section = section();
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user(2L, "carlos")));
        when(teacherRepository.findByUserId(2L)).thenReturn(Optional.of(teacher));
        when(sectionRepository.findById(1L)).thenReturn(Optional.of(section));
        when(enrollmentRepository.findByStudentIdAndSectionId(1L, 1L))
                .thenReturn(Optional.of(enrollment(student)));

        assertThrows(ExcepcionApi.class,
                () -> service.sendTeacherMessageWithAttachment(1L, 1L, "   ", null));
    }

    private static void authenticate(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(username, null, List.of()));
    }

    private static Usuario user(Long id, String username) {
        Usuario user = new Usuario();
        user.setId(id);
        user.setUsername(username);
        return user;
    }

    private static Docente teacher(Long id, Long userId) {
        Docente teacher = new Docente();
        teacher.setId(id);
        teacher.setUserId(userId);
        teacher.setFirstName("Carlos");
        teacher.setLastName("Santana");
        return teacher;
    }

    private static Estudiante student(Long id, Long userId) {
        Estudiante student = new Estudiante();
        student.setId(id);
        student.setUserId(userId);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        return student;
    }

    private static Seccion section() {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(2L);
        period.setCode("2026-II");
        period.setCurrent(true);
        Curso course = new Curso();
        course.setId(1L);
        course.setCode("MAT-101");
        course.setName("Matemática I");
        Seccion section = new Seccion();
        section.setId(1L);
        section.setPeriod(period);
        section.setCourse(course);
        section.setCode("A");
        section.setTeacher(teacher(1L, 2L));
        return section;
    }

    private static Matricula enrollment(Estudiante student) {
        Matricula enrollment = new Matricula();
        enrollment.setStudent(student);
        enrollment.setStatus("MATRICULADO");
        enrollment.setActive(true);
        return enrollment;
    }

    private static Matricula enrollment(Seccion section, Estudiante student) {
        Matricula enrollment = enrollment(student);
        enrollment.setSection(section);
        return enrollment;
    }

    private static MensajeDirecto message(Seccion section, Docente teacher, Estudiante student,
                                          Usuario sender, String content) {
        MensajeDirecto message = new MensajeDirecto();
        message.setSection(section);
        message.setTeacher(teacher);
        message.setStudent(student);
        message.setSender(sender);
        message.setContent(content);
        message.setRead(false);
        message.setActive(true);
        message.setCreatedAt(LocalDateTime.now());
        return message;
    }
}
