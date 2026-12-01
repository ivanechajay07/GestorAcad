import React, { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { authService } from '../services/authService';
import { getApiErrorMessage, getApiErrorStatus } from '../utils/apiErrors';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useTheme } from '../contexts/ThemeContext';
import { Button } from '../components/ui/Button';
import {
  AlertTriangle,
  ArrowLeft,
  ArrowRight,
  BookOpen,
  Check,
  GraduationCap,
  KeyRound,
  Lock,
  Eye,
  EyeOff,
  Mail,
  Moon,
  Sun,
} from 'lucide-react';

const MIN_PASSWORD_LENGTH = 8;
const CURRENT_YEAR = new Date().getFullYear();
const NETWORK_ERROR =
  'No se pudo conectar con el servidor. Verifica tu conexión e inténtalo de nuevo.';
const INVALID_TOKEN_MESSAGE =
  'El enlace de restablecimiento es inválido o ha expirado. Solicita uno nuevo para continuar.';

const esTokenInvalido = (err: unknown): boolean => {
  const status = getApiErrorStatus(err);
  return status === 400 || status === 401 || status === 404 || status === 410;
};

export const ResetPasswordPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const { mode, toggle } = useTheme();
  useDocumentTitle('Restablecer contraseña');

  const token = searchParams.get('token')?.trim() ?? '';

  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);
  const [completed, setCompleted] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (sending || !token) return;

    setError(null);
    if (password.length < MIN_PASSWORD_LENGTH) {
      setError(`La contraseña debe tener al menos ${MIN_PASSWORD_LENGTH} caracteres.`);
      return;
    }
    if (password !== confirmPassword) {
      setError('Las contraseñas no coinciden.');
      return;
    }

    setSending(true);
    try {
      await authService.resetPassword(token, password);
      setCompleted(true);
      setPassword('');
      setConfirmPassword('');
    } catch (err) {
      if (esTokenInvalido(err)) {
        setError(INVALID_TOKEN_MESSAGE);
      } else if (getApiErrorStatus(err) === undefined) {
        setError(NETWORK_ERROR);
      } else {
        setError(getApiErrorMessage(err, 'No se pudo restablecer la contraseña. Inténtalo nuevamente.'));
      }
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="login-shell">
      {/* Fondo académico reutilizado del login */}
      <div className="login-bg" aria-hidden="true">
        <span className="login-grid-overlay" />
        <span className="login-float login-float-1"><GraduationCap size={72} /></span>
        <span className="login-float login-float-2"><BookOpen size={54} /></span>
        <span className="login-float login-float-3"><KeyRound size={58} /></span>
      </div>

      <div className="login-orb login-orb-1" aria-hidden="true" />
      <div className="login-orb login-orb-2" aria-hidden="true" />

      <button
        type="button"
        className="login-theme-btn"
        onClick={toggle}
        aria-label={mode === 'dark' ? 'Activar tema claro' : 'Activar tema oscuro'}
        title={mode === 'dark' ? 'Tema claro' : 'Tema oscuro'}
      >
        {mode === 'dark' ? <Sun size={18} /> : <Moon size={18} />}
      </button>

      <main className="login-center login-reset-center" aria-labelledby="reset-title">
        <div className="login-card-center">
          <div className="login-card-head">
            <span className="login-card-kicker">
              <KeyRound size={13} aria-hidden="true" />
              Recuperación de acceso
            </span>
            <h2 id="reset-title">Restablecer contraseña</h2>
            <p>Define una nueva contraseña para tu cuenta institucional.</p>
          </div>

          {!token ? (
            <div className="login-error" role="alert">
              <AlertTriangle size={16} aria-hidden="true" />
              <span>
                El enlace de restablecimiento es inválido o está incompleto. Solicita uno nuevo para
                continuar.
              </span>
            </div>
          ) : completed ? (
            <div className="login-success" role="status">
              <Check size={18} aria-hidden="true" />
              <div>
                <strong>Contraseña actualizada</strong>
                <p>Ya puedes iniciar sesión con tu nueva contraseña.</p>
              </div>
            </div>
          ) : (
            <form className="login-form-body" onSubmit={handleSubmit} aria-busy={sending}>
              {error && (
                <div className="login-error" role="alert">
                  <AlertTriangle size={16} aria-hidden="true" />
                  <span>{error}</span>
                </div>
              )}

              <div className="login-field">
                <label className="field-label" htmlFor="reset-password">
                  Nueva contraseña
                </label>
                <div className={`login-input${error ? ' has-error' : ''}`}>
                  <Lock size={17} className="login-input-icon" aria-hidden="true" />
                  <input
                    id="reset-password"
                    name="nuevaContrasena"
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => {
                      setPassword(e.target.value);
                      if (error) setError(null);
                    }}
                    autoComplete="new-password"
                    minLength={MIN_PASSWORD_LENGTH}
                    required
                    autoFocus
                  />
                  <button
                    type="button"
                    className="login-eye"
                    onClick={() => setShowPassword((v) => !v)}
                    aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                    aria-pressed={showPassword}
                    title={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                  >
                    {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                  </button>
                </div>
                <p className="field-hint">Mínimo {MIN_PASSWORD_LENGTH} caracteres.</p>
              </div>

              <div className="login-field">
                <label className="field-label" htmlFor="reset-password-confirm">
                  Confirmar contraseña
                </label>
                <div className={`login-input${error ? ' has-error' : ''}`}>
                  <Lock size={17} className="login-input-icon" aria-hidden="true" />
                  <input
                    id="reset-password-confirm"
                    name="confirmarContrasena"
                    type={showConfirmPassword ? 'text' : 'password'}
                    value={confirmPassword}
                    onChange={(e) => {
                      setConfirmPassword(e.target.value);
                      if (error) setError(null);
                    }}
                    autoComplete="new-password"
                    minLength={MIN_PASSWORD_LENGTH}
                    required
                  />
                  <button
                    type="button"
                    className="login-eye"
                    onClick={() => setShowConfirmPassword((v) => !v)}
                    aria-label={showConfirmPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                    aria-pressed={showConfirmPassword}
                    title={showConfirmPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                  >
                    {showConfirmPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                  </button>
                </div>
              </div>

              <Button
                type="submit"
                variant="primary"
                size="lg"
                className="login-submit"
                isLoading={sending}
                rightIcon={<ArrowRight size={18} />}
              >
                Guardar nueva contraseña
              </Button>
            </form>
          )}

          <div className="login-footer-lg">
            <div className="login-footer-links">
              {completed ? (
                <Link to="/login">
                  <ArrowLeft size={13} aria-hidden="true" /> Iniciar sesión
                </Link>
              ) : (
                <Link to="/login?recuperar=1">
                  <Mail size={13} aria-hidden="true" /> Solicitar un nuevo enlace
                </Link>
              )}
            </div>
            <div>© {CURRENT_YEAR} Gestor Académico Virtual</div>
          </div>
        </div>
      </main>
    </div>
  );
};

export default ResetPasswordPage;
