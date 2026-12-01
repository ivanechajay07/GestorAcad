import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { AlertTriangle, X } from 'lucide-react';

export interface ModalProps {
  title: string;
  subtitle?: string;
  icon?: React.ReactNode;
  onClose: () => void;
  children: React.ReactNode;
  maxWidth?: string;
  size?: 'md' | 'lg';
  placement?: 'center' | 'right';
  titleId?: string;
  closeLabel?: string;
  /** Si es verdadero, solicita confirmación antes de cerrar por Escape, backdrop o botón X. */
  isDirty?: boolean;
  dirtyConfirmMessage?: string;
}

const SIZE_WIDTH: Record<'md' | 'lg', string> = {
  md: '640px',
  lg: '820px',
};

/**
 * Pila de modales abiertos. Sólo el último en montarse responde a Escape y
 * gestiona la trampa de foco, de modo que un modal hijo no cierre también a
 * su modal padre.
 */
const modalStack: symbol[] = [];

const isTopModal = (id: symbol): boolean =>
  modalStack.length > 0 && modalStack[modalStack.length - 1] === id;

/**
 * Modal compartido con cabecera, cierre accesible, bloqueo de scroll,
 * cierre con Escape, trampa de foco y resguardo opcional ante cambios sin guardar.
 */
export const Modal: React.FC<ModalProps> = ({
  title,
  subtitle,
  icon,
  onClose,
  children,
  maxWidth,
  size = 'md',
  placement = 'center',
  titleId,
  closeLabel = 'Cerrar ventana',
  isDirty = false,
  dirtyConfirmMessage = 'Tienes cambios sin guardar en este formulario.',
}) => {
  const generatedId = useId().replace(/:/g, '');
  const resolvedTitleId = titleId ?? `modal-title-${generatedId}`;
  const modalIdRef = useRef<symbol>(Symbol('modal'));
  const panelRef = useRef<HTMLDivElement>(null);
  const closeRef = useRef<HTMLButtonElement>(null);
  const keepEditingRef = useRef<HTMLButtonElement>(null);
  const onCloseRef = useRef(onClose);
  const isDirtyRef = useRef(isDirty);
  const [confirmingDiscard, setConfirmingDiscard] = useState(false);

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  useEffect(() => {
    isDirtyRef.current = isDirty;
  }, [isDirty]);

  const showDiscardConfirm = confirmingDiscard && isDirty;

  const requestClose = useCallback(() => {
    if (isDirtyRef.current) {
      setConfirmingDiscard(true);
      window.setTimeout(() => keepEditingRef.current?.focus(), 0);
      return;
    }
    onCloseRef.current();
  }, []);

  useEffect(() => {
    const modalId = modalIdRef.current;
    modalStack.push(modalId);

    const previousFocus = document.activeElement as HTMLElement | null;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const focusTimer = window.setTimeout(() => {
      if (!isTopModal(modalId)) return;
      const preferred = panelRef.current?.querySelector<HTMLElement>('[data-autofocus]');
      (preferred ?? panelRef.current)?.focus({ preventScroll: true });
    }, 30);

    const handleKeyDown = (event: KeyboardEvent) => {
      if (!isTopModal(modalId)) return;

      if (event.key === 'Escape') {
        event.preventDefault();
        requestClose();
        return;
      }
      if (event.key !== 'Tab') return;

      const focusables = panelRef.current?.querySelectorAll<HTMLElement>(
        'a[href], button:not([disabled]), input:not([disabled]):not([aria-hidden="true"]), select:not([disabled]):not([aria-hidden="true"]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
      );
      if (!focusables || focusables.length === 0) return;

      const first = focusables[0];
      const last = focusables[focusables.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    };

    document.addEventListener('keydown', handleKeyDown);
    return () => {
      const wasTop = isTopModal(modalId);
      const stackIndex = modalStack.lastIndexOf(modalId);
      if (stackIndex >= 0) modalStack.splice(stackIndex, 1);

      window.clearTimeout(focusTimer);
      document.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = previousOverflow;
      if (wasTop) previousFocus?.focus?.();
    };
  }, [requestClose]);

  if (typeof document === 'undefined') return null;

  return createPortal(
    <div
      className={`modal-overlay${placement === 'right' ? ' modal-overlay--drawer' : ''}`}
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) requestClose();
      }}
    >
      <div
        ref={panelRef}
        tabIndex={-1}
        className={`modal-card${placement === 'right' ? ' modal-card--drawer' : ''}`}
        role="dialog"
        aria-modal="true"
        aria-labelledby={resolvedTitleId}
        style={{ maxWidth: placement === 'right' ? (maxWidth ?? '560px') : (maxWidth ?? SIZE_WIDTH[size]) }}
      >
        <header className="modal-head">
          {icon && <span className="modal-head-icon" aria-hidden="true">{icon}</span>}
          <div className="modal-heading">
            <h3 id={resolvedTitleId} className="modal-title">{title}</h3>
            {subtitle && <p className="modal-subtitle">{subtitle}</p>}
          </div>
          <button
            ref={closeRef}
            type="button"
            className="modal-close"
            onClick={requestClose}
            aria-label={closeLabel}
          >
            <X size={17} aria-hidden="true" />
          </button>
        </header>

        {showDiscardConfirm && (
          <div className="modal-discard-bar" role="alertdialog" aria-label="Confirmar cierre">
            <span className="modal-discard-bar__copy">
              <AlertTriangle size={16} aria-hidden="true" />
              <span>{dirtyConfirmMessage}</span>
            </span>
            <div className="modal-discard-bar__actions">
              <button
                ref={keepEditingRef}
                type="button"
                className="btn btn--inline"
                data-variant="secondary"
                data-size="sm"
                onClick={() => setConfirmingDiscard(false)}
              >
                Seguir editando
              </button>
              <button
                type="button"
                className="btn btn--inline"
                data-variant="danger"
                data-size="sm"
                onClick={() => {
                  setConfirmingDiscard(false);
                  onCloseRef.current();
                }}
              >
                Descartar cambios
              </button>
            </div>
          </div>
        )}

        <div className="modal-body" tabIndex={0}>{children}</div>
      </div>
    </div>,
    document.body
  );
};
