package com.gestoracad.dto;

import java.math.BigDecimal;

/**
 * Resumen de una competencia dentro de una rúbrica.
 * {@code average} se expresa en escala 0-20 y es nulo cuando aún no hay puntajes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoCompetenciaNivel {

    private String competency;
    private BigDecimal average;
    private BigDecimal weight = BigDecimal.ZERO;

    public String getCompetency() {
        return competency;
    }

    public void setCompetency(String competency) {
        this.competency = competency;
    }

    public BigDecimal getAverage() {
        return average;
    }

    public void setAverage(BigDecimal average) {
        this.average = average;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }
}
