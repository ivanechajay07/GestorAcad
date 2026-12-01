import React, { useState } from 'react';
import { Check, Eye, EyeOff, X } from 'lucide-react';
import { evaluatePassword, PASSWORD_MAX_LENGTH } from '../../utils/passwordPolicy';
import { formControlStyle } from './formStyles';

export interface PasswordInputProps
  extends Omit<React.InputHTMLAttributes<HTMLInputElement>, 'type'> {
  value: string;
  showRules?: boolean;
  invalid?: boolean;
}

/**
 * Campo de contraseña interactivo con botón de visibilidad y lista de requisitos en vivo.
 */
export const PasswordInput: React.FC<PasswordInputProps> = ({
  value,
  showRules = false,
  invalid = false,
  className = '',
  style,
  maxLength = PASSWORD_MAX_LENGTH,
  disabled,
  ...props
}) => {
  const [visible, setVisible] = useState(false);

  return (
    <div className="password-input-wrap">
      <div className="password-input-control">
        <input
          {...props}
          type={visible ? 'text' : 'password'}
          value={value}
          maxLength={maxLength}
          disabled={disabled}
          aria-invalid={invalid || undefined}
          className={`password-input-field${className ? ` ${className}` : ''}`}
          style={{ ...formControlStyle, paddingRight: '42px', ...style }}
        />
        <button
          type="button"
          className="password-toggle-btn"
          onClick={() => setVisible((prev) => !prev)}
          disabled={disabled}
          aria-label={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'}
          aria-pressed={visible}
          title={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'}
        >
          {visible ? <EyeOff size={16} aria-hidden="true" /> : <Eye size={16} aria-hidden="true" />}
        </button>
      </div>

      {showRules && (
        <ul className="password-rules" aria-label="Requisitos de la contraseña">
          {evaluatePassword(value).map((rule) => (
            <li key={rule.id} className={rule.valid ? 'is-valid' : ''}>
              {rule.valid
                ? <Check size={12} aria-hidden="true" />
                : <X size={12} aria-hidden="true" />}
              {rule.label}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
};
