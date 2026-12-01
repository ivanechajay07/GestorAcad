package com.gestoracad.controller;

import com.gestoracad.dto.DtoConversacionMensaje;
import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.dto.DtoMensajeRequest;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.service.ServicioEventosMensajeria;
import com.gestoracad.service.ServicioMensajeria;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/v1/portal")
@Tag(name = "Mensajería directa", description = "Conversaciones entre docentes y estudiantes")
public class ControladorMensajeria {

    private final ServicioMensajeria messagingService;
    private final ServicioEventosMensajeria eventService;

    public ControladorMensajeria(ServicioMensajeria messagingService,
                                 ServicioEventosMensajeria eventService) {
        this.messagingService = messagingService;
        this.eventService = eventService;
    }

    @GetMapping(value = "/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAnyRole('DOCENTE','ESTUDIANTE')")
    @Operation(summary = "Canal en tiempo real de mensajes del usuario autenticado")
    public SseEmitter streamMessages() {
        return eventService.subscribe();
    }

    @GetMapping("/teacher/sections/{id}/messages")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Conversaciones de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoConversacionMensaje>>> teacherConversations(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.getTeacherConversations(id), "Conversaciones obtenidas"));
    }

    @GetMapping("/teacher/sections/{id}/messages/{studentId}")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Mensajes con un estudiante")
    public ResponseEntity<DtoRespuestaApi<List<DtoMensajeDirecto>>> teacherConversation(
            @PathVariable Long id, @PathVariable Long studentId) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.getTeacherConversation(id, studentId), "Mensajes obtenidos"));
    }

    @PostMapping("/teacher/sections/{id}/messages/{studentId}")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Enviar un mensaje a un estudiante")
    public ResponseEntity<DtoRespuestaApi<DtoMensajeDirecto>> sendTeacherMessage(
            @PathVariable Long id,
            @PathVariable Long studentId,
            @Valid @RequestBody DtoMensajeRequest dto) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.sendTeacherMessage(id, studentId, dto), "Mensaje enviado"));
    }

    @PostMapping(value = "/teacher/sections/{id}/messages/{studentId}/attachment",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Enviar un mensaje con adjunto a un estudiante")
    public ResponseEntity<DtoRespuestaApi<DtoMensajeDirecto>> sendTeacherAttachment(
            @PathVariable Long id,
            @PathVariable Long studentId,
            @RequestParam(value = "content", required = false) String content,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.sendTeacherMessageWithAttachment(id, studentId, content, file),
                "Mensaje enviado"));
    }

    @PostMapping(value = "/teacher/sections/{id}/messages/broadcast",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Enviar un mensaje a todos los estudiantes de la sección")
    public ResponseEntity<DtoRespuestaApi<Integer>> sendTeacherBroadcast(
            @PathVariable Long id,
            @RequestParam(value = "content", required = false) String content,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        int sent = messagingService.sendTeacherBroadcast(id, content, file);
        return ResponseEntity.ok(DtoRespuestaApi.ok(sent,
                "Mensaje enviado a " + sent + (sent == 1 ? " estudiante" : " estudiantes")));
    }

    @GetMapping("/student/messages")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Conversaciones del estudiante")
    public ResponseEntity<DtoRespuestaApi<List<DtoConversacionMensaje>>> studentConversations() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.getStudentConversations(), "Conversaciones obtenidas"));
    }

    @GetMapping("/student/messages/{sectionId}/{teacherId}")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Mensajes con un docente")
    public ResponseEntity<DtoRespuestaApi<List<DtoMensajeDirecto>>> studentConversation(
            @PathVariable Long sectionId, @PathVariable Long teacherId) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.getStudentConversation(sectionId, teacherId), "Mensajes obtenidos"));
    }

    @PostMapping("/student/messages/{sectionId}/{teacherId}")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Responder a un docente")
    public ResponseEntity<DtoRespuestaApi<DtoMensajeDirecto>> sendStudentMessage(
            @PathVariable Long sectionId,
            @PathVariable Long teacherId,
            @Valid @RequestBody DtoMensajeRequest dto) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.sendStudentMessage(sectionId, teacherId, dto), "Mensaje enviado"));
    }

    @PostMapping(value = "/student/messages/{sectionId}/{teacherId}/attachment",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Responder a un docente con un adjunto")
    public ResponseEntity<DtoRespuestaApi<DtoMensajeDirecto>> sendStudentAttachment(
            @PathVariable Long sectionId,
            @PathVariable Long teacherId,
            @RequestParam(value = "content", required = false) String content,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                messagingService.sendStudentMessageWithAttachment(sectionId, teacherId, content, file),
                "Mensaje enviado"));
    }
}
