import React, { useCallback, useEffect, useId, useState } from 'react';
import { BellRing, ChevronDown, Loader2, Mail } from 'lucide-react';
import { useBrowserNotifications } from '../hooks/useBrowserNotifications';
import type { BrowserNotificationPermission } from '../hooks/useBrowserNotifications';
import {
  DEFAULT_NOTIFICATION_PREFERENCES,
  notificationPreferenceService,
} from '../services/notificationPreferenceService';
import type { NotificationPreferences } from '../services/notificationPreferenceService';
import './NotificationPreferencesPanel.css';

export interface BrowserPushControls {
  supported: boolean;
  permission: BrowserNotificationPermission;
  enabled: boolean;
  request: () => Promise<boolean>;
  disable: () => void;
}

interface NotificationPreferencesPanelProps {
  /**
   * Controles del push local que ya consume la campana. Si se omiten, el panel
   * usa su propia instancia de {@link useBrowserNotifications}.
   */
  browserPush?: BrowserPushControls;
}

const PERMISSION_LABELS: Record<BrowserNotificationPermission, string> = {
  granted: 'Permiso del navegador concedido',
  denied: 'Permiso bloqueado por el navegador',
  default: 'Permiso del navegador pendiente',
  unsupported: 'Este navegador no admite notificaciones',
};

/**
 * Sección de preferencias de notificación dentro de la campana.
 * <p>
 * Guarda de forma optimista el correo y el push del navegador. Al desactivar el
 * push también apaga el push local para que no sigan apareciendo avisos del
 * sistema. La sección se carga solo al desplegarla, evitando peticiones
 * innecesarias mientras la campana permanece cerrada.
 */
