import api from './api';
import type { ApiResponse } from './healthService';

export interface PaymentDto {
  id?: number;
  studentId: number;
  studentCode?: string | null;
  periodId?: number | null;
  periodCode?: string | null;
  concept: string;
  amount: number;
  dueDate: string;
  status: 'PENDIENTE' | 'PAGADO';
  paidAt?: string | null;
  method?: string | null;
  reference?: string | null;
  overdue?: boolean;
}

export type PaymentPayload = Omit<PaymentDto, 'id' | 'studentCode' | 'periodCode' | 'paidAt' | 'overdue'>;

export const paymentService = {
  async listByStudent(studentId: number): Promise<ApiResponse<PaymentDto[]>> {
    const response = await api.get<ApiResponse<PaymentDto[]>>(`/v1/payments/student/${studentId}`);
    return response.data;
  },

  async create(payload: PaymentPayload): Promise<ApiResponse<PaymentDto>> {
    const response = await api.post<ApiResponse<PaymentDto>>('/v1/payments', payload);
    return response.data;
  },

  async update(id: number, payload: PaymentPayload): Promise<ApiResponse<PaymentDto>> {
    const response = await api.put<ApiResponse<PaymentDto>>(`/v1/payments/${id}`, payload);
    return response.data;
  },

  async remove(id: number): Promise<ApiResponse<void>> {
    const response = await api.delete<ApiResponse<void>>(`/v1/payments/${id}`);
    return response.data;
  },
};
