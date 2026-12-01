import api from './api';
import type { ApiResponse } from './healthService';
import type { ActaDto, AttendanceDto, EvaluationDto, GradeDto } from './evaluationService';

const multipart = (data: unknown, file?: File | null): FormData => {
  const form = new FormData();
  form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
  if (file) form.append('file', file);
  return form;
};

export interface PortalAttendanceDto {
  id?: number;
  date: string;
  status: string;
  observation?: string | null;
  justificationId?: number | null;
  justificationStatus?: string | null;
  justificationReason?: string | null;
  justificationResponse?: string | null;
  justificationAttachmentName?: string | null;
  justificationAttachmentSize?: number | null;
  canJustify?: boolean;
}

export interface TeacherJustificationDto {
  id: number;
  attendanceId: number;
  sectionId: number;
  studentId: number;
  studentCode: string;
  studentName: string;
  date: string;
  attendanceStatus: string;
  reason: string;
  status: string;
  response?: string | null;
  resolvedBy?: string | null;
  resolvedAt?: string | null;
  createdAt?: string | null;
  attachmentName?: string | null;
  attachmentSize?: number | null;
}

export interface PortalAnnouncementDto {
  id: number;
  sectionId: number;
  periodCode?: string | null;
  courseCode?: string | null;
  courseName?: string | null;
  sectionCode?: string | null;
  title: string;
  message: string;
  type: string;
  publishedBy: string;
  publishedAt: string;
  read: boolean;
  readAt?: string | null;
  readCount: number;
  recipients: number;
}

export interface AnnouncementPayload {
  title: string;
  message: string;
  type: string;
}

export interface PortalMaterialDto {
  id: number;
  sectionId: number;
  periodCode?: string | null;
  courseCode?: string | null;
  courseName?: string | null;
  sectionCode?: string | null;
  title: string;
  description?: string | null;
  link?: string | null;
  publishedBy: string;
  publishedAt: string;
  attachmentName?: string | null;
  attachmentSize?: number | null;
}

export interface PortalSubmissionDto {
  id: number;
  taskId: number;
  taskTitle?: string | null;
  taskDueDate?: string | null;
  taskMaxScore?: number | null;
  sectionId?: number | null;
  courseCode?: string | null;
  courseName?: string | null;
  sectionCode?: string | null;
  studentId: number;
  studentCode: string;
  studentName: string;
  content?: string | null;
  link?: string | null;
  submittedAt: string;
  late: boolean;
  score?: number | null;
  feedback?: string | null;
  gradedBy?: string | null;
  gradedAt?: string | null;
  attachmentName?: string | null;
  attachmentSize?: number | null;
}

export interface PortalTaskDto {
  id: number;
  sectionId: number;
  periodCode?: string | null;
  courseCode?: string | null;
  courseName?: string | null;
  sectionCode?: string | null;
  title: string;
  instructions: string;
  dueDate: string;
  maxScore: number;
  publishedBy: string;
  publishedAt: string;
  submissionCount: number;
  submission?: PortalSubmissionDto | null;
}

export interface PortalCourseworkDto {
  materials: PortalMaterialDto[];
  tasks: PortalTaskDto[];
}

export interface MaterialPayload {
  title: string;
  description?: string;
  link?: string;
}

export interface TaskPayload {
  title: string;
  instructions: string;
  dueDate: string;
  maxScore: number;
}

export interface SubmissionPayload {
  content?: string;
  link?: string;
}

export interface GradeSubmissionPayload {
  score: number;
  feedback?: string;
}

export interface TeacherEvaluationDto {
  id: number;
  sectionId: number;
  periodCode?: string | null;
  courseCode?: string | null;
  courseName?: string | null;
  sectionCode?: string | null;
  teacherName?: string | null;
  clarity: number;
  mastery: number;
  methodology: number;
  treatment: number;
  punctuality: number;
  average: number;
  comment?: string | null;
  evaluatedAt: string;
}

export interface TeacherEvaluationPayload {
  clarity: number;
  mastery: number;
  methodology: number;
  treatment: number;
  punctuality: number;
  comment?: string;
}

export interface StudentPaymentDto {
  id: number;
  periodCode?: string | null;
  concept: string;
  amount: number;
  dueDate: string;
  status: string;
  paidAt?: string | null;
  method?: string | null;
  reference?: string | null;
  overdue: boolean;
}

