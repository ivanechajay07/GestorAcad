package com.gestoracad.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Evaluación docente registrada.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoEvaluacionDocente {

    private Long id;
    private Long sectionId;
    private String periodCode;
    private String courseCode;
    private String courseName;
    private String sectionCode;
    private String teacherName;
    private int clarity;
    private int mastery;
    private int methodology;
    private int treatment;
    private int punctuality;
    private BigDecimal average;
    private String comment;
    private LocalDateTime evaluatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public String getPeriodCode() { return periodCode; }
    public void setPeriodCode(String periodCode) { this.periodCode = periodCode; }
    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String courseCode) { this.courseCode = courseCode; }
    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }
    public String getSectionCode() { return sectionCode; }
    public void setSectionCode(String sectionCode) { this.sectionCode = sectionCode; }
    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }
    public int getClarity() { return clarity; }
    public void setClarity(int clarity) { this.clarity = clarity; }
    public int getMastery() { return mastery; }
    public void setMastery(int mastery) { this.mastery = mastery; }
    public int getMethodology() { return methodology; }
    public void setMethodology(int methodology) { this.methodology = methodology; }
    public int getTreatment() { return treatment; }
    public void setTreatment(int treatment) { this.treatment = treatment; }
    public int getPunctuality() { return punctuality; }
    public void setPunctuality(int punctuality) { this.punctuality = punctuality; }
    public BigDecimal getAverage() { return average; }
    public void setAverage(BigDecimal average) { this.average = average; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public LocalDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(LocalDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}
