package com.gestoracad.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Rúbrica configurada para una evaluación.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoRubricaEvaluacion {

    private Long evaluationId;
    private List<DtoRubricaCriterio> criteria = new ArrayList<>();
    private BigDecimal totalWeight = BigDecimal.ZERO;
    private List<DtoCompetenciaNivel> competencies = new ArrayList<>();

    public Long getEvaluationId() {
        return evaluationId;
    }

    public void setEvaluationId(Long evaluationId) {
        this.evaluationId = evaluationId;
    }

    public List<DtoRubricaCriterio> getCriteria() {
        return criteria;
    }

    public void setCriteria(List<DtoRubricaCriterio> criteria) {
        this.criteria = criteria;
    }

    public BigDecimal getTotalWeight() {
        return totalWeight;
    }

    public void setTotalWeight(BigDecimal totalWeight) {
        this.totalWeight = totalWeight;
    }

    public List<DtoCompetenciaNivel> getCompetencies() {
        return competencies;
    }

    public void setCompetencies(List<DtoCompetenciaNivel> competencies) {
        this.competencies = competencies;
    }
}