export interface StudentAccountDto {
  totalPaid: number;
  totalPending: number;
  overdueCount: number;
  nextDueDate?: string | null;
  nextConcept?: string | null;
  payments: StudentPaymentDto[];
}

export interface PortalGradeDto {
  evaluationId?: number;
  evaluationName: string;
  type: string;
  weight: number;
  score: number | null;
  maxScore: number;
  date?: string | null;
  observation?: string | null;
}

export interface PortalScheduleBlockDto {
  day: string;
  startTime: string;
  endTime: string;
  classroom?: string | null;
}

export interface PortalPlanCourseDto {
  courseCode: string;
  courseName: string;
  cycle: number;
  credits: number;
  mandatory: boolean;
  status: 'APROBADO' | 'EN_CURSO' | 'PENDIENTE';
}

export interface PortalPlanDto {
  code: string;
  name: string;
  totalCredits: number;
  approvedCredits: number;
  progressPercent: number;
  courses: PortalPlanCourseDto[];
}

export interface PortalCourseDto {
  periodCode: string;
  courseCode: string;
  courseName: string;
  sectionCode: string;
  sectionId: number;
  teacherName?: string | null;
  schedule?: string | null;
  classroom?: string | null;
  scheduleBlocks?: PortalScheduleBlockDto[];
  enrollmentDate?: string | null;
  credits: number;
  status: string;
  actaStatus: string;
  average: number | null;
  approved: boolean | null;
  present: number;
  absent: number;
  late: number;
  grades: PortalGradeDto[];
}

export interface StudentPortalDto {
  code: string;
  firstName: string;
  lastName: string;
  career?: string;
  faculty?: string;
  currentCycle: number;
  approvedCredits: number;
  weightedAverage: number;
  condition: string;
  minimumGrade?: number | null;
  periodCode?: string | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  enrollmentStart?: string | null;
  enrollmentEnd?: string | null;
  plan?: PortalPlanDto | null;
  courses: PortalCourseDto[];
}

export interface TeacherSectionDto {
  id: number;
  periodCode: string;
  courseCode: string;
  courseName: string;
  sectionCode: string;
  students: number;
  evaluations: number;
  actaStatus: string;
  schedule?: string;
  classroom?: string;
  pendingSubmissions?: number;
  pendingJustifications?: number;
}

export interface TeacherPortalDto {
  code: string;
  name: string;
  faculty?: string;
  sections: TeacherSectionDto[];
}

export interface TeacherReportHistoryDto {
  id: number;
  username: string;
  action?: string | null;
  module: string;
  description: string;
  timestamp: string;
  entityName?: string | null;
}

export interface TeacherSectionDetailDto {
  id: number;
  periodCode: string;
  courseCode: string;
  courseName: string;
  sectionCode: string;
  schedule?: string;
  students: { id: number; code: string; name: string; email?: string | null; phone?: string | null }[];
}

export interface ActaPreviewStudentDto {
  studentId: number;
  studentCode: string;
  studentName: string;
  average: number | null;
  approved: boolean | null;
  credits: number;
  gradedCount: number;
}

export interface ActaPreviewDto {
  sectionId: number;
  periodCode: string;
  courseCode: string;
  courseName: string;
  sectionCode: string;
  minimumGrade: number;
  totalWeight: number;
  complete: boolean;
  students: ActaPreviewStudentDto[];
}

export interface EvaluationPayload {
  name: string;
  type: string;
  weight: number;
  date?: string | null;
  maxScore: number;
}

export interface GradebookEvaluationDto {
  id: number;
  name: string;
  type: string;
  weight: number;
  maxScore: number;
  date?: string | null;
  published: boolean;
  gradedCount: number;
  pendingCount: number;
}

export interface GradebookCellDto {
  evaluationId: number;
  score: number | null;
  observation?: string | null;
  graded: boolean;
}

export interface GradebookStudentDto {
  studentId: number;
  studentCode: string;
  studentName: string;
  average: number | null;
  approved: boolean | null;
  gradedCount: number;
  pendingCount: number;
  complete: boolean;
  hasGrades: boolean;
  grades: GradebookCellDto[];
}

export interface GradebookDto {
  sectionId: number;
  periodCode: string;
  courseCode: string;
  courseName: string;
  sectionCode: string;
  schedule?: string | null;
  actaStatus: string;
  closedAt?: string | null;
  closedBy?: string | null;
  minimumGrade: number;
  totalWeight: number;
  weightsComplete: boolean;
  editable: boolean;
  studentCount: number;
  evaluationCount: number;
  evaluations: GradebookEvaluationDto[];
  students: GradebookStudentDto[];
}