export const NotificationPreferencesPanel: React.FC<NotificationPreferencesPanelProps> = ({
  browserPush,
}) => {
  const internalPush = useBrowserNotifications();
  const {
    supported,
    permission,
    enabled: localPushEnabled,
    request: requestPermission,
    disable: disableLocalPush,
  } = browserPush ?? internalPush;

  const [expanded, setExpanded] = useState(false);
  const [preferences, setPreferences] = useState<NotificationPreferences>(
    DEFAULT_NOTIFICATION_PREFERENCES
  );
  const [loaded, setLoaded] = useState(false);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [permissionHint, setPermissionHint] = useState<string | null>(null);
  const [failedSave, setFailedSave] = useState<{
    next: NotificationPreferences;
    previous: NotificationPreferences;
  } | null>(null);

  const baseId = useId().replace(/:/g, '');
  const titleId = `${baseId}-prefs-title`;
  const bodyId = `${baseId}-prefs-body`;
  const emailId = `${baseId}-prefs-email`;
  const pushId = `${baseId}-prefs-push`;
  const permissionId = `${baseId}-prefs-permission`;

  useEffect(() => {
    if (!expanded || loaded) return;
    let cancelled = false;
    setLoading(true);
    setError(null);

    notificationPreferenceService
      .getPreferences()
      .then((data) => {
        if (cancelled) return;
        setPreferences(data);
        setLoaded(true);
        setSaved(false);
        setFailedSave(null);
        if (!data.pushEnabled) {
          // La preferencia guardada manda sobre el push local ya existente.
          disableLocalPush();
        }
      })
      .catch(() => {
        if (cancelled) return;
        setError('No se pudieron cargar las preferencias. Inténtalo de nuevo.');
        setLoaded(true);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [expanded, loaded, disableLocalPush]);

  const persist = useCallback(
    async (next: NotificationPreferences, previous: NotificationPreferences) => {
      setSaving(true);
      setSaved(false);
      setError(null);
      setFailedSave(null);
      try {
        const stored = await notificationPreferenceService.updatePreferences(next);
        setPreferences(stored);
        setSaved(true);
      } catch {
        setPreferences(previous);
        setFailedSave({ next, previous });
        setError('No se pudieron guardar las preferencias. Inténtalo de nuevo.');
      } finally {
        setSaving(false);
      }
    },
    []
  );

  const handleEmailToggle = () => {
    if (saving || loading) return;
    const previous = preferences;
    const next = { ...preferences, emailEnabled: !preferences.emailEnabled };
    setPreferences(next);
    void persist(next, previous);
  };

  const handlePushToggle = () => {
    if (saving || loading || !supported) return;
    const previous = preferences;

    if (preferences.pushEnabled) {
      const next = { ...preferences, pushEnabled: false };
      setPreferences(next);
      setPermissionHint(null);
      disableLocalPush();
      void persist(next, previous);
      return;
    }

    const next = { ...preferences, pushEnabled: true };
    setPreferences(next);
    void persist(next, previous);

    if (!localPushEnabled) {
      void requestPermission()
        .then((granted) => {
          setPermissionHint(
            granted
              ? null
              : 'El navegador no concedió el permiso. Puedes habilitarlo desde la configuración del sitio.'
          );
        })
        .catch(() => {
          setPermissionHint('No se pudo solicitar el permiso del navegador.');
        });
    }
  };

  const handleRequestPermission = async () => {
    setPermissionHint(null);
    try {
      const granted = await requestPermission();
      if (!granted) {
        setPermissionHint(
          'El navegador no concedió el permiso. Puedes habilitarlo desde la configuración del sitio.'
        );
        return;
      }
      if (!preferences.pushEnabled) {
        const previous = preferences;
        const next = { ...preferences, pushEnabled: true };
        setPreferences(next);
        void persist(next, previous);
      }
    } catch {
      setPermissionHint('No se pudo solicitar el permiso del navegador.');
    }
  };

  const retry = () => {
    if (failedSave) {
      void persist(failedSave.next, failedSave.previous);
      return;
    }
    setError(null);
    setLoaded(false);
  };

  const permissionStatus = PERMISSION_LABELS[permission];
  const busy = loading || saving;

  return (
    <section className="notif-prefs" aria-labelledby={titleId} aria-busy={busy}>
      <button
        type="button"
        className="notif-prefs__head"
        aria-expanded={expanded}
        aria-controls={bodyId}
        onClick={() => setExpanded((value) => !value)}
      >
        <span className="notif-prefs__head-icon" aria-hidden="true">
          <BellRing size={15} />
        </span>
        <span className="notif-prefs__head-copy">
          <span id={titleId} className="notif-prefs__title">
            Preferencias
          </span>
          <span className="notif-prefs__subtitle">Correo y push del navegador</span>
        </span>
        <ChevronDown
          size={15}
          className={`notif-prefs__chevron${expanded ? ' is-open' : ''}`}
          aria-hidden="true"
        />
      </button>

      {expanded && (
        <div id={bodyId} className="notif-prefs__body">
          {loading ? (
            <div className="notif-prefs__loading" role="status">
              <span className="notif-prefs__skeleton" />
              <span className="notif-prefs__skeleton" />
              <span className="sr-only">Cargando preferencias…</span>
            </div>
          ) : (
            <>
              <div className="notif-prefs__row">
                <span className="notif-prefs__row-icon" aria-hidden="true">
                  <Mail size={14} />
                </span>
                <span className="notif-prefs__copy">
                  <label htmlFor={emailId} className="notif-prefs__label">
                    Correo electrónico
                  </label>
                  <span id={`${emailId}-help`} className="notif-prefs__hint">
                    Recibe un aviso por correo cuando tengas novedades.
                  </span>
                </span>
                <input
                  id={emailId}
                  type="checkbox"
                  className="notif-prefs__switch"
                  checked={preferences.emailEnabled}
                  onChange={handleEmailToggle}
                  disabled={busy}
                  aria-describedby={`${emailId}-help`}
                />
              </div>

              <div className="notif-prefs__row">
                <span className="notif-prefs__row-icon" aria-hidden="true">
                  <BellRing size={14} />
                </span>
                <span className="notif-prefs__copy">
                  <label htmlFor={pushId} className="notif-prefs__label">
                    Push del navegador
                  </label>
                  <span id={`${pushId}-help`} className="notif-prefs__hint">
                    Avisos del sistema mientras la pestaña está en segundo plano.
                  </span>
                </span>
                <input
                  id={pushId}
                  type="checkbox"
                  className="notif-prefs__switch"
                  checked={preferences.pushEnabled && supported}
                  onChange={handlePushToggle}
                  disabled={busy || !supported}
                  aria-describedby={`${pushId}-help ${permissionId}`}
                />
              </div>

              <div className="notif-prefs__permission" id={permissionId}>
                <span
                  className={`notif-prefs__permission-dot notif-prefs__permission-dot--${permission}`}
                  aria-hidden="true"
                />
                <span className="notif-prefs__permission-text">{permissionStatus}</span>
                {supported && (permission !== 'granted' || !localPushEnabled) && (
                  <button
                    type="button"
                    className="notif-prefs__permission-button"
                    onClick={() => void handleRequestPermission()}
                    disabled={permission === 'denied' || busy}
                    title={
                      permission === 'denied'
                        ? 'El navegador bloqueó las notificaciones para este sitio'
                        : permission === 'granted'
                          ? 'Activar el push local del navegador'
                          : 'Solicitar permiso para mostrar notificaciones del sistema'
                    }
                  >
                    {permission === 'denied'
                      ? 'Bloqueado'
                      : permission === 'granted'
                        ? 'Activar push'
                        : 'Activar permiso'}
                  </button>
                )}
              </div>

              {permissionHint && (
                <p className="notif-prefs__hint notif-prefs__hint--status" role="status">
                  {permissionHint}
                </p>
              )}

              <div className="notif-prefs__footer" aria-live="polite">
                {saving ? (
                  <span className="notif-prefs__status">
                    <Loader2 size={13} className="notif-prefs__spin" aria-hidden="true" />
                    Guardando…
                  </span>
                ) : saved ? (
                  <span className="notif-prefs__status notif-prefs__status--ok">
                    Preferencias guardadas
                  </span>
                ) : (
                  <span className="notif-prefs__status">Se guardan automáticamente</span>
                )}
              </div>

              {error && (
                <p className="notif-prefs__error" role="alert">
                  {error}
                  <button type="button" className="notif-prefs__retry" onClick={retry}>
                    {failedSave ? 'Reintentar' : 'Recargar'}
                  </button>
                </p>
              )}
            </>
          )}
        </div>
      )}
    </section>
  );
};
