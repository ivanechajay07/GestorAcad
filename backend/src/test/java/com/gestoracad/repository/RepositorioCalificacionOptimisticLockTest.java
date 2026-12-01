package com.gestoracad.repository;

import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica el bloqueo optimista de calificaciones y actas con datos propios,
 * sin depender del estado de otros tests.
 */
@SpringBootTest
@ActiveProfiles("test")
class RepositorioCalificacionOptimisticLockTest {

    private static final String PERIOD_CODE = "2026-LOCK";
    private static final String COURSE_CODE = "LOCK-101";
    private static final String SECTION_CODE = "L";
    private static final String TEACHER_USER = "docente.lock";
    private static final String TEACHER_CODE = "DOC-LOCK-01";
    private static final String STUDENT_CODE = "LOCK-EST-01";
    private static final String EVALUATION_NAME = "Examen de bloqueo";

    @Autowired private RepositorioUsuario userRepository;
    @Autowired private RepositorioDocente teacherRepository;
    @Autowired private RepositorioPeriodoAcademico periodRepository;
    @Autowired private RepositorioCurso courseRepository;
    @Autowired private RepositorioSeccion sectionRepository;
    @Autowired private RepositorioEstudiante studentRepository;
    @Autowired private RepositorioMatricula enrollmentRepository;
    @Autowired private RepositorioEvaluacion evaluationRepository;
    @Autowired private RepositorioCalificacion gradeRepository;

    private Long gradeId;

    @BeforeEach
    void setUp() {
        PeriodoAcademico period = periodRepository.findByCode(PERIOD_CODE).orElseGet(() -> {
            PeriodoAcademico created = new PeriodoAcademico();
            created.setCode(PERIOD_CODE);
            created.setName("Periodo de bloqueo optimista");
            created.setStartDate(LocalDate.of(2026, 3, 1));
            created.setEndDate(LocalDate.of(2026, 7, 15));
            return periodRepository.save(created);
        });

        Curso course = courseRepository.findByCode(COURSE_CODE).orElseGet(() -> {
            Curso created = new Curso();
            created.setCode(COURSE_CODE);
            created.setName("Curso de bloqueo optimista");
            created.setCredits(3);
            created.setTheoryHours(2);
            created.setPracticeHours(1);
            created.setType("GENERAL");
            return courseRepository.save(created);
        });

        Usuario user = userRepository.findByUsername(TEACHER_USER).orElseGet(() -> {
            Usuario created = new Usuario();
            created.setUsername(TEACHER_USER);
            created.setEmail("docente.lock@unintep.edu.pe");
            created.setPasswordHash("{noop}test");
            created.setFirstName("Docente");
            created.setLastName("Lock");
            return userRepository.save(created);
        });

        Docente teacher = teacherRepository.findByCode(TEACHER_CODE).orElseGet(() -> {
            Docente created = new Docente();
            created.setCode(TEACHER_CODE);
            created.setFirstName("Docente");
            created.setLastName("Lock");
            created.setDocumentId("LOCK-0001");
            created.setEmail("docente.lock@unintep.edu.pe");
            created.setCategory("PRINCIPAL");
            created.setDedication("TIEMPO_COMPLETO");
            created.setUserId(user.getId());
            return teacherRepository.save(created);
        });

        Seccion section = sectionRepository
                .findByPeriodIdAndCourseIdAndCodeIgnoreCase(period.getId(), course.getId(), SECTION_CODE)
                .orElseGet(() -> {
                    Seccion created = new Seccion();
                    created.setPeriod(period);
                    created.setCourse(course);
                    created.setTeacher(teacher);
                    created.setCode(SECTION_CODE);
                    created.setCapacity(20);
                    created.setSchedule("MAR 08:00-10:00");
                    return sectionRepository.save(created);
                });

        Estudiante student = studentRepository.findByCode(STUDENT_CODE).orElseGet(() -> {
            Estudiante created = new Estudiante();
            created.setCode(STUDENT_CODE);
            created.setFirstName("Estudiante");
            created.setLastName("Lock");
            created.setDocumentId("LOCK-EST-0001");
            created.setEmail("estudiante.lock@unintep.edu.pe");
            return studentRepository.save(created);
        });

        if (enrollmentRepository.findByStudentIdAndSectionId(student.getId(), section.getId()).isEmpty()) {
            Matricula enrollment = new Matricula();
            enrollment.setStudent(student);
            enrollment.setSection(section);
            enrollment.setEnrollmentDate(LocalDate.of(2026, 3, 2));
            enrollment.setStatus("MATRICULADO");
            enrollmentRepository.save(enrollment);
        }

        Evaluacion evaluation = evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(section.getId())
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    Evaluacion created = new Evaluacion();
                    created.setSection(section);
                    created.setName(EVALUATION_NAME);
                    created.setType("PARCIAL");
                    created.setWeight(new BigDecimal("100"));
                    created.setMaxScore(new BigDecimal("20"));
                    created.setPublished(true);
                    return evaluationRepository.save(created);
                });

        Calificacion grade = gradeRepository
                .findByEvaluationIdAndStudentId(evaluation.getId(), student.getId())
                .orElseGet(() -> {
                    Calificacion created = new Calificacion();
                    created.setEvaluation(evaluation);
                    created.setStudent(student);
                    created.setScore(new BigDecimal("15.00"));
                    return gradeRepository.save(created);
                });
        gradeId = grade.getId();
    }

    @Test
    @DisplayName("Una calificación desactualizada no puede sobrescribir un cambio reciente")
    void staleGradeCannotOverwriteNewerChange() {
        Calificacion stale = gradeRepository.findById(gradeId).orElseThrow();
        Calificacion current = gradeRepository.findById(gradeId).orElseThrow();
        current.setScore(new BigDecimal("16.00"));
        Calificacion saved = gradeRepository.saveAndFlush(current);
        assertTrue(saved.getVersion() >= 1L);

        stale.setScore(new BigDecimal("19.00"));
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> gradeRepository.saveAndFlush(stale));

        Calificacion persisted = gradeRepository.findById(gradeId).orElseThrow();
        assertEquals(new BigDecimal("16.00"), persisted.getScore());
    }
}
