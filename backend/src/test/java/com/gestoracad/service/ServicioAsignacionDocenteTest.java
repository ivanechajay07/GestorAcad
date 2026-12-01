package com.gestoracad.service;

import com.gestoracad.dto.DtoAsignacionDocente;
import com.gestoracad.entity.AsignacionDocente;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.mapper.MapeadorAsignacionDocente;
import com.gestoracad.repository.RepositorioAsignacionDocente;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.service.impl.ServicioAsignacionDocenteImpl;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la vinculación entre asignaciones docentes y secciones reales.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioAsignacionDocenteTest {

    @Mock private RepositorioAsignacionDocente assignmentRepository;
    @Mock private RepositorioDocente teacherRepository;
    @Mock private RepositorioSeccion sectionRepository;
    @Mock private ServicioAuditoria auditService;

    private ServicioAsignacionDocenteImpl service;

    @BeforeEach
    void setUp() {
        service = new ServicioAsignacionDocenteImpl(assignmentRepository, teacherRepository,
                sectionRepository, new MapeadorAsignacionDocente(), auditService);
    }

    @Test
    @DisplayName("Crear una asignación con sección sincroniza el docente y deriva los datos académicos")
    void createWithSectionSynchronizesTeacherAndDerivesData() {
        Docente teacher = teacher(5L, "Carlos", "Santana");
        Seccion section = section(9L, null);
        DtoAsignacionDocente dto = payload(section.getId());

        when(teacherRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(sectionRepository.findById(9L)).thenReturn(Optional.of(section));
        when(assignmentRepository.findByTeacherIdOrderByPeriodDescCourseAsc(5L)).thenReturn(List.of());
        when(assignmentRepository.existsByTeacherIdAndSectionRefIdAndActiveTrue(5L, 9L)).thenReturn(false);
        when(assignmentRepository.save(any(AsignacionDocente.class))).thenAnswer(invocation -> {
            AsignacionDocente saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        DtoAsignacionDocente result = service.createAssignment(5L, dto, "127.0.0.1", "JUnit");

        assertEquals(9L, result.getSectionId());
        assertEquals("A", result.getSectionCode());
        assertEquals("2026-II", result.getPeriodCode());
        assertEquals("2026-II", result.getPeriod());
        assertEquals("Matemática I", result.getCourse());
        assertEquals("MAT-101", result.getCourseCode());
        assertEquals(4, result.getCredits());
        assertEquals(3, result.getTheoryHours());
        assertEquals(2, result.getPracticeHours());
        assertEquals(5, result.getTotalHours());
        assertEquals(teacher, section.getTeacher());
        verify(sectionRepository).save(section);
    }

    @Test
    @DisplayName("Eliminar una asignación revoca el docente de la sección sin borrarla")
    void deleteAssignmentClearsSectionTeacher() {
        Docente teacher = teacher(5L, "Carlos", "Santana");
        Seccion section = section(9L, teacher);
        AsignacionDocente assignment = assignment(100L, teacher, section);

        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(assignment));

        service.deleteAssignment(100L, "127.0.0.1", "JUnit");

        assertFalse(assignment.isActive());
        assertNull(section.getTeacher());
        verify(sectionRepository).save(section);
    }

    @Test
    @DisplayName("Una asignación legada sin sección se registra como no vinculada")
    void legacyAssignmentIsAuditedAsUnlinked() {
        Docente teacher = teacher(5L, "Carlos", "Santana");
        DtoAsignacionDocente dto = payload(null);

        when(teacherRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(assignmentRepository.findByTeacherIdOrderByPeriodDescCourseAsc(5L)).thenReturn(List.of());
        when(assignmentRepository.save(any(AsignacionDocente.class))).thenAnswer(invocation -> {
            AsignacionDocente saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        DtoAsignacionDocente result = service.createAssignment(5L, dto, "127.0.0.1", "JUnit");

        assertNull(result.getSectionId());
        assertTrue(result.getCourse().contains("Matemática"));
        verify(auditService).log(any(), any(), any(), org.mockito.ArgumentMatchers.contains("sin sección vinculada"),
                any(), any(), any(), any(), any(), any(), any());
    }

    private DtoAsignacionDocente payload(Long sectionId) {
        DtoAsignacionDocente dto = new DtoAsignacionDocente();
        dto.setSectionId(sectionId);
        dto.setStatus("ASIGNADA");
        if (sectionId == null) {
            dto.setPeriod("2026-II");
            dto.setCourse("Matemática I");
            dto.setCourseCode("MAT-101");
            dto.setSection("A");
            dto.setCredits(4);
        }
        return dto;
    }

    private Docente teacher(Long id, String firstName, String lastName) {
        Docente teacher = new Docente();
        teacher.setId(id);
        teacher.setFirstName(firstName);
        teacher.setLastName(lastName);
        teacher.setActive(true);
        return teacher;
    }

    private Seccion section(Long id, Docente teacher) {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(1L);
        period.setCode("2026-II");
        period.setName("Periodo 2026-II");
        period.setActive(true);

        Curso course = new Curso();
        course.setId(2L);
        course.setCode("MAT-101");
        course.setName("Matemática I");
        course.setCredits(4);
        course.setTheoryHours(3);
        course.setPracticeHours(2);
        course.setActive(true);

        Seccion section = new Seccion();
        section.setId(id);
        section.setPeriod(period);
        section.setCourse(course);
        section.setCode("A");
        section.setTeacher(teacher);
        section.setActive(true);
        return section;
    }

    private AsignacionDocente assignment(Long id, Docente teacher, Seccion section) {
        AsignacionDocente assignment = new AsignacionDocente();
        assignment.setId(id);
        assignment.setTeacher(teacher);
        assignment.setSectionRef(section);
        assignment.setPeriod(section.getPeriod().getCode());
        assignment.setCourse(section.getCourse().getName());
        assignment.setCourseCode(section.getCourse().getCode());
        assignment.setSection(section.getCode());
        assignment.setActive(true);
        return assignment;
    }
}
