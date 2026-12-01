package com.gestoracad.service;

import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Matricula;
import com.gestoracad.mapper.MapeadorEstudiante;
import com.gestoracad.repository.RepositorioAdmisionEstudiante;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioEstudianteImpl;
import com.gestoracad.service.impl.SincronizadorIdentidad;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas del retiro automático de matrículas al desactivar una ficha.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioEstudianteImplTest {

    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioAdmisionEstudiante admissionRepository;
    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private ServicioCatalogoAcademico catalogService;
    @Mock private ServicioAuditoria auditService;
    @Mock private SincronizadorIdentidad identitySynchronizer;

    private ServicioEstudianteImpl service;

    @BeforeEach
    void setUp() {
        service = new ServicioEstudianteImpl(studentRepository, admissionRepository, userRepository,
                enrollmentRepository, new MapeadorEstudiante(), catalogService, auditService,
                identitySynchronizer);
    }

    private Estudiante student() {
        Estudiante student = new Estudiante();
        student.setId(10L);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        student.setActive(true);
        return student;
    }

    private Matricula enrollment(Long id) {
        Matricula enrollment = new Matricula();
        enrollment.setId(id);
        enrollment.setStudent(student());
        enrollment.setStatus("MATRICULADO");
        enrollment.setActive(true);
        return enrollment;
    }

    @Test
    @DisplayName("Desactivar la ficha retira en lote sus matrículas activas")
    void deleteStudentWithdrawsActiveEnrollments() {
        Estudiante student = student();
        Matricula first = enrollment(1L);
        Matricula second = enrollment(2L);
        when(studentRepository.findById(10L)).thenReturn(Optional.of(student));
        when(enrollmentRepository.findActiveByStudentId(10L)).thenReturn(List.of(first, second));

        service.deleteStudent(10L, "127.0.0.1", "JUnit");

        assertFalse(student.isActive());
        assertNotNull(student.getDeletedAt());
        for (Matricula enrollment : List.of(first, second)) {
            assertEquals("RETIRADO", enrollment.getStatus());
            assertFalse(enrollment.isActive());
            assertNotNull(enrollment.getDeletedAt());
            assertEquals("Ficha de estudiante desactivada", enrollment.getObservation());
        }
        verify(enrollmentRepository).saveAll(List.of(first, second));
    }

    @Test
    @DisplayName("Deshabilitar la ficha retira sus matrículas activas")
    void disablingStatusWithdrawsActiveEnrollments() {
        Estudiante student = student();
        Matricula enrollment = enrollment(1L);
        when(studentRepository.findById(10L)).thenReturn(Optional.of(student));
        when(enrollmentRepository.findActiveByStudentId(10L)).thenReturn(List.of(enrollment));

        service.toggleStudentStatus(10L, false, "127.0.0.1", "JUnit");

        assertFalse(student.isActive());
        assertFalse(enrollment.isActive());
        assertEquals("RETIRADO", enrollment.getStatus());
        verify(enrollmentRepository).saveAll(List.of(enrollment));
    }

    @Test
    @DisplayName("Reactivar la ficha no restaura matrículas automáticamente")
    void enablingStatusDoesNotRestoreEnrollments() {
        Estudiante student = student();
        student.setActive(false);
        when(studentRepository.findById(10L)).thenReturn(Optional.of(student));

        service.toggleStudentStatus(10L, true, "127.0.0.1", "JUnit");

        assertTrue(student.isActive());
        verify(enrollmentRepository, never()).findActiveByStudentId(10L);
        verify(enrollmentRepository, never()).saveAll(anyList());
    }
}
