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
 * Evaluación del desempeño docente realizada por un estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Entity
@Table(name = "tb_evaluaciones_docentes")
public class EvaluacionDocente extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Estudiante student;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "seccion_id", nullable = false)
    private Seccion section;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "docente_id", nullable = false)
    private Docente teacher;

    @Column(name = "claridad", nullable = false)
    private int clarity;

    @Column(name = "dominio", nullable = false)
    private int mastery;

    @Column(name = "metodologia", nullable = false)
    private int methodology;

    @Column(name = "trato", nullable = false)
    private int treatment;

    @Column(name = "puntualidad", nullable = false)
    private int punctuality;

    @Column(name = "promedio", nullable = false, precision = 3, scale = 2)
    private BigDecimal average;

    @Column(name = "comentario", length = 1000)
    private String comment;

    @Column(name = "fecha_evaluacion", nullable = false)
    private LocalDateTime evaluatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Estudiante getStudent() { return student; }
    public void setStudent(Estudiante student) { this.student = student; }
    public Seccion getSection() { return section; }
    public void setSection(Seccion section) { this.section = section; }
    public Docente getTeacher() { return teacher; }
    public void setTeacher(Docente teacher) { this.teacher = teacher; }
    public int getClarity() { return clarity; }
    public void setClarity(int clarity) { this.clarity = clarity; }
    public int getMastery() { return mastery; }
    public void setMastery(int mastery) { this.mastery = mastery; }
    public int getMethodology() { return methodology; }
    public void setMethodology(int methodology) { this.methodology = methodology; }
    public int getTreatment() { return treatment; }
    public void setTreatment(int treatment) { this.treatment = treatment; }
    public int getPunctuality() { return punctuality; }
    public void setPunctuality(int punctuality) { this.punctuality = punctuality; }
    public BigDecimal getAverage() { return average; }
    public void setAverage(BigDecimal average) { this.average = average; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public LocalDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(LocalDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}
