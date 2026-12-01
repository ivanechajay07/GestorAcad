import React from 'react';
import { useNavigate } from 'react-router-dom';
import { ShieldOff, ArrowLeft, LayoutDashboard } from 'lucide-react';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

interface ForbiddenPageProps {
  title?: string;
  description?: string;
}

/**
 * Pantalla 403 reutilizable. Se muestra dentro del layout cuando la sesión es
 * válida pero el rol o los permisos no alcanzan para abrir la sección.
 */
export const ForbiddenPage: React.FC<ForbiddenPageProps> = ({
  title = 'No tienes acceso a esta sección',
  description = 'Tu cuenta no tiene el rol o los permisos necesarios para ver este contenido. Si crees que es un error, contacta al administrador del sistema.',
}) => {
  useDocumentTitle('Acceso denegado');
  const navigate = useNavigate();

  return (
    <div className="status-page">
      <Card className="status-page__card">
        <span className="status-page__icon status-page__icon--warning" aria-hidden="true">
          <ShieldOff size={34} />
        </span>
        <p className="status-page__code">Error 403</p>
        <h1 className="status-page__title">{title}</h1>
        <p className="status-page__copy">{description}</p>
        <div className="status-page__actions">
          <Button
            variant="primary"
            leftIcon={<LayoutDashboard size={16} />}
            onClick={() => navigate('/dashboard')}
          >
            Ir al inicio
          </Button>
          <Button
            variant="secondary"
            leftIcon={<ArrowLeft size={16} />}
            onClick={() => {
              if (window.history.length > 1) window.history.back();
              else navigate('/dashboard');
            }}
          >
            Volver
          </Button>
        </div>
      </Card>
    </div>
  );
};
