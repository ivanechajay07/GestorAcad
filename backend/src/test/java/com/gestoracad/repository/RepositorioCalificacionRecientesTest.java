package com.gestoracad.repository;

import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Verifica que el aviso de notas recientes solo cuente calificaciones de
 * evaluaciones activas y publicadas.
 */
@SpringBootTest
@ActiveProfiles("test")
class RepositorioCalificacionRecientesTest {

    private static final String PERIOD_CODE = "2026-REC";
    private static final String COURSE_CODE = "REC-101";
    private static final String SECTION_CODE = "R";
    private static final String STUDENT_CODE = "REC-EST-01";

    @Autowired private RepositorioPeriodoAcademico periodRepository;
    @Autowired private RepositorioCurso courseRepository;
    @Autowired private RepositorioSeccion sectionRepository;
    @Autowired private RepositorioEstudiante studentRepository;
    @Autowired private RepositorioEvaluacion evaluationRepository;
    @Autowired private RepositorioCalificacion gradeRepository;

    private Estudiante student;

    @BeforeEach
    void setUp() {
        PeriodoAcademico period = periodRepository.findByCode(PERIOD_CODE).orElseGet(() -> {
            PeriodoAcademico created = new PeriodoAcademico();
            created.setCode(PERIOD_CODE);
            created.setName("Periodo de notas recientes");
            created.setStartDate(LocalDate.of(2026, 3, 1));
            created.setEndDate(LocalDate.of(2026, 7, 15));
            return periodRepository.save(created);
        });

        Curso course = courseRepository.findByCode(COURSE_CODE).orElseGet(() -> {
            Curso created = new Curso();
            created.setCode(COURSE_CODE);
            created.setName("Curso de notas recientes");
            created.setCredits(3);
            created.setTheoryHours(2);
            created.setPracticeHours(1);
            created.setType("GENERAL");
            return courseRepository.save(created);
        });

        Seccion section = sectionRepository
                .findByPeriodIdAndCourseIdAndCodeIgnoreCase(period.getId(), course.getId(), SECTION_CODE)
                .orElseGet(() -> {
                    Seccion created = new Seccion();
                    created.setPeriod(period);
                    created.setCourse(course);
                    created.setCode(SECTION_CODE);
                    created.setCapacity(20);
                    return sectionRepository.save(created);
                });

        student = studentRepository.findByCode(STUDENT_CODE).orElseGet(() -> {
            Estudiante created = new Estudiante();
            created.setCode(STUDENT_CODE);
            created.setFirstName("Estudiante");
            created.setLastName("Reciente");
            created.setDocumentId("REC-EST-0001");
            created.setEmail("estudiante.reciente@unintep.edu.pe");
            return studentRepository.save(created);
        });

        if (evaluationRepository.findBySectionIdAndActiveTrueOrderByDateAscIdAsc(section.getId()).isEmpty()) {
            evaluationRepository.save(evaluation(section, "Publicada activa", true, true));
            evaluationRepository.save(evaluation(section, "No publicada", false, true));
            evaluationRepository.save(evaluation(section, "Publicada inactiva", true, false));
        }

        for (Evaluacion evaluation : evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(section.getId())) {
            createGrade(evaluation);
        }
        for (Evaluacion evaluation : evaluationRepository.findAll()) {
            if (!evaluation.isActive() && evaluation.getSection() != null
                    && evaluation.getSection().getId().equals(section.getId())) {
                createGrade(evaluation);
            }
        }
    }

    @Test
    @DisplayName("Solo cuenta y fecha calificaciones de evaluaciones activas y publicadas")
    void countsOnlyPublishedActiveGrades() {
        long count = gradeRepository.countRecentByStudentId(student.getId(), LocalDateTime.now().minusDays(1));
        LocalDateTime latest = gradeRepository.findLatestUpdateByStudentId(
                student.getId(), LocalDateTime.now().minusDays(1));

        assertEquals(1, count);
        assertNotNull(latest);
    }

    private Evaluacion evaluation(Seccion section, String name, boolean published, boolean active) {
        Evaluacion evaluation = new Evaluacion();
        evaluation.setSection(section);
        evaluation.setName(name + " " + STUDENT_CODE);
        evaluation.setType("PARCIAL");
        evaluation.setWeight(new BigDecimal("0"));
        evaluation.setMaxScore(new BigDecimal("20"));
        evaluation.setPublished(published);
        evaluation.setActive(active);
        return evaluation;
    }

    private void createGrade(Evaluacion evaluation) {
        boolean exists = gradeRepository.findByEvaluationIdAndStudentId(evaluation.getId(), student.getId())
                .isPresent();
        if (exists) {
            return;
        }
        Calificacion grade = new Calificacion();
        grade.setEvaluation(evaluation);
        grade.setStudent(student);
        grade.setScore(new BigDecimal("15.00"));
        grade.setActive(true);
        gradeRepository.save(grade);
    }
}
