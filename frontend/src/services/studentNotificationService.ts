import api from './api';
import type { ApiResponse } from './healthService';

export interface StudentNotificationDto {
  id: number;
  type: string;
  title: string;
  message: string;
  link?: string | null;
  read: boolean;
  createdAt: string;
  readAt?: string | null;
}

export const studentNotificationService = {
  async getStudentNotifications(): Promise<ApiResponse<StudentNotificationDto[]>> {
    const response = await api.get<ApiResponse<StudentNotificationDto[]>>(
      '/v1/portal/student/notifications'
    );
    return response.data;
  },

  async markNotificationRead(notificationId: number): Promise<ApiResponse<StudentNotificationDto>> {
    const response = await api.put<ApiResponse<StudentNotificationDto>>(
      `/v1/portal/student/notifications/${notificationId}/read`
    );
    return response.data;
  },

  async markAllNotificationsRead(): Promise<ApiResponse<void>> {
    const response = await api.put<ApiResponse<void>>(
      '/v1/portal/student/notifications/read-all'
    );
    return response.data;
  },
};
