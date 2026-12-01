import api from './api';
import type { ApiResponse } from './healthService';
import { API_BASE_URL } from './api';
import { tokenStorage } from './tokenStorage';
import { parseSseBuffer } from '../utils/sse';

export interface ConversationMessageDto {
  sectionId: number;
  periodCode?: string | null;
  courseCode: string;
  courseName: string;
  sectionCode: string;
  teacherId: number;
  teacherName: string;
  studentId: number;
  studentCode: string;
  studentName: string;
  lastMessage?: string | null;
  lastMessageAt?: string | null;
  unreadCount: number;
}

export interface DirectMessageDto {
  id: number;
  sectionId: number;
  studentId: number;
  studentCode: string;
  studentName: string;
  teacherId: number;
  teacherName: string;
  senderRole: 'DOCENTE' | 'ESTUDIANTE';
  content: string;
  read: boolean;
  readAt?: string | null;
  attachmentName?: string | null;
  attachmentType?: string | null;
  attachmentSize?: number | null;
  hasAttachment: boolean;
  createdAt: string;
}

export interface ReadReceiptDto {
  sectionId: number;
  teacherId: number;
  studentId: number;
  readerRole: 'DOCENTE' | 'ESTUDIANTE';
  readAt: string;
}

export const messagingService = {
  async getTeacherConversations(sectionId: number): Promise<ApiResponse<ConversationMessageDto[]>> {
    const response = await api.get<ApiResponse<ConversationMessageDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/messages`
    );
    return response.data;
  },

  async getTeacherConversation(sectionId: number, studentId: number): Promise<ApiResponse<DirectMessageDto[]>> {
    const response = await api.get<ApiResponse<DirectMessageDto[]>>(
      `/v1/portal/teacher/sections/${sectionId}/messages/${studentId}`
    );
    return response.data;
  },

  async sendTeacherMessage(
    sectionId: number,
    studentId: number,
    content: string
  ): Promise<ApiResponse<DirectMessageDto>> {
    const response = await api.post<ApiResponse<DirectMessageDto>>(
      `/v1/portal/teacher/sections/${sectionId}/messages/${studentId}`,
      { content }
    );
    return response.data;
  },

  async sendTeacherAttachment(
    sectionId: number,
    studentId: number,
    content: string,
    file: File
  ): Promise<ApiResponse<DirectMessageDto>> {
    const form = new FormData();
    form.append('content', content);
    form.append('file', file);
    const response = await api.post<ApiResponse<DirectMessageDto>>(
      `/v1/portal/teacher/sections/${sectionId}/messages/${studentId}/attachment`,
      form
    );
    return response.data;
  },

  async broadcastTeacherMessage(
    sectionId: number,
    content: string,
    file?: File | null
  ): Promise<ApiResponse<number>> {
    const form = new FormData();
    form.append('content', content);
    if (file) form.append('file', file);
    const response = await api.post<ApiResponse<number>>(
      `/v1/portal/teacher/sections/${sectionId}/messages/broadcast`,
      form
    );
    return response.data;
  },

  async getStudentConversations(): Promise<ApiResponse<ConversationMessageDto[]>> {
    const response = await api.get<ApiResponse<ConversationMessageDto[]>>(
      '/v1/portal/student/messages'
    );
    return response.data;
  },

  async getStudentConversation(
    sectionId: number,
    teacherId: number
  ): Promise<ApiResponse<DirectMessageDto[]>> {
    const response = await api.get<ApiResponse<DirectMessageDto[]>>(
      `/v1/portal/student/messages/${sectionId}/${teacherId}`
    );
    return response.data;
  },

  async sendStudentMessage(
    sectionId: number,
    teacherId: number,
    content: string
  ): Promise<ApiResponse<DirectMessageDto>> {
    const response = await api.post<ApiResponse<DirectMessageDto>>(
      `/v1/portal/student/messages/${sectionId}/${teacherId}`,
      { content }
    );
    return response.data;
  },

  async sendStudentAttachment(
    sectionId: number,
    teacherId: number,
    content: string,
    file: File
  ): Promise<ApiResponse<DirectMessageDto>> {
    const form = new FormData();
    form.append('content', content);
    form.append('file', file);
    const response = await api.post<ApiResponse<DirectMessageDto>>(
      `/v1/portal/student/messages/${sectionId}/${teacherId}/attachment`,
      form
    );
    return response.data;
  },

  async streamMessages(
    onMessage: (message: DirectMessageDto) => void,
    onRead: (receipt: ReadReceiptDto) => void,
    signal: AbortSignal
  ): Promise<void> {
    const token = tokenStorage.getAccessToken();
    if (!token) throw new Error('No hay sesión activa');
    const response = await fetch(`${API_BASE_URL}/v1/portal/messages/stream`, {
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: 'text/event-stream',
      },
      signal,
    });
    if (!response.ok || !response.body) {
      throw new Error(`No se pudo abrir el canal de mensajes (${response.status})`);
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const parsed = parseSseBuffer(buffer);
      buffer = parsed.rest;
      for (const event of parsed.events) {
        let payload: unknown;
        try {
          payload = JSON.parse(event.data);
        } catch {
          continue;
        }
        if (payload && typeof payload === 'object' && 'readerRole' in payload) {
          onRead(payload as ReadReceiptDto);
        } else {
          onMessage(payload as DirectMessageDto);
        }
      }
    }
  },
};
