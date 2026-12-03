package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoDocenteElegible;
import com.gestoracad.dto.DtoElegibilidadCurso;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.EspecialidadDocente;
import com.gestoracad.entity.PlanCurso;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.repository.RepositorioCurso;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEspecialidadDocente;
import com.gestoracad.repository.RepositorioPlanCurso;
import com.gestoracad.service.ServicioElegibilidadDocente;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementación de afinidad docente-curso usando la malla curricular:
 * curso → plan_cursos → plan → carrera → facultad.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioElegibilidadDocenteImpl implements ServicioElegibilidadDocente {

    private static final Set<String> IGNORED_WORDS = Set.of(
            "para", "como", "desde", "este", "esta", "sobre", "entre", "curso", "cursos",
            "materia", "taller", "seminario", "introduccion", "fundamentos", "general",
            "aplicada", "aplicado", "basica", "basico", "ingenieria", "ciencias", "facultad",
            "carrera", "escuela", "profesional", "academico", "academica");

    private final RepositorioCurso courseRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioPlanCurso planCourseRepository;
    private final RepositorioEspecialidadDocente specialtyRepository;

    public ServicioElegibilidadDocenteImpl(RepositorioCurso courseRepository,
                                           RepositorioDocente teacherRepository,
                                           RepositorioPlanCurso planCourseRepository,
                                           RepositorioEspecialidadDocente specialtyRepository) {
        this.courseRepository = courseRepository;
        this.teacherRepository = teacherRepository;
        this.planCourseRepository = planCourseRepository;
        this.specialtyRepository = specialtyRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoElegibilidadCurso evaluarCurso(Long courseId) {
        Curso course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Curso", "id", courseId));
        List<PlanCurso> plans = planCourseRepository.findActiveByCourseIdWithCareerAndFaculty(courseId);

        DtoElegibilidadCurso result = new DtoElegibilidadCurso();
        result.setCourseId(course.getId());
        result.setCourseCode(course.getCode());
        result.setCourseName(course.getName());
        result.setCourseType(course.getType());
        result.setHasCurriculum(!plans.isEmpty());
        result.getFaculties().addAll(faculties(plans));
        result.getCareers().addAll(careers(plans));

        List<Docente> teachers = teacherRepository.findAllByOrderByLastNameAscFirstNameAsc()
                .stream()
                .filter(Docente::isActive)
                .toList();

        List<DtoDocenteElegible> eligible = new ArrayList<>();
        for (Docente teacher : teachers) {
            eligible.add(toEligible(teacher, course, plans));
        }
        eligible.sort(Comparator
                .comparingInt((DtoDocenteElegible item) -> order(item.getMatchType()))
                .thenComparing(DtoDocenteElegible::getFullName, String.CASE_INSENSITIVE_ORDER));
        result.getTeachers().addAll(eligible);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public void validarAsignacion(Docente teacher, Curso course) {
        if (teacher == null || course == null) {
            return;
        }
        List<PlanCurso> plans = planCourseRepository.findActiveByCourseIdWithCareerAndFaculty(course.getId());
        String match = matchType(teacher, course, plans);
        if ("NINGUNA".equals(match) && !plans.isEmpty()
                && "ESPECIFICO".equalsIgnoreCase(course.getType())) {
            Set<String> expected = faculties(plans);
            throw new ExcepcionApi("El docente " + teacher.getFirstName() + " " + teacher.getLastName()
                    + " pertenece a "
                    + (teacher.getFaculty() == null ? "una facultad no registrada" : teacher.getFaculty().getName())
                    + ", pero el curso " + course.getCode()
                    + " solo se ofrece en: " + String.join(", ", expected)
                    + ". Asigna un docente del área correspondiente.");
        }
    }

    private DtoDocenteElegible toEligible(Docente teacher, Curso course, List<PlanCurso> plans) {
        String match = matchType(teacher, course, plans);
        DtoDocenteElegible dto = new DtoDocenteElegible();
        dto.setId(teacher.getId());
        dto.setCode(teacher.getCode());
        dto.setFullName((teacher.getFirstName() + " " + teacher.getLastName()).trim());
        dto.setFacultyName(teacher.getFaculty() == null ? null : teacher.getFaculty().getName());
        dto.setMainSpecialty(teacher.getMainSpecialty());
        dto.setMatchType(match);
        dto.setSpecialtyMatched("ESPECIALIDAD".equals(match));
        return dto;
    }

    private String matchType(Docente teacher, Curso course, List<PlanCurso> plans) {
        if (plans.isEmpty()) {
            return "SIN_MALLA";
        }
        Long facultyId = teacher.getFaculty() == null ? null : teacher.getFaculty().getId();
        if (facultyId != null && plans.stream()
                .anyMatch(plan -> plan.getPlan().getCareer().getFaculty().getId().equals(facultyId))) {
            return "FACULTAD";
        }
        return matchesSpecialty(teacher, course, plans) ? "ESPECIALIDAD" : "NINGUNA";
    }

    private boolean matchesSpecialty(Docente teacher, Curso course, List<PlanCurso> plans) {
        Set<String> courseTokens = tokens(course.getName());
        plans.forEach(plan -> {
            courseTokens.addAll(tokens(plan.getPlan().getCareer().getName()));
            courseTokens.addAll(tokens(plan.getPlan().getCareer().getFaculty().getName()));
        });
        if (courseTokens.isEmpty()) {
            return false;
        }

        Set<String> teacherTokens = new LinkedHashSet<>();
        teacherTokens.addAll(tokens(teacher.getMainSpecialty()));
        teacherTokens.addAll(tokens(teacher.getDepartment()));
        for (EspecialidadDocente specialty : specialtyRepository.findByTeacherIdAndActiveTrue(teacher.getId())) {
            teacherTokens.addAll(tokens(specialty.getName()));
            teacherTokens.addAll(tokens(specialty.getArea()));
        }
        return teacherTokens.stream().anyMatch(courseTokens::contains);
    }

    private Set<String> faculties(List<PlanCurso> plans) {
        return plans.stream()
                .map(plan -> plan.getPlan().getCareer().getFaculty().getName())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> careers(List<PlanCurso> plans) {
        return plans.stream()
                .map(plan -> plan.getPlan().getCareer().getName())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> tokens(String value) {
        if (value == null || value.isBlank()) {
            return new LinkedHashSet<>();
        }
        String normalized = Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return java.util.Arrays.stream(normalized.split("[^a-z0-9ñ]+"))
                .filter(word -> word.length() >= 4 && !IGNORED_WORDS.contains(word))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private int order(String matchType) {
        return switch (matchType) {
            case "FACULTAD" -> 0;
            case "ESPECIALIDAD" -> 1;
            case "NINGUNA" -> 2;
            default -> 3;
        };
    }
}
