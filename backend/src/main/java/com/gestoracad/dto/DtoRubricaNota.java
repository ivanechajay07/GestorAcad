package com.gestoracad.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Nota calculada de un estudiante a partir de la rúbrica de la evaluación.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoRubricaNota {

    private Long evaluationId;
    private Long studentId;
    private String studentCode;
    private String studentName;
    private List<Criterio> criteria = new ArrayList<>();
    private BigDecimal finalScore;
    private String observation;
    private List<DtoCompetenciaNivel> competencies = new ArrayList<>();

    public Long getEvaluationId() {
        return evaluationId;
    }

    public void setEvaluationId(Long evaluationId) {
        this.evaluationId = evaluationId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public String getStudentCode() {
        return studentCode;
    }

    public void setStudentCode(String studentCode) {
        this.studentCode = studentCode;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public List<Criterio> getCriteria() {
        return criteria;
    }

    public void setCriteria(List<Criterio> criteria) {
        this.criteria = criteria;
    }

    public BigDecimal getFinalScore() {
        return finalScore;
    }

    public void setFinalScore(BigDecimal finalScore) {
        this.finalScore = finalScore;
    }

    public String getObservation() {
        return observation;
    }

    public void setObservation(String observation) {
        this.observation = observation;
    }

    public List<DtoCompetenciaNivel> getCompetencies() {
        return competencies;
    }

    public void setCompetencies(List<DtoCompetenciaNivel> competencies) {
        this.competencies = competencies;
    }

    /**
     * Detalle de un criterio con el puntaje obtenido.
     */
    public static class Criterio {

        private Long criterionId;
        private String name;
        private String description;
        private String competency;
        private BigDecimal weight;
        private Integer order;
        private BigDecimal score;

        public Long getCriterionId() {
            return criterionId;
        }

        public void setCriterionId(Long criterionId) {
            this.criterionId = criterionId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getCompetency() {
            return competency;
        }

        public void setCompetency(String competency) {
            this.competency = competency;
        }

        public BigDecimal getWeight() {
            return weight;
        }

        public void setWeight(BigDecimal weight) {
            this.weight = weight;
        }

        public Integer getOrder() {
            return order;
        }

        public void setOrder(Integer order) {
            this.order = order;
        }

        public BigDecimal getScore() {
            return score;
        }

        public void setScore(BigDecimal score) {
            this.score = score;
        }
    }
}
