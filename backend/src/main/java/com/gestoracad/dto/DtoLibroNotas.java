package com.gestoracad.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Libro de notas consolidado de una sección: evaluaciones, matriz de calificaciones
 * y promedio/estado por estudiante.
 */
public class DtoLibroNotas {

    private Long sectionId;
    private String periodCode;
    private String courseCode;
    private String courseName;
    private String sectionCode;
    private String schedule;
    private String actaStatus;
    private LocalDateTime closedAt;
    private String closedBy;
    private BigDecimal minimumGrade;
    private BigDecimal totalWeight;
    private boolean weightsComplete;
    private boolean editable;
    private int studentCount;
    private int evaluationCount = 0;
    private List<EvaluacionLibro> evaluations = new ArrayList<>();
    private List<FilaLibro> students = new ArrayList<>();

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
    public String getSchedule() { return schedule; }
    public void setSchedule(String schedule) { this.schedule = schedule; }
    public String getActaStatus() { return actaStatus; }
    public void setActaStatus(String actaStatus) { this.actaStatus = actaStatus; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
    public BigDecimal getMinimumGrade() { return minimumGrade; }
    public void setMinimumGrade(BigDecimal minimumGrade) { this.minimumGrade = minimumGrade; }
    public BigDecimal getTotalWeight() { return totalWeight; }
    public void setTotalWeight(BigDecimal totalWeight) { this.totalWeight = totalWeight; }
    public boolean isWeightsComplete() { return weightsComplete; }
    public void setWeightsComplete(boolean weightsComplete) { this.weightsComplete = weightsComplete; }
    public boolean isEditable() { return editable; }
    public void setEditable(boolean editable) { this.editable = editable; }
    public int getStudentCount() { return studentCount; }
    public void setStudentCount(int studentCount) { this.studentCount = studentCount; }
    public int getEvaluationCount() { return evaluationCount; }
    public void setEvaluationCount(int evaluationCount) { this.evaluationCount = evaluationCount; }
    public List<EvaluacionLibro> getEvaluations() { return evaluations; }
    public void setEvaluations(List<EvaluacionLibro> evaluations) { this.evaluations = evaluations; }
    public List<FilaLibro> getStudents() { return students; }
    public void setStudents(List<FilaLibro> students) { this.students = students; }

    public static class EvaluacionLibro {
        private Long id;
        private String name;
        private String type;
        private BigDecimal weight;
        private BigDecimal maxScore;
        private LocalDate date;
        private boolean published;
        private int gradedCount;
        private int pendingCount;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public BigDecimal getWeight() { return weight; }
        public void setWeight(BigDecimal weight) { this.weight = weight; }
        public BigDecimal getMaxScore() { return maxScore; }
        public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }
        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public boolean isPublished() { return published; }
        public void setPublished(boolean published) { this.published = published; }
        public int getGradedCount() { return gradedCount; }
        public void setGradedCount(int gradedCount) { this.gradedCount = gradedCount; }
        public int getPendingCount() { return pendingCount; }
        public void setPendingCount(int pendingCount) { this.pendingCount = pendingCount; }
    }

    public static class FilaLibro {
        private Long studentId;
        private String studentCode;
        private String studentName;
        private BigDecimal average;
        private Boolean approved;
        private int gradedCount;
        private int pendingCount;
        private boolean complete;
        private boolean hasGrades;
        private List<CeldaNota> grades = new ArrayList<>();

        public Long getStudentId() { return studentId; }
        public void setStudentId(Long studentId) { this.studentId = studentId; }
        public String getStudentCode() { return studentCode; }
        public void setStudentCode(String studentCode) { this.studentCode = studentCode; }
        public String getStudentName() { return studentName; }
        public void setStudentName(String studentName) { this.studentName = studentName; }
        public BigDecimal getAverage() { return average; }
        public void setAverage(BigDecimal average) { this.average = average; }
        public Boolean getApproved() { return approved; }
        public void setApproved(Boolean approved) { this.approved = approved; }
        public int getGradedCount() { return gradedCount; }
        public void setGradedCount(int gradedCount) { this.gradedCount = gradedCount; }
        public int getPendingCount() { return pendingCount; }
        public void setPendingCount(int pendingCount) { this.pendingCount = pendingCount; }
        public boolean isComplete() { return complete; }
        public void setComplete(boolean complete) { this.complete = complete; }
        public boolean isHasGrades() { return hasGrades; }
        public void setHasGrades(boolean hasGrades) { this.hasGrades = hasGrades; }
        public List<CeldaNota> getGrades() { return grades; }
        public void setGrades(List<CeldaNota> grades) { this.grades = grades; }
    }

    public static class CeldaNota {
        private Long evaluationId;
        private BigDecimal score;
        private String observation;
        private boolean graded;

        public Long getEvaluationId() { return evaluationId; }
        public void setEvaluationId(Long evaluationId) { this.evaluationId = evaluationId; }
        public BigDecimal getScore() { return score; }
        public void setScore(BigDecimal score) { this.score = score; }
        public String getObservation() { return observation; }
        public void setObservation(String observation) { this.observation = observation; }
        public boolean isGraded() { return graded; }
        public void setGraded(boolean graded) { this.graded = graded; }
    }
}
