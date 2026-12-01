import React from 'react';
import { Navigate } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';
import type { UserRole } from '../contexts/AuthContext';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { ForbiddenPage } from '../pages/ForbiddenPage';

interface ProtectedRouteProps {
  children: React.ReactElement;
  allowedRoles?: UserRole[];
  requiredPermission?: string;
  requiredAnyPermission?: string[];
}

export const ProtectedRoute: React.FC<ProtectedRouteProps> = ({
  children,
  allowedRoles,
  requiredPermission,
  requiredAnyPermission,
}) => {
  const { isAuthenticated, isLoading, role, hasPermission } = useAuth();

  if (isLoading) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        <LoadingSpinner message="Verificando sesión segura..." />
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRoles && (!role || !allowedRoles.includes(role))) {
    return <ForbiddenPage description="Esta sección está reservada para otro tipo de cuenta. Puedes continuar desde el panel principal." />;
  }

  if (requiredPermission && !hasPermission(requiredPermission)) {
    return <ForbiddenPage description="Tu cuenta no tiene el permiso necesario para abrir esta sección. Si necesitas acceso, solicítalo al administrador del sistema." />;
  }

  if (requiredAnyPermission && requiredAnyPermission.length > 0 && !requiredAnyPermission.some(hasPermission)) {
    return <ForbiddenPage description="Tu cuenta no tiene ninguno de los permisos requeridos para abrir esta sección. Si necesitas acceso, solicítalo al administrador del sistema." />;
  }

  return children;
};
