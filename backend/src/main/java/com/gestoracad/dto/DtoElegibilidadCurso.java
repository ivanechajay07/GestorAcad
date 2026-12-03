package com.gestoracad.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Afinidad entre un curso y el claustro: facultades/carreras de la malla y
 * docentes ordenados por coincidencia académica.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoElegibilidadCurso {

    private Long courseId;
    private String courseCode;
    private String courseName;
    private String courseType;
    private boolean hasCurriculum;
    private final List<String> faculties = new ArrayList<>();
    private final List<String> careers = new ArrayList<>();
    private final List<DtoDocenteElegible> teachers = new ArrayList<>();

    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String courseCode) { this.courseCode = courseCode; }
    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }
    public String getCourseType() { return courseType; }
    public void setCourseType(String courseType) { this.courseType = courseType; }
    public boolean isHasCurriculum() { return hasCurriculum; }
    public void setHasCurriculum(boolean hasCurriculum) { this.hasCurriculum = hasCurriculum; }
    public List<String> getFaculties() { return faculties; }
    public List<String> getCareers() { return careers; }
    public List<DtoDocenteElegible> getTeachers() { return teachers; }
}
