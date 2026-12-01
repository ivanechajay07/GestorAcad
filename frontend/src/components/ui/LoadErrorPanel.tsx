import React from 'react';
import { AlertTriangle, RefreshCw } from 'lucide-react';
import { Button } from './Button';

interface LoadErrorPanelProps {
  message: string;
  onRetry: () => void;
  retrying?: boolean;
  title?: string;
}

/**
 * Error de carga persistente y accionable. Se usa cuando una petición falla
 * para no confundir un problema de red o del servidor con un estado vacío.
 */
export const LoadErrorPanel: React.FC<LoadErrorPanelProps> = ({
  message,
  onRetry,
  retrying = false,
  title = 'No se pudo cargar la información',
}) => (
  <div className="load-error-panel" role="alert">
    <span className="load-error-panel__icon" aria-hidden="true">
      <AlertTriangle size={20} />
    </span>
    <div className="load-error-panel__copy">
      <strong>{title}</strong>
      <p>{message}</p>
    </div>
    <Button
      size="sm"
      variant="secondary"
      leftIcon={<RefreshCw size={14} />}
      onClick={onRetry}
      isLoading={retrying}
    >
      Reintentar
    </Button>
  </div>
);
