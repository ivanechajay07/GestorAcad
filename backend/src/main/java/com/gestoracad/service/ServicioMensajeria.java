package com.gestoracad.service;

import com.gestoracad.dto.DtoConversacionMensaje;
import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.dto.DtoMensajeRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ServicioMensajeria {

    List<DtoConversacionMensaje> getTeacherConversations(Long sectionId);

    List<DtoMensajeDirecto> getTeacherConversation(Long sectionId, Long studentId);

    DtoMensajeDirecto sendTeacherMessage(Long sectionId, Long studentId, DtoMensajeRequest dto);

    DtoMensajeDirecto sendTeacherMessageWithAttachment(Long sectionId, Long studentId, String content,
                                                       MultipartFile file);

    int sendTeacherBroadcast(Long sectionId, String content, MultipartFile file);

    List<DtoConversacionMensaje> getStudentConversations();

    List<DtoMensajeDirecto> getStudentConversation(Long sectionId, Long teacherId);

    DtoMensajeDirecto sendStudentMessage(Long sectionId, Long teacherId, DtoMensajeRequest dto);

    DtoMensajeDirecto sendStudentMessageWithAttachment(Long sectionId, Long teacherId, String content,
                                                       MultipartFile file);
}
