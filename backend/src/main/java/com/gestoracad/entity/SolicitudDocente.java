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

@Entity
@Table(name = "tb_solicitudes_docente")
public class SolicitudDocente extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tipo", nullable = false, length = 30)
    private String type;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "seccion_id", nullable = false)
    private Seccion section;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "docente_id", nullable = false)
    private Docente teacher;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "evaluacion_id")
    private Evaluacion evaluation;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "estudiante_id")
    private Estudiante student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origen_id")
    private SolicitudDocente origin;

    @Column(name = "nota_anterior", precision = 5, scale = 2)
    private BigDecimal oldScore;

    @Column(name = "nota_nueva", precision = 5, scale = 2)
    private BigDecimal newScore;

    @Column(name = "motivo", nullable = false, length = 1000)
    private String reason;

    @Column(name = "estado", nullable = false, length = 20)
    private String status = "PENDIENTE";

    @Column(name = "revisado_por", length = 100)
    private String reviewedBy;

    @Column(name = "fecha_revision")
    private LocalDateTime reviewedAt;

    @Column(name = "respuesta", length = 500)
    private String response;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Seccion getSection() { return section; }
    public void setSection(Seccion section) { this.section = section; }
    public Docente getTeacher() { return teacher; }
    public void setTeacher(Docente teacher) { this.teacher = teacher; }
    public Evaluacion getEvaluation() { return evaluation; }
    public void setEvaluation(Evaluacion evaluation) { this.evaluation = evaluation; }
    public Estudiante getStudent() { return student; }
    public void setStudent(Estudiante student) { this.student = student; }
    public SolicitudDocente getOrigin() { return origin; }
    public void setOrigin(SolicitudDocente origin) { this.origin = origin; }
    public BigDecimal getOldScore() { return oldScore; }
    public void setOldScore(BigDecimal oldScore) { this.oldScore = oldScore; }
    public BigDecimal getNewScore() { return newScore; }
    public void setNewScore(BigDecimal newScore) { this.newScore = newScore; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getResponse() { return response; }
    public void setResponse(String response) { this.response = response; }
}
