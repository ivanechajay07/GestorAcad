package com.gestoracad.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Mensaje directo entre un docente y un estudiante dentro de una sección.
 */
@Entity
@Table(name = "tb_mensajes_directos")
public class MensajeDirecto extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "seccion_id", nullable = false)
    private Seccion section;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "docente_id", nullable = false)
    private Docente teacher;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Estudiante student;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "emisor_usuario_id", nullable = false)
    private Usuario sender;

    @Column(name = "contenido", nullable = false, length = 1000)
    private String content;

    @Column(name = "leido", nullable = false)
    private boolean read;

    @Column(name = "leido_at")
    private LocalDateTime readAt;

    @Column(name = "adjunto_nombre", length = 255)
    private String attachmentName;

    @Column(name = "adjunto_ruta", length = 500)
    private String attachmentPath;

    @Column(name = "adjunto_tipo", length = 150)
    private String attachmentType;

    @Column(name = "adjunto_tamano")
    private Long attachmentSize;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Seccion getSection() { return section; }
    public void setSection(Seccion section) { this.section = section; }
    public Docente getTeacher() { return teacher; }
    public void setTeacher(Docente teacher) { this.teacher = teacher; }
    public Estudiante getStudent() { return student; }
    public void setStudent(Estudiante student) { this.student = student; }
    public Usuario getSender() { return sender; }
    public void setSender(Usuario sender) { this.sender = sender; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public LocalDateTime getReadAt() { return readAt; }
    public void setReadAt(LocalDateTime readAt) { this.readAt = readAt; }
    public String getAttachmentName() { return attachmentName; }
    public void setAttachmentName(String attachmentName) { this.attachmentName = attachmentName; }
    public String getAttachmentPath() { return attachmentPath; }
    public void setAttachmentPath(String attachmentPath) { this.attachmentPath = attachmentPath; }
    public String getAttachmentType() { return attachmentType; }
    public void setAttachmentType(String attachmentType) { this.attachmentType = attachmentType; }
    public Long getAttachmentSize() { return attachmentSize; }
    public void setAttachmentSize(Long attachmentSize) { this.attachmentSize = attachmentSize; }
}
