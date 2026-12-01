import React from 'react';
import { AlertCircle, CheckCircle2 } from 'lucide-react';

export interface FormFieldProps {
  label: string;
  children: React.ReactNode;
  htmlFor?: string;
  icon?: React.ReactNode;
  hint?: string;
  error?: string;
  required?: boolean;
  optional?: boolean;
  valid?: boolean;
  className?: string;
}

/**
 * Campo de formulario reutilizable con indicador de obligatoriedad,
 * validación visual (error / válido) y texto de ayuda accesible.
 */
export const FormField: React.FC<FormFieldProps> = ({
  label,
  children,
  htmlFor,
  icon,
  hint,
  error,
  required = false,
  optional = false,
  valid = false,
  className = '',
}) => {
  const showValid = valid && !error;
  const Wrapper = htmlFor ? 'div' : 'label';

  return (
    <Wrapper
      className={`field${error ? ' field--invalid' : ''}${showValid ? ' field--valid' : ''}${className ? ` ${className}` : ''}`}
    >
      {htmlFor ? (
        <label className="field-label" htmlFor={htmlFor}>
          {icon && <span className="field-label__icon" aria-hidden="true">{icon}</span>}
          <span>{label}</span>
          {required && (
            <span className="field-required" aria-hidden="true" title="Campo obligatorio">*</span>
          )}
          {!required && optional && (
            <span className="field-optional">Opcional</span>
          )}
          {showValid && (
            <span className="field-valid-badge" aria-hidden="true" title="Campo válido">
              <CheckCircle2 size={13} />
            </span>
          )}
        </label>
      ) : (
        <span className="field-label">
          {icon && <span className="field-label__icon" aria-hidden="true">{icon}</span>}
          <span>{label}</span>
          {required && (
            <span className="field-required" aria-hidden="true" title="Campo obligatorio">*</span>
          )}
          {!required && optional && (
            <span className="field-optional">Opcional</span>
          )}
          {showValid && (
            <span className="field-valid-badge" aria-hidden="true" title="Campo válido">
              <CheckCircle2 size={13} />
            </span>
          )}
        </span>
      )}

      {children}

      {error && (
        <span className="field-error" role="alert">
          <AlertCircle size={13} aria-hidden="true" />
          <span>{error}</span>
        </span>
      )}
      {hint && <span className="field-hint">{hint}</span>}
    </Wrapper>
  );
};
