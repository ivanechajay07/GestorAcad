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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Obligación o pago registrado para un estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Entity
@Table(name = "tb_pagos_estudiante")
public class PagoEstudiante extends EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Estudiante student;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "periodo_id")
    private PeriodoAcademico period;

    @Column(name = "concepto", nullable = false, length = 150)
    private String concept;

    @Column(name = "monto", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate dueDate;

    @Column(name = "estado", nullable = false, length = 20)
    private String status = "PENDIENTE";

    @Column(name = "fecha_pago")
    private LocalDateTime paidAt;

    @Column(name = "metodo", length = 50)
    private String method;

    @Column(name = "referencia", length = 100)
    private String reference;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Estudiante getStudent() { return student; }
    public void setStudent(Estudiante student) { this.student = student; }
    public PeriodoAcademico getPeriod() { return period; }
    public void setPeriod(PeriodoAcademico period) { this.period = period; }
    public String getConcept() { return concept; }
    public void setConcept(String concept) { this.concept = concept; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
}
