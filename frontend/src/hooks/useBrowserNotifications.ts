import { useCallback, useEffect, useState } from 'react';

const STORAGE_KEY = 'gestoracad_browser_notifications';

export type BrowserNotificationPermission = 'default' | 'granted' | 'denied' | 'unsupported';

/**
 * Notificaciones del navegador para avisos del portal. Funciona como push
 * local mientras la aplicación está abierta; el usuario debe conceder permiso
 * explícitamente.
 */
export const useBrowserNotifications = () => {
  const supported = typeof window !== 'undefined' && 'Notification' in window;
  const [permission, setPermission] = useState<BrowserNotificationPermission>(
    supported ? Notification.permission : 'unsupported'
  );
  const [enabled, setEnabled] = useState<boolean>(() => {
    if (typeof window === 'undefined') return false;
    return window.localStorage.getItem(STORAGE_KEY) === 'true';
  });

  useEffect(() => {
    if (!supported || permission !== 'granted') {
      setEnabled(false);
    }
  }, [permission, supported]);

  const request = useCallback(async (): Promise<boolean> => {
    if (!supported) return false;
    const result = await Notification.requestPermission();
    setPermission(result);
    const granted = result === 'granted';
    setEnabled(granted);
    window.localStorage.setItem(STORAGE_KEY, String(granted));
    return granted;
  }, [supported]);

  const disable = useCallback(() => {
    setEnabled(false);
    window.localStorage.setItem(STORAGE_KEY, 'false');
  }, []);

  const notify = useCallback((title: string, options?: NotificationOptions): boolean => {
    if (!supported || !enabled || permission !== 'granted') return false;
    if (typeof document !== 'undefined' && !document.hidden) return false;
    try {
      const notification = new Notification(title, {
        icon: '/favicon.ico',
        badge: '/favicon.ico',
        ...options,
      });
      notification.onclick = () => {
        window.focus();
        notification.close();
      };
      return true;
    } catch {
      return false;
    }
  }, [enabled, permission, supported]);

  return { supported, permission, enabled, request, disable, notify };
};
