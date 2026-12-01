package com.gestoracad.dto;

import java.time.Instant;

/**
 * Evento en tiempo real que indica que una conversación fue leída por uno de
 * sus participantes.
 */
public class DtoLecturaMensaje {

    private Long sectionId;
    private Long teacherId;
    private Long studentId;
    private String readerRole;
    private Instant readAt;

    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public Long getTeacherId() { return teacherId; }
    public void setTeacherId(Long teacherId) { this.teacherId = teacherId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public String getReaderRole() { return readerRole; }
    public void setReaderRole(String readerRole) { this.readerRole = readerRole; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }
}
