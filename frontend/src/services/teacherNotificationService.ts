import api from './api';
import type { ApiResponse } from './healthService';
import type { StudentNotificationDto } from './studentNotificationService';

export type TeacherNotificationDto = StudentNotificationDto;

const BASE = '/v1/portal/teacher/notifications';

export const teacherNotificationService = {
  async getTeacherNotifications(): Promise<ApiResponse<TeacherNotificationDto[]>> {
    const response = await api.get<ApiResponse<TeacherNotificationDto[]>>(BASE);
    return response.data;
  },

  async markNotificationRead(notificationId: number): Promise<ApiResponse<TeacherNotificationDto>> {
    const response = await api.put<ApiResponse<TeacherNotificationDto>>(`${BASE}/${notificationId}/read`);
    return response.data;
  },

  async markAllNotificationsRead(): Promise<ApiResponse<void>> {
    const response = await api.put<ApiResponse<void>>(`${BASE}/read-all`);
    return response.data;
  },
};
