import api from './api';
import type { ApiResponse } from './healthService';

export interface StudentRequestDto {
  id: number;
  studentId: number;
  studentCode: string;
  studentName: string;
  sectionId?: number | null;
  periodCode?: string | null;
  courseCode?: string | null;
  courseName?: string | null;
  sectionCode?: string | null;
  targetSectionId?: number | null;
  targetSectionCode?: string | null;
  targetCourseCode?: string | null;
  type: string;
  reason: string;
  status: string;
  response?: string | null;
  resolvedBy?: string | null;
  resolvedAt?: string | null;
  createdAt: string;
}

export interface RequestPayload {
  type: string;
  sectionId?: number | null;
  reason: string;
}

export const requestService = {
  async getStudentRequests(): Promise<ApiResponse<StudentRequestDto[]>> {
    const response = await api.get<ApiResponse<StudentRequestDto[]>>('/v1/portal/student/requests');
    return response.data;
  },

  async createStudentRequest(payload: RequestPayload): Promise<ApiResponse<StudentRequestDto>> {
    const response = await api.post<ApiResponse<StudentRequestDto>>('/v1/portal/student/requests', payload);
    return response.data;
  },

  async cancelStudentRequest(requestId: number): Promise<ApiResponse<StudentRequestDto>> {
    const response = await api.put<ApiResponse<StudentRequestDto>>(
      `/v1/portal/student/requests/${requestId}/cancel`
    );
    return response.data;
  },

  async getAllRequests(status?: string): Promise<ApiResponse<StudentRequestDto[]>> {
    const response = await api.get<ApiResponse<StudentRequestDto[]>>('/v1/requests', {
      params: status && status !== 'ALL' ? { status } : undefined,
    });
    return response.data;
  },

  async resolveRequest(
    requestId: number,
    status: 'APROBADA' | 'RECHAZADA',
    responseText?: string,
    targetSectionId?: number | null
  ): Promise<ApiResponse<StudentRequestDto>> {
    const payload: {
      status: 'APROBADA' | 'RECHAZADA';
      response?: string;
      targetSectionId?: number;
    } = {
      status,
      response: responseText,
    };
    if (targetSectionId !== undefined && targetSectionId !== null) {
      payload.targetSectionId = targetSectionId;
    }
    const response = await api.put<ApiResponse<StudentRequestDto>>(
      `/v1/requests/${requestId}`,
      payload
    );
    return response.data;
  },
};
