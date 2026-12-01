import api from './api';
import type { ApiResponse } from './healthService';

/** Preferencias de notificación del usuario autenticado. */
export interface NotificationPreferences {
  emailEnabled: boolean;
  pushEnabled: boolean;
}

export const DEFAULT_NOTIFICATION_PREFERENCES: NotificationPreferences = {
  emailEnabled: true,
  pushEnabled: true,
};

const unwrap = <T>(response: ApiResponse<T>, fallbackMessage: string): T => {
  if (!response.success) {
    throw new Error(response.message || fallbackMessage);
  }
  return response.data;
};

/**
 * Preferencias de notificación (correo y push del navegador).
 * El backend devuelve valores por defecto si el usuario aún no tiene fila.
 */
export const notificationPreferenceService = {
  async getPreferences(): Promise<NotificationPreferences> {
    const response = await api.get<ApiResponse<NotificationPreferences>>(
      '/v1/notifications/preferences'
    );
    const data = unwrap(response.data, 'No se pudieron obtener las preferencias');
    return { ...DEFAULT_NOTIFICATION_PREFERENCES, ...data };
  },

  async updatePreferences(
    preferences: NotificationPreferences
  ): Promise<NotificationPreferences> {
    const response = await api.put<ApiResponse<NotificationPreferences>>(
      '/v1/notifications/preferences',
      {
        emailEnabled: preferences.emailEnabled,
        pushEnabled: preferences.pushEnabled,
      }
    );
    const data = unwrap(response.data, 'No se pudieron guardar las preferencias');
    return { ...DEFAULT_NOTIFICATION_PREFERENCES, ...data };
  },
};
