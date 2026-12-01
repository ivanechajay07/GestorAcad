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

/**
 * Puntaje obtenido por un estudiante en un criterio de rúbrica.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Entity
@Table(name = "tb_calificacion_criterios")
public class CalificacionCriterio extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "calificacion_id", nullable = false)
    private Calificacion grade;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "criterio_id", nullable = false)
    private RubricaCriterio criterion;

    @Column(name = "puntaje", nullable = false, precision = 5, scale = 2)
    private BigDecimal score = BigDecimal.ZERO;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Calificacion getGrade() {
        return grade;
    }

    public void setGrade(Calificacion grade) {
        this.grade = grade;
    }

    public RubricaCriterio getCriterion() {
        return criterion;
    }

    public void setCriterion(RubricaCriterio criterion) {
        this.criterion = criterion;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }
}
