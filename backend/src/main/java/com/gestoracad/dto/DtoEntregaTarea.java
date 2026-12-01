package com.gestoracad.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entrega de una tarea.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoEntregaTarea {

    private Long id;
    private Long taskId;
    private String taskTitle;
    private LocalDateTime taskDueDate;
    private BigDecimal taskMaxScore;
    private Long sectionId;
    private String courseCode;
    private String courseName;
    private String sectionCode;
    private Long studentId;
    private String studentCode;
    private String studentName;
    private String content;
    private String link;
    private LocalDateTime submittedAt;
    private boolean late;
    private BigDecimal score;
    private String feedback;
    private String gradedBy;
    private LocalDateTime gradedAt;
    private String attachmentName;
    private Long attachmentSize;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }
    public LocalDateTime getTaskDueDate() { return taskDueDate; }
    public void setTaskDueDate(LocalDateTime taskDueDate) { this.taskDueDate = taskDueDate; }
    public BigDecimal getTaskMaxScore() { return taskMaxScore; }
    public void setTaskMaxScore(BigDecimal taskMaxScore) { this.taskMaxScore = taskMaxScore; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String courseCode) { this.courseCode = courseCode; }
    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }
    public String getSectionCode() { return sectionCode; }
    public void setSectionCode(String sectionCode) { this.sectionCode = sectionCode; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public String getStudentCode() { return studentCode; }
    public void setStudentCode(String studentCode) { this.studentCode = studentCode; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public boolean isLate() { return late; }
    public void setLate(boolean late) { this.late = late; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public String getFeedback() { return feedback; }
    public void setFeedback(String feedback) { this.feedback = feedback; }
    public String getGradedBy() { return gradedBy; }
    public void setGradedBy(String gradedBy) { this.gradedBy = gradedBy; }
    public LocalDateTime getGradedAt() { return gradedAt; }
    public void setGradedAt(LocalDateTime gradedAt) { this.gradedAt = gradedAt; }
    public String getAttachmentName() { return attachmentName; }
    public void setAttachmentName(String attachmentName) { this.attachmentName = attachmentName; }
    public Long getAttachmentSize() { return attachmentSize; }
    public void setAttachmentSize(Long attachmentSize) { this.attachmentSize = attachmentSize; }
}
