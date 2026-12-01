package com.gestoracad.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.dto.DtoGuardarLibroNotas;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.repository.RepositorioCurso;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioPeriodoAcademico;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integración de los endpoints del libro de notas consolidado
 * del portal docente.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ControladorPortalDocenteLibroNotasTest {

    private static final String TEACHER_USER = "docente.gradebook";
    private static final String PERIOD_CODE = "2026-GBK";
    private static final String COURSE_CODE = "GBK-101";
    private static final String SECTION_CODE = "G";
    private static final String TEACHER_CODE = "DOC-GBK-01";
    private static final String STUDENT_CODE = "GBK-EST-01";
    private static final String EVALUATION_NAME = "Examen final";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RepositorioUsuario userRepository;

    @Autowired
    private RepositorioDocente teacherRepository;

    @Autowired
    private RepositorioPeriodoAcademico periodRepository;

    @Autowired
    private RepositorioCurso courseRepository;

    @Autowired
    private RepositorioSeccion sectionRepository;

    @Autowired
    private RepositorioEstudiante studentRepository;

    @Autowired
    private RepositorioMatricula enrollmentRepository;

    @Autowired
    private RepositorioEvaluacion evaluationRepository;

    private Long sectionId;
    private Long evaluationId;
    private Long studentId;
    private Long periodId;
    private Long courseId;

    @BeforeEach
    void setUp() {
        PeriodoAcademico period = periodRepository.findByCode(PERIOD_CODE).orElseGet(() -> {
            PeriodoAcademico created = new PeriodoAcademico();
            created.setCode(PERIOD_CODE);
            created.setName("Periodo de pruebas del libro de notas");
            created.setStartDate(LocalDate.of(2026, 3, 1));
            created.setEndDate(LocalDate.of(2026, 7, 15));
            return periodRepository.save(created);
        });

        Curso course = courseRepository.findByCode(COURSE_CODE).orElseGet(() -> {
            Curso created = new Curso();
            created.setCode(COURSE_CODE);
            created.setName("Curso de pruebas del libro de notas");
            created.setCredits(4);
            created.setTheoryHours(3);
            created.setPracticeHours(2);
            created.setType("GENERAL");
            return courseRepository.save(created);
        });

        Usuario user = userRepository.findByUsername(TEACHER_USER).orElseGet(() -> {
            Usuario created = new Usuario();
            created.setUsername(TEACHER_USER);
            created.setEmail("docente.gradebook@unintep.edu.pe");
            created.setPasswordHash("{noop}test");
            created.setFirstName("Docente");
            created.setLastName("Gradebook");
            return userRepository.save(created);
        });

        Docente teacher = teacherRepository.findByCode(TEACHER_CODE).orElseGet(() -> {
            Docente created = new Docente();
            created.setCode(TEACHER_CODE);
            created.setFirstName("Docente");
            created.setLastName("Gradebook");
            created.setDocumentId("GBK-0001");
            created.setEmail("docente.gradebook@unintep.edu.pe");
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
                    created.setCapacity(30);
                    created.setSchedule("LUN 08:00-10:00");
                    return sectionRepository.save(created);
                });
        sectionId = section.getId();
        periodId = period.getId();
        courseId = course.getId();

        Estudiante student = studentRepository.findByCode(STUDENT_CODE).orElseGet(() -> {
            Estudiante created = new Estudiante();
            created.setCode(STUDENT_CODE);
            created.setFirstName("Estudiante");
            created.setLastName("Gradebook");
            created.setDocumentId("GBK-EST-0001");
            created.setEmail("estudiante.gradebook@unintep.edu.pe");
            return studentRepository.save(created);
        });
        studentId = student.getId();

        if (enrollmentRepository.findByStudentIdAndSectionId(studentId, sectionId).isEmpty()) {
            Matricula enrollment = new Matricula();
            enrollment.setStudent(student);
            enrollment.setSection(section);
            enrollment.setEnrollmentDate(LocalDate.of(2026, 3, 2));
            enrollment.setStatus("MATRICULADO");
            enrollmentRepository.save(enrollment);
        }

        List<Evaluacion> evaluations = evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(sectionId);
        Evaluacion evaluation;
        if (evaluations.isEmpty()) {
            evaluation = new Evaluacion();
            evaluation.setSection(section);
            evaluation.setName(EVALUATION_NAME);
            evaluation.setType("FINAL");
            evaluation.setWeight(new BigDecimal("100"));
            evaluation.setMaxScore(new BigDecimal("20"));
            evaluation.setPublished(true);
            evaluation = evaluationRepository.save(evaluation);
        } else {
            evaluation = evaluations.get(0);
        }
        evaluationId = evaluation.getId();
    }

    private DtoGuardarLibroNotas changePayload(String score) {
        DtoGuardarLibroNotas.CambioNota change = new DtoGuardarLibroNotas.CambioNota();
        change.setEvaluationId(evaluationId);
        change.setStudentId(studentId);
        change.setScore(score == null ? null : new BigDecimal(score));
        DtoGuardarLibroNotas dto = new DtoGuardarLibroNotas();
        dto.setChanges(List.of(change));
        return dto;
    }

    @Test
    @DisplayName("Rechaza con 401 el libro de notas sin autenticación")
    void gradebookRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/gradebook", sectionId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("Rechaza con 403 a una cuenta sin rol docente")
    void gradebookRequiresTeacherRole() throws Exception {
        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/gradebook", sectionId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_DOCENTE"})
    @DisplayName("Devuelve el libro de notas de una sección propia en GET")
    void returnsGradebook() throws Exception {
        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/gradebook", sectionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.sectionId").value(sectionId))
                .andExpect(jsonPath("$.data.sectionCode").value(SECTION_CODE))
                .andExpect(jsonPath("$.data.editable").value(true))
                .andExpect(jsonPath("$.data.students.length()").value(1))
                .andExpect(jsonPath("$.data.students[0].studentCode").value(STUDENT_CODE))
                .andExpect(jsonPath("$.data.evaluations.length()").value(1))
                .andExpect(jsonPath("$.data.evaluations[0].name").value(EVALUATION_NAME));
    }

    @Test
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_DOCENTE"})
    @DisplayName("Guarda una nota por lote y la segunda vez no genera cambios")
    void savesGradebookAndIsIdempotent() throws Exception {
        String body = objectMapper.writeValueAsString(changePayload("15"));

        mockMvc.perform(put("/api/v1/portal/teacher/sections/{id}/gradebook", sectionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.created").value(1))
                .andExpect(jsonPath("$.data.updated").value(0))
                .andExpect(jsonPath("$.data.gradebook.students[0].grades[0].score").value(15.0))
                .andExpect(jsonPath("$.data.gradebook.students[0].average").value(15.0));

        mockMvc.perform(put("/api/v1/portal/teacher/sections/{id}/gradebook", sectionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.created").value(0))
                .andExpect(jsonPath("$.data.updated").value(0))
                .andExpect(jsonPath("$.data.unchanged").value(1));
    }

    @Test
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_DOCENTE"})
    @DisplayName("Descarga el acta PDF de una sección propia")
    void downloadsOwnActaPdf() throws Exception {
        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/acta.pdf", sectionId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(result -> assertTrue(result.getResponse().getContentAsByteArray().length > 0));
    }

    @Test
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_DOCENTE"})
    @DisplayName("Rechaza con 403 el acta PDF de una sección ajena")
    void rejectsForeignActaPdf() throws Exception {
        Seccion foreign = sectionRepository
                .findByPeriodIdAndCourseIdAndCodeIgnoreCase(periodId, courseId, "G2")
                .orElseGet(() -> {
                    Seccion created = new Seccion();
                    created.setPeriod(periodRepository.findById(periodId).orElseThrow());
                    created.setCourse(courseRepository.findById(courseId).orElseThrow());
                    created.setCode("G2");
                    created.setCapacity(30);
                    return sectionRepository.save(created);
                });

        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/acta.pdf", foreign.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_DOCENTE"})
    @DisplayName("Rechaza con 400 un lote vacío")
    void rejectsEmptyBatch() throws Exception {
        DtoGuardarLibroNotas dto = new DtoGuardarLibroNotas();
        dto.setChanges(List.of());

        mockMvc.perform(put("/api/v1/portal/teacher/sections/{id}/gradebook", sectionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
