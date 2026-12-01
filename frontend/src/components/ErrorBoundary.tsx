import React from 'react';

interface ErrorBoundaryProps {
  children: React.ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
  reference?: string;
}

const buildReference = (): string => {
  const suffix = Math.random().toString(36).slice(2, 8).toUpperCase();
  return `ERR-${suffix}`;
};

export class ErrorBoundary extends React.Component<ErrorBoundaryProps, ErrorBoundaryState> {
  state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { hasError: true, reference: buildReference() };
  }

  componentDidCatch(error: Error, info: React.ErrorInfo) {
    console.error(`Error no controlado en la interfaz [${this.state.reference ?? 'ERR-SIN-REF'}]:`, error, info.componentStack);
  }

  private handleReload = () => {
    this.setState({ hasError: false, reference: undefined });
    window.location.assign('/dashboard');
  };

  render() {
    if (!this.state.hasError) {
      return this.props.children;
    }

    return (
      <div
        style={{
          minHeight: '100vh',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          padding: '24px',
        }}
      >
        <div
          className="glass-panel"
          role="alert"
          style={{ maxWidth: '520px', width: '100%', padding: '32px', textAlign: 'center' }}
        >
          <div
            aria-hidden="true"
            style={{
              display: 'inline-grid',
              placeItems: 'center',
              width: '56px',
              height: '56px',
              marginBottom: '14px',
              borderRadius: '16px',
              background: 'var(--status-down-bg)',
              color: 'var(--status-down-text)',
              fontSize: '1.5rem',
              fontWeight: 800,
            }}
          >
            !
          </div>
          <h1 style={{ fontSize: '1.375rem', fontWeight: 700, marginBottom: '10px' }}>
            Algo salió mal
          </h1>
          <p style={{ color: 'var(--text-secondary)', fontSize: 'var(--text-base)', marginBottom: '8px' }}>
            La aplicación encontró un problema al mostrar esta vista. Vuelve al inicio para
            continuar; si el problema persiste, comparte el código de referencia con soporte.
          </p>
          <p
            style={{
              fontFamily: 'var(--font-mono)',
              fontSize: 'var(--text-xs)',
              color: 'var(--text-muted)',
              background: 'var(--bg-app)',
              borderRadius: 'var(--radius-sm)',
              padding: '8px 12px',
              marginBottom: '20px',
              wordBreak: 'break-word',
            }}
          >
            Código de referencia: <strong>{this.state.reference ?? 'ERR-SIN-REF'}</strong>
          </p>
          <button
            type="button"
            onClick={this.handleReload}
            style={{
              padding: '10px 20px',
              borderRadius: 'var(--radius-md)',
              border: 'none',
              background: 'var(--primary-solid)',
              color: 'var(--primary-contrast)',
              fontWeight: 600,
              fontFamily: 'inherit',
              cursor: 'pointer',
            }}
          >
            Volver al inicio
          </button>
        </div>
      </div>
    );
  }
}
