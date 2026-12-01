import api from './api';
import type { ApiResponse } from './healthService';

export interface TeacherRequestDto {
  id: number;
  type: 'CAMBIO_NOTA' | 'RECTIFICACION_ACTA' | 'CIERRE_ACTA' | 'REVISION_NOTA' | string;
  sectionId: number;
  periodCode: string;
  courseCode: string;
  courseName: string;
  sectionCode: string;
  teacherId: number;
  teacherName: string;
  evaluationId?: number | null;
  evaluationName?: string | null;
  studentId?: number | null;
  studentCode?: string | null;
  studentName?: string | null;
  oldScore?: number | null;
  newScore?: number | null;
  reason: string;
  status: 'PENDIENTE' | 'APROBADA' | 'RECHAZADA' | string;
  reviewedBy?: string | null;
  reviewedAt?: string | null;
  response?: string | null;
  createdAt: string;
}

export const approvalService = {
  async createGradeChange(
    evaluationId: number,
    studentId: number,
    payload: { newScore: number; reason: string }
  ): Promise<ApiResponse<TeacherRequestDto>> {
    const response = await api.post<ApiResponse<TeacherRequestDto>>(
      `/v1/portal/teacher/evaluations/${evaluationId}/students/${studentId}/change-requests`,
      payload
    );
    return response.data;
  },

  async createActaRectification(
    sectionId: number,
    payload: { reason: string }
  ): Promise<ApiResponse<TeacherRequestDto>> {
    const response = await api.post<ApiResponse<TeacherRequestDto>>(
      `/v1/portal/teacher/sections/${sectionId}/act-rectification-requests`,
      payload
    );
    return response.data;
  },

  async createActaClosureRequest(
    sectionId: number,
    payload: { reason: string }
  ): Promise<ApiResponse<TeacherRequestDto>> {
    const response = await api.post<ApiResponse<TeacherRequestDto>>(
      `/v1/portal/teacher/sections/${sectionId}/act-closure-requests`,
      payload
    );
    return response.data;
  },

  async createReviewRequest(
    evaluationId: number,
    payload: { reason: string }
  ): Promise<ApiResponse<TeacherRequestDto>> {
    const response = await api.post<ApiResponse<TeacherRequestDto>>(
      `/v1/portal/student/evaluations/${evaluationId}/review-requests`,
      payload
    );
    return response.data;
  },

  async getStudentReviewRequests(): Promise<ApiResponse<TeacherRequestDto[]>> {
    const response = await api.get<ApiResponse<TeacherRequestDto[]>>(
      '/v1/portal/student/review-requests'
    );
    return response.data;
  },

  async getSectionGradeReviews(sectionId: number): Promise<ApiResponse<TeacherRequestDto[]>> {
    const response = await api.get<ApiResponse<TeacherRequestDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/grade-reviews`
    );
    return response.data;
  },

  async resolveGradeReview(
    requestId: number,
    payload: { approve: boolean; newScore?: number; response?: string }
  ): Promise<ApiResponse<TeacherRequestDto>> {
    const response = await api.put<ApiResponse<TeacherRequestDto>>(
      `/v1/portal/teacher/grade-reviews/${requestId}`,
      payload
    );
    return response.data;
  },

  async getSectionRequests(sectionId: number): Promise<ApiResponse<TeacherRequestDto[]>> {
    const response = await api.get<ApiResponse<TeacherRequestDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/docente-requests`
    );
    return response.data;
  },

  async listRequests(): Promise<ApiResponse<TeacherRequestDto[]>> {
    const response = await api.get<ApiResponse<TeacherRequestDto[]>>('/v1/coordinator/requests');
    return response.data;
  },

  async resolveRequest(
    requestId: number,
    payload: { approve: boolean; response?: string }
  ): Promise<ApiResponse<TeacherRequestDto>> {
    const response = await api.put<ApiResponse<TeacherRequestDto>>(
      `/v1/coordinator/requests/${requestId}`,
      payload
    );
    return response.data;
  },
};
