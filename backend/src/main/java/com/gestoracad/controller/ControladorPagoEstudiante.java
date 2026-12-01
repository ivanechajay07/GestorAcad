package com.gestoracad.controller;

import com.gestoracad.dto.DtoPagoEstudiante;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.service.ServicioPagoEstudiante;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST del módulo administrativo de pagos del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Pagos de estudiantes", description = "Obligaciones, pagos y estado de cuenta")
public class ControladorPagoEstudiante {

    private final ServicioPagoEstudiante paymentService;

    public ControladorPagoEstudiante(ServicioPagoEstudiante paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/student/{studentId}")
    @PreAuthorize("hasAuthority('ESTUDIANTE_VIEW')")
    @Operation(summary = "Listar pagos activos de un estudiante",
            description = "Devuelve las obligaciones y pagos vigentes ordenados por vencimiento")
    public ResponseEntity<DtoRespuestaApi<List<DtoPagoEstudiante>>> listByStudent(
            @PathVariable Long studentId) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                paymentService.listByStudent(studentId), "Pagos obtenidos exitosamente"));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ESTUDIANTE_EDIT')")
    @Operation(summary = "Registrar un pago u obligación")
    public ResponseEntity<DtoRespuestaApi<DtoPagoEstudiante>> create(
            @RequestBody DtoPagoEstudiante dto, HttpServletRequest request) {
        DtoPagoEstudiante created = paymentService.create(dto,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return new ResponseEntity<>(DtoRespuestaApi.ok(created, "Pago registrado exitosamente"),
                HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ESTUDIANTE_EDIT')")
    @Operation(summary = "Actualizar un pago u obligación")
    public ResponseEntity<DtoRespuestaApi<DtoPagoEstudiante>> update(
            @PathVariable Long id, @RequestBody DtoPagoEstudiante dto, HttpServletRequest request) {
        DtoPagoEstudiante updated = paymentService.update(id, dto,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(updated, "Pago actualizado exitosamente"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ESTUDIANTE_EDIT')")
    @Operation(summary = "Desactivar un pago u obligación")
    public ResponseEntity<DtoRespuestaApi<Void>> delete(@PathVariable Long id, HttpServletRequest request) {
        paymentService.delete(id, request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Pago desactivado exitosamente"));
    }
}
