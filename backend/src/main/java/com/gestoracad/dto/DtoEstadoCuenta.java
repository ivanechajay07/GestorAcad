package com.gestoracad.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Estado de cuenta consolidado del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoEstadoCuenta {

    private BigDecimal totalPaid = BigDecimal.ZERO;
    private BigDecimal totalPending = BigDecimal.ZERO;
    private int overdueCount;
    private LocalDate nextDueDate;
    private String nextConcept;
    private List<DtoPagoEstudiante> payments = new ArrayList<>();

    public BigDecimal getTotalPaid() { return totalPaid; }
    public void setTotalPaid(BigDecimal totalPaid) { this.totalPaid = totalPaid; }
    public BigDecimal getTotalPending() { return totalPending; }
    public void setTotalPending(BigDecimal totalPending) { this.totalPending = totalPending; }
    public int getOverdueCount() { return overdueCount; }
    public void setOverdueCount(int overdueCount) { this.overdueCount = overdueCount; }
    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }
    public String getNextConcept() { return nextConcept; }
    public void setNextConcept(String nextConcept) { this.nextConcept = nextConcept; }
    public List<DtoPagoEstudiante> getPayments() { return payments; }
    public void setPayments(List<DtoPagoEstudiante> payments) { this.payments = payments; }
}
