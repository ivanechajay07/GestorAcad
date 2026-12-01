import { useCallback, useEffect, useMemo, useState } from 'react';
import { useAuth } from '../contexts/AuthContext';
import { studentNotificationService } from '../services/studentNotificationService';
import { teacherNotificationService } from '../services/teacherNotificationService';
import type { StudentNotificationDto } from '../services/studentNotificationService';

interface PersistentNotificationsState {
  notifications: StudentNotificationDto[];
  loading: boolean;
  error: string | null;
}

export const usePersistentNotifications = () => {
  const { roles } = useAuth();
  const isTeacher = roles.includes('ROLE_DOCENTE');
  const isStudent = roles.includes('ROLE_ESTUDIANTE');
  const enabled = isTeacher || isStudent;
  const [state, setState] = useState<PersistentNotificationsState>({
    notifications: [],
    loading: enabled,
    error: null,
  });

  const load = useCallback(async () => {
    if (!enabled) {
      setState({ notifications: [], loading: false, error: null });
      return;
    }
    setState((previous) => ({ ...previous, loading: true, error: null }));
    try {
      const response = isTeacher
        ? await teacherNotificationService.getTeacherNotifications()
        : await studentNotificationService.getStudentNotifications();
      setState({ notifications: response.data, loading: false, error: null });
    } catch (error) {
      setState((previous) => ({
        ...previous,
        loading: false,
        error: error instanceof Error ? error.message : 'No se pudieron cargar las notificaciones',
      }));
    }
  }, [enabled, isTeacher]);

  useEffect(() => {
    void load();
  }, [load]);

  const unreadCount = useMemo(
    () => state.notifications.filter((notification) => !notification.read).length,
    [state.notifications]
  );

  const markRead = useCallback(async (notificationId: number) => {
    if (!enabled) return;
    try {
      const response = isTeacher
        ? await teacherNotificationService.markNotificationRead(notificationId)
        : await studentNotificationService.markNotificationRead(notificationId);
      setState((previous) => ({
        ...previous,
        notifications: previous.notifications.map((notification) =>
          notification.id === notificationId ? response.data : notification
        ),
      }));
    } catch {
      // La campana conserva el estado anterior si falla el marcado.
    }
  }, [enabled, isTeacher]);

  const markAllRead = useCallback(async () => {
    if (!enabled) return;
    try {
      if (isTeacher) {
        await teacherNotificationService.markAllNotificationsRead();
      } else {
        await studentNotificationService.markAllNotificationsRead();
      }
      setState((previous) => ({
        ...previous,
        notifications: previous.notifications.map((notification) => ({
          ...notification,
          read: true,
        })),
      }));
    } catch {
      // La campana conserva el estado anterior si falla el marcado masivo.
    }
  }, [enabled, isTeacher]);

  return {
    notifications: state.notifications,
    loading: state.loading,
    error: state.error,
    unreadCount,
    reload: load,
    markRead,
    markAllRead,
  };
};