export interface GradebookChangeDto {
  evaluationId: number;
  studentId: number;
  score: number | null;
  observation?: string | null;
}

export interface GradebookSavedDto {
  created: number;
  updated: number;
  cleared: number;
  reactivated: number;
  unchanged: number;
  savedAt: string;
  gradebook: GradebookDto;
}

export const portalService = {
  async getStudentSummary(): Promise<ApiResponse<StudentPortalDto>> {
    const response = await api.get<ApiResponse<StudentPortalDto>>('/v1/portal/student/summary');
    return response.data;
  },

  async getStudentHistory(): Promise<ApiResponse<PortalCourseDto[]>> {
    const response = await api.get<ApiResponse<PortalCourseDto[]>>('/v1/portal/student/history');
    return response.data;
  },

  async getStudentAttendance(sectionId: number): Promise<ApiResponse<PortalAttendanceDto[]>> {
    const response = await api.get<ApiResponse<PortalAttendanceDto[]>>(
      `/v1/portal/student/sections/${sectionId}/attendance`
    );
    return response.data;
  },

  async requestAttendanceJustification(
    attendanceId: number,
    reason: string,
    file?: File | null
  ): Promise<ApiResponse<TeacherJustificationDto>> {
    const response = await api.post<ApiResponse<TeacherJustificationDto>>(
      `/v1/portal/student/attendance/${attendanceId}/justification`,
      multipart({ reason }, file)
    );
    return response.data;
  },

  async getStudentAnnouncements(): Promise<ApiResponse<PortalAnnouncementDto[]>> {
    const response = await api.get<ApiResponse<PortalAnnouncementDto[]>>('/v1/portal/student/announcements');
    return response.data;
  },

  async markStudentAnnouncementRead(announcementId: number): Promise<ApiResponse<PortalAnnouncementDto>> {
    const response = await api.put<ApiResponse<PortalAnnouncementDto>>(
      `/v1/portal/student/announcements/${announcementId}/read`
    );
    return response.data;
  },

  async getStudentCoursework(): Promise<ApiResponse<PortalCourseworkDto>> {
    const response = await api.get<ApiResponse<PortalCourseworkDto>>('/v1/portal/student/coursework');
    return response.data;
  },

  async getStudentPayments(): Promise<ApiResponse<StudentAccountDto>> {
    const response = await api.get<ApiResponse<StudentAccountDto>>('/v1/portal/student/payments');
    return response.data;
  },

  async getStudentTeacherEvaluations(): Promise<ApiResponse<TeacherEvaluationDto[]>> {
    const response = await api.get<ApiResponse<TeacherEvaluationDto[]>>(
      '/v1/portal/student/teacher-evaluations'
    );
    return response.data;
  },

  async saveStudentTeacherEvaluation(
    sectionId: number,
    payload: TeacherEvaluationPayload
  ): Promise<ApiResponse<TeacherEvaluationDto>> {
    const response = await api.post<ApiResponse<TeacherEvaluationDto>>(
      `/v1/portal/student/sections/${sectionId}/teacher-evaluation`,
      payload
    );
    return response.data;
  },

  async getTeacherSectionEvaluations(sectionId: number): Promise<ApiResponse<TeacherEvaluationDto[]>> {
    const response = await api.get<ApiResponse<TeacherEvaluationDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/teacher-evaluations`
    );
    return response.data;
  },

  async submitStudentTask(
    taskId: number,
    payload: SubmissionPayload,
    file?: File | null
  ): Promise<ApiResponse<PortalSubmissionDto>> {
    const response = await api.post<ApiResponse<PortalSubmissionDto>>(
      `/v1/portal/student/tasks/${taskId}/submission`,
      multipart(payload, file)
    );
    return response.data;
  },

  async getTeacherSummary(): Promise<ApiResponse<TeacherPortalDto>> {
    const response = await api.get<ApiResponse<TeacherPortalDto>>('/v1/portal/teacher/summary');
    return response.data;
  },

  async getTeacherSection(id: number): Promise<ApiResponse<TeacherSectionDetailDto>> {
    const response = await api.get<ApiResponse<TeacherSectionDetailDto>>(`/v1/portal/teacher/sections/${id}`);
    return response.data;
  },

  async getTeacherActaPreview(sectionId: number): Promise<ApiResponse<ActaPreviewDto>> {
    const response = await api.get<ApiResponse<ActaPreviewDto>>(
      `/v1/portal/teacher/sections/${sectionId}/acta/preview`
    );
    return response.data;
  },

  async getTeacherHistory(sectionId: number): Promise<ApiResponse<TeacherReportHistoryDto[]>> {
    const response = await api.get<ApiResponse<TeacherReportHistoryDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/history`
    );
    return response.data;
  },

  async getTeacherEvaluations(sectionId: number): Promise<ApiResponse<EvaluationDto[]>> {
    const response = await api.get<ApiResponse<EvaluationDto[]>>(`/v1/portal/teacher/sections/${sectionId}/evaluations`);
    return response.data;
  },

  async publishTeacherEvaluation(
    evaluationId: number,
    published: boolean
  ): Promise<ApiResponse<void>> {
    const response = await api.put<ApiResponse<void>>(
      `/v1/portal/teacher/evaluations/${evaluationId}/publish?published=${published}`
    );
    return response.data;
  },

  async createTeacherEvaluation(sectionId: number, payload: EvaluationPayload): Promise<ApiResponse<EvaluationDto>> {
    const response = await api.post<ApiResponse<EvaluationDto>>(
      `/v1/portal/teacher/sections/${sectionId}/evaluations`,
      payload
    );
    return response.data;
  },

  async updateTeacherEvaluation(evaluationId: number, payload: EvaluationPayload): Promise<ApiResponse<EvaluationDto>> {
    const response = await api.put<ApiResponse<EvaluationDto>>(
      `/v1/portal/teacher/evaluations/${evaluationId}`,
      payload
    );
    return response.data;
  },

  async deleteTeacherEvaluation(evaluationId: number): Promise<ApiResponse<void>> {
    const response = await api.delete<ApiResponse<void>>(
      `/v1/portal/teacher/evaluations/${evaluationId}`
    );
    return response.data;
  },

  async getTeacherAttendanceHistory(sectionId: number): Promise<ApiResponse<AttendanceDto[]>> {
    const response = await api.get<ApiResponse<AttendanceDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/attendance/history`
    );
    return response.data;
  },

  async getTeacherJustifications(sectionId: number): Promise<ApiResponse<TeacherJustificationDto[]>> {
    const response = await api.get<ApiResponse<TeacherJustificationDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/justifications`
    );
    return response.data;
  },

  async resolveTeacherJustification(
    justificationId: number,
    status: 'APROBADA' | 'RECHAZADA',
    response?: string
  ): Promise<ApiResponse<TeacherJustificationDto>> {
    const result = await api.put<ApiResponse<TeacherJustificationDto>>(
      `/v1/portal/teacher/justifications/${justificationId}`,
      { status, response }
    );
    return result.data;
  },

  async getTeacherAnnouncements(sectionId: number): Promise<ApiResponse<PortalAnnouncementDto[]>> {
    const response = await api.get<ApiResponse<PortalAnnouncementDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/announcements`
    );
    return response.data;
  },

  async createTeacherAnnouncement(
    sectionId: number,
    payload: AnnouncementPayload
  ): Promise<ApiResponse<PortalAnnouncementDto>> {
    const response = await api.post<ApiResponse<PortalAnnouncementDto>>(
      `/v1/portal/teacher/sections/${sectionId}/announcements`,
      payload
    );
    return response.data;
  },

  async updateTeacherAnnouncement(
    announcementId: number,
    payload: AnnouncementPayload
  ): Promise<ApiResponse<PortalAnnouncementDto>> {
    const response = await api.put<ApiResponse<PortalAnnouncementDto>>(
      `/v1/portal/teacher/announcements/${announcementId}`,
      payload
    );
    return response.data;
  },

  async deleteTeacherAnnouncement(announcementId: number): Promise<ApiResponse<void>> {
    const response = await api.delete<ApiResponse<void>>(
      `/v1/portal/teacher/announcements/${announcementId}`
    );
    return response.data;
  },

  async getTeacherMaterials(sectionId: number): Promise<ApiResponse<PortalMaterialDto[]>> {
    const response = await api.get<ApiResponse<PortalMaterialDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/materials`
    );
    return response.data;
  },

  async createTeacherMaterial(
    sectionId: number,
    payload: MaterialPayload,
    file?: File | null
  ): Promise<ApiResponse<PortalMaterialDto>> {
    const response = await api.post<ApiResponse<PortalMaterialDto>>(
      `/v1/portal/teacher/sections/${sectionId}/materials`,
      multipart(payload, file)
    );
    return response.data;
  },

  async updateTeacherMaterial(
    materialId: number,
    payload: MaterialPayload
  ): Promise<ApiResponse<PortalMaterialDto>> {
    const response = await api.put<ApiResponse<PortalMaterialDto>>(
      `/v1/portal/teacher/materials/${materialId}`,
      payload
    );
    return response.data;
  },

  async deleteTeacherMaterial(materialId: number): Promise<ApiResponse<void>> {
    const response = await api.delete<ApiResponse<void>>(
      `/v1/portal/teacher/materials/${materialId}`
    );
    return response.data;
  },

  async getTeacherTasks(sectionId: number): Promise<ApiResponse<PortalTaskDto[]>> {
    const response = await api.get<ApiResponse<PortalTaskDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/tasks`
    );
    return response.data;
  },

  async createTeacherTask(
    sectionId: number,
    payload: TaskPayload
  ): Promise<ApiResponse<PortalTaskDto>> {
    const response = await api.post<ApiResponse<PortalTaskDto>>(
      `/v1/portal/teacher/sections/${sectionId}/tasks`,
      payload
    );
    return response.data;
  },

  async updateTeacherTask(
    taskId: number,
    payload: TaskPayload
  ): Promise<ApiResponse<PortalTaskDto>> {
    const response = await api.put<ApiResponse<PortalTaskDto>>(
      `/v1/portal/teacher/tasks/${taskId}`,
      payload
    );
    return response.data;
  },

  async deleteTeacherTask(taskId: number): Promise<ApiResponse<void>> {
    const response = await api.delete<ApiResponse<void>>(
      `/v1/portal/teacher/tasks/${taskId}`
    );
    return response.data;
  },

  async getTeacherTaskSubmissions(taskId: number): Promise<ApiResponse<PortalSubmissionDto[]>> {
    const response = await api.get<ApiResponse<PortalSubmissionDto[]>>(
      `/v1/portal/teacher/tasks/${taskId}/submissions`
    );
    return response.data;
  },

  async gradeTeacherSubmission(
    submissionId: number,
    payload: GradeSubmissionPayload
  ): Promise<ApiResponse<PortalSubmissionDto>> {
    const response = await api.put<ApiResponse<PortalSubmissionDto>>(
      `/v1/portal/teacher/submissions/${submissionId}`,
      payload
    );
    return response.data;
  },

  async getTeacherGrades(evaluationId: number): Promise<ApiResponse<GradeDto[]>> {
    const response = await api.get<ApiResponse<GradeDto[]>>(`/v1/portal/teacher/evaluations/${evaluationId}/grades`);
    return response.data;
  },

  async saveTeacherGrades(evaluationId: number, grades: GradeDto[]): Promise<ApiResponse<void>> {
    const response = await api.put<ApiResponse<void>>(`/v1/portal/teacher/evaluations/${evaluationId}/grades`, grades);
    return response.data;
  },

  async getTeacherGradebook(sectionId: number): Promise<ApiResponse<GradebookDto>> {
    const response = await api.get<ApiResponse<GradebookDto>>(
      `/v1/portal/teacher/sections/${sectionId}/gradebook`
    );
    return response.data;
  },

  async saveTeacherGradebook(
    sectionId: number,
    changes: GradebookChangeDto[]
  ): Promise<ApiResponse<GradebookSavedDto>> {
    const response = await api.put<ApiResponse<GradebookSavedDto>>(
      `/v1/portal/teacher/sections/${sectionId}/gradebook`,
      { changes }
    );
    return response.data;
  },

  async getTeacherAttendance(sectionId: number, date: string): Promise<ApiResponse<AttendanceDto[]>> {
    const response = await api.get<ApiResponse<AttendanceDto[]>>(`/v1/portal/teacher/sections/${sectionId}/attendance`, {
      params: { date },
    });
    return response.data;
  },

  async saveTeacherAttendance(sectionId: number, date: string, attendance: AttendanceDto[]): Promise<ApiResponse<void>> {
    const response = await api.put<ApiResponse<void>>(`/v1/portal/teacher/sections/${sectionId}/attendance`, attendance, {
      params: { date },
    });
    return response.data;
  },

  async getTeacherActa(sectionId: number): Promise<ApiResponse<ActaDto>> {
    const response = await api.get<ApiResponse<ActaDto>>(`/v1/portal/teacher/sections/${sectionId}/act`);
    return response.data;
  },
};
