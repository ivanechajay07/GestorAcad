import React from 'react';
import { useNavigate } from 'react-router-dom';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { AlertCircle, LayoutDashboard } from 'lucide-react';

export const NotFoundPage: React.FC = () => {
  useDocumentTitle('Página no encontrada');
  const navigate = useNavigate();
  return (
    <div className="status-page">
      <Card className="status-page__card">
        <span className="status-page__icon status-page__icon--warning" aria-hidden="true">
          <AlertCircle size={38} />
        </span>
        <p className="status-page__code">Error 404</p>
        <h1 className="status-page__title">No encontramos esta página</h1>
        <p className="status-page__copy">
          La dirección que abriste no existe o cambió de lugar. Revisa el enlace o vuelve al inicio
          para continuar navegando.
        </p>
        <div className="status-page__actions">
          <Button
            variant="primary"
            leftIcon={<LayoutDashboard size={16} />}
            onClick={() => navigate('/dashboard')}
          >
            Ir al inicio
          </Button>
        </div>
      </Card>
    </div>
  );
};
