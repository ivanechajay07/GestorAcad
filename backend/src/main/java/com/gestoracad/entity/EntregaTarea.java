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

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entrega de una tarea por un estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Entity
@Table(name = "tb_entregas_tarea")
public class EntregaTarea extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "tarea_id", nullable = false)
    private TareaCurso task;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Estudiante student;

    @Column(name = "contenido", length = 2000)
    private String content;

    @Column(name = "enlace", length = 500)
    private String link;

    @Column(name = "fecha_entrega", nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "nota", precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "retroalimentacion", length = 1000)
    private String feedback;

    @Column(name = "calificado_por", length = 100)
    private String gradedBy;

    @Column(name = "fecha_calificacion")
    private LocalDateTime gradedAt;

    @Column(name = "archivo_nombre", length = 255)
    private String attachmentName;

    @Column(name = "archivo_ruta", length = 500)
    private String attachmentPath;

    @Column(name = "archivo_tipo", length = 100)
    private String attachmentType;

    @Column(name = "archivo_tamanio")
    private Long attachmentSize;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public TareaCurso getTask() { return task; }
    public void setTask(TareaCurso task) { this.task = task; }
    public Estudiante getStudent() { return student; }
    public void setStudent(Estudiante student) { this.student = student; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public String getFeedback() { return feedback; }
    public void setFeedback(String feedback) { this.feedback = feedback; }
    public String getGradedBy() { return gradedBy; }
    public void setGradedBy(String gradedBy) { this.gradedBy = gradedBy; }
    public LocalDateTime getGradedAt() { return gradedAt; }
    public void setGradedAt(LocalDateTime gradedAt) { this.gradedAt = gradedAt; }
    public String getAttachmentName() { return attachmentName; }
    public void setAttachmentName(String attachmentName) { this.attachmentName = attachmentName; }
    public String getAttachmentPath() { return attachmentPath; }
    public void setAttachmentPath(String attachmentPath) { this.attachmentPath = attachmentPath; }
    public String getAttachmentType() { return attachmentType; }
    public void setAttachmentType(String attachmentType) { this.attachmentType = attachmentType; }
    public Long getAttachmentSize() { return attachmentSize; }
    public void setAttachmentSize(Long attachmentSize) { this.attachmentSize = attachmentSize; }
}
