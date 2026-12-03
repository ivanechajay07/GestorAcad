package com.gestoracad.dto;

/**
 * Docente con su nivel de afinidad respecto al curso consultado.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoDocenteElegible {

    private Long id;
    private String code;
    private String fullName;
    private String facultyName;
    private String mainSpecialty;
    /** FACULTAD, ESPECIALIDAD, NINGUNA o SIN_MALLA. */
    private String matchType;
    private boolean specialtyMatched;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getFacultyName() { return facultyName; }
    public void setFacultyName(String facultyName) { this.facultyName = facultyName; }
    public String getMainSpecialty() { return mainSpecialty; }
    public void setMainSpecialty(String mainSpecialty) { this.mainSpecialty = mainSpecialty; }
    public String getMatchType() { return matchType; }
    public void setMatchType(String matchType) { this.matchType = matchType; }
    public boolean isSpecialtyMatched() { return specialtyMatched; }
    public void setSpecialtyMatched(boolean specialtyMatched) { this.specialtyMatched = specialtyMatched; }
}
