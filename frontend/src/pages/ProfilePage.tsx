import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import { authService } from '../services/authService';
import type { MfaSetupDto } from '../services/authService';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Badge } from '../components/ui/Badge';
import { Modal } from '../components/ui/Modal';
import { PageHeader } from '../components/ui/PageHeader';
import { User, Lock, ShieldCheck, CheckCircle2, AlertTriangle, ImagePlus, KeyRound, Copy } from 'lucide-react';
import { evaluatePassword, PASSWORD_MAX_LENGTH, isPasswordSecure } from '../utils/passwordPolicy';
import { getApiErrorMessage } from '../utils/apiErrors';

type MfaModal = 'setup' | 'disable' | null;
type CopiedField = 'secret' | 'uri' | 'codes' | null;

const MFA_CODE_PATTERN = /^\d{6}$/;

export const ProfilePage: React.FC = () => {
  const { user, roles, permissions, updateUser } = useAuth();
  const toast = useToast();

  const [avatarPreview, setAvatarPreview] = useState(user?.avatar ?? '');
  const [savingAvatar, setSavingAvatar] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [mfaEnabled, setMfaEnabled] = useState<boolean | null>(null);
  const [mfaStatusLoading, setMfaStatusLoading] = useState(true);
  const [mfaStatusError, setMfaStatusError] = useState<string | null>(null);
  const [mfaModal, setMfaModal] = useState<MfaModal>(null);
  const [mfaSetup, setMfaSetup] = useState<MfaSetupDto | null>(null);
  const [mfaSetupLoading, setMfaSetupLoading] = useState(false);
  const [mfaCode, setMfaCode] = useState('');
  const [mfaPassword, setMfaPassword] = useState('');
  const [mfaSubmitting, setMfaSubmitting] = useState(false);
  const [mfaModalError, setMfaModalError] = useState<string | null>(null);
  const [copiedField, setCopiedField] = useState<CopiedField>(null);
  const mfaCodeRef = useRef<HTMLInputElement>(null);

  const loadMfaStatus = useCallback(async () => {
    setMfaStatusLoading(true);
    setMfaStatusError(null);
    try {
      const res = await authService.getMfaStatus();
      if (!res.success || !res.data) {
        throw new Error(res.message || 'No se pudo consultar el estado de MFA.');
      }
      setMfaEnabled(res.data.enabled);
    } catch (err) {
      setMfaStatusError(getApiErrorMessage(err, 'No se pudo consultar el estado de la verificación en dos pasos.'));
    } finally {
      setMfaStatusLoading(false);
    }
  }, []);

  useEffect(() => {
    // Diferimos la carga para no encadenar un setState síncrono dentro del efecto.
    queueMicrotask(() => {
      void loadMfaStatus();
    });
  }, [loadMfaStatus]);

  useEffect(() => {
    if (!mfaSetup) return;
    const id = window.setTimeout(() => mfaCodeRef.current?.focus(), 0);
    return () => window.clearTimeout(id);
  }, [mfaSetup]);

  const resetMfaModal = useCallback(() => {
    setMfaModal(null);
    setMfaSetup(null);
    setMfaSetupLoading(false);
    setMfaCode('');
    setMfaPassword('');
    setMfaSubmitting(false);
    setMfaModalError(null);
    setCopiedField(null);
  }, []);

  const openMfaSetup = async () => {
    setMfaModal('setup');
    setMfaSetup(null);
    setMfaSetupLoading(true);
    setMfaCode('');
    setMfaPassword('');
    setMfaModalError(null);
    setCopiedField(null);
    try {
      const res = await authService.setupMfa();
      if (!res.success || !res.data) {
        throw new Error(res.message || 'No se pudo iniciar la configuración de MFA.');
      }
      setMfaSetup(res.data);
    } catch (err) {
      setMfaModalError(getApiErrorMessage(err, 'No se pudo iniciar la configuración de MFA.'));
    } finally {
      setMfaSetupLoading(false);
    }
  };

  const openMfaDisable = () => {
    setMfaModal('disable');
    setMfaSetup(null);
    setMfaSetupLoading(false);
    setMfaCode('');
    setMfaPassword('');
    setMfaModalError(null);
    setCopiedField(null);
  };

  const copyMfaValue = async (value: string, field: Exclude<CopiedField, null>) => {
    try {
      if (!navigator.clipboard?.writeText) throw new Error('Clipboard no disponible');
      await navigator.clipboard.writeText(value);
      setCopiedField(field);
      toast.success('Copiado al portapapeles.');
    } catch {
      toast.error('No se pudo copiar automáticamente. Selecciona el texto y cópialo manualmente.');
    }
  };

  const handleConfirmMfa = async (e: React.FormEvent) => {
    e.preventDefault();
    if (mfaSubmitting || !mfaSetup) return;
    setMfaModalError(null);
    const code = mfaCode.trim();
    if (!MFA_CODE_PATTERN.test(code)) {
      setMfaModalError('Ingresa el código de 6 dígitos generado por tu aplicación autenticadora.');
      return;
    }
    setMfaSubmitting(true);
    try {
      const res = await authService.confirmMfa(code);
      if (!res.success || !res.data?.enabled) {
        throw new Error(res.message || 'No se pudo activar la verificación en dos pasos.');
      }
      setMfaEnabled(true);
      toast.success('Verificación en dos pasos activada.');
      resetMfaModal();
    } catch (err) {
      setMfaModalError(getApiErrorMessage(err, 'El código no es válido o ha expirado. Inténtalo de nuevo.'));
      setMfaCode('');
      window.setTimeout(() => mfaCodeRef.current?.focus(), 0);
    } finally {
      setMfaSubmitting(false);
    }
  };

  const handleDisableMfa = async (e: React.FormEvent) => {
    e.preventDefault();
    if (mfaSubmitting) return;
    setMfaModalError(null);
    if (!mfaPassword) {
      setMfaModalError('Ingresa tu contraseña actual para desactivar MFA.');
      return;
    }
    const code = mfaCode.trim();
    if (!MFA_CODE_PATTERN.test(code)) {
      setMfaModalError('Ingresa el código de 6 dígitos de tu aplicación autenticadora.');
      return;
    }
    setMfaSubmitting(true);
    try {
      const res = await authService.disableMfa(mfaPassword, code);
      if (!res.success || res.data?.enabled !== false) {
        throw new Error(res.message || 'No se pudo desactivar la verificación en dos pasos.');
      }
      setMfaEnabled(false);
      toast.success('Verificación en dos pasos desactivada.');
      resetMfaModal();
      // Confirmamos el estado real con el backend tras desactivar.
      void loadMfaStatus();
    } catch (err) {
      setMfaModalError(getApiErrorMessage(err, 'No se pudo desactivar MFA. Verifica tu contraseña y el código.'));
    } finally {
      setMfaSubmitting(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSuccessMsg(null);
    setErrorMsg(null);

    if (newPassword !== confirmPassword) {
      setErrorMsg('La confirmación no coincide con la nueva contraseña.');
      return;
    }
    if (!isPasswordSecure(newPassword)) {
      setErrorMsg('La nueva contraseña no cumple la política: 8 a 100 caracteres, mayúscula, minúscula, número y símbolo.');
      return;
    }
    if (newPassword === currentPassword) {
      setErrorMsg('La nueva contraseña debe ser diferente a la actual.');
      return;
    }

    setIsSubmitting(true);
    try {
      await authService.changePassword(currentPassword, newPassword);
      setSuccessMsg('Contraseña actualizada correctamente.');
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'No se pudo cambiar la contraseña.'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const persistAvatar = async (avatar: string) => {
    if (!user) return;
    setSavingAvatar(true);
    try {
      const res = await authService.updateProfile({
        firstName: user.firstName || user.username,
        lastName: user.lastName || '',
        department: user.department,
        avatar,
      });
      if (res.success && res.data) {
        updateUser({
          avatar: res.data.avatar,
          firstName: res.data.firstName,
          lastName: res.data.lastName,
          fullName: res.data.fullName,
          department: res.data.department,
        });
        setAvatarPreview(res.data.avatar ?? '');
        toast.success('Foto de perfil actualizada.');
      }
    } catch {
      toast.error('No se pudo actualizar la foto de perfil.');
    } finally {
      setSavingAvatar(false);
    }
  };

  const handleAvatarFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      toast.error('Seleccione una imagen válida.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const max = 200;
        const scale = Math.min(1, max / Math.max(img.width, img.height));
        const w = Math.round(img.width * scale);
        const h = Math.round(img.height * scale);
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
        ctx.drawImage(img, 0, 0, w, h);
        persistAvatar(canvas.toDataURL('image/jpeg', 0.85));
      };
      img.src = reader.result as string;
    };
    reader.readAsDataURL(file);
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '24px', width: '100%' }}>
      <PageHeader
        title="Mi Perfil"
        subtitle="Información de la cuenta autenticada y gestión de credenciales."
        icon={<User size={26} />}
        accent="var(--primary)"
        breadcrumbs={[{ label: 'Mi Perfil' }]}
        badges={<Badge variant="role">{user?.username ?? 'Sesión'}</Badge>}
      />

      {/* Datos del perfil */}
      <Card
        title={
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <User size={20} color="var(--primary)" />
            <span>Datos de la Cuenta</span>
          </div>
        }
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: '18px', marginBottom: '18px', flexWrap: 'wrap' }}>
          {avatarPreview ? (
            <img
              src={avatarPreview}
              alt={user?.fullName}
              style={{ width: 80, height: 80, borderRadius: '50%', objectFit: 'cover', border: '3px solid var(--border-light)' }}
            />
          ) : (
            <span className="icon-tile" style={{ width: 80, height: 80, borderRadius: '50%', background: 'var(--primary-glow)', color: 'var(--primary)', fontSize: '1.6rem' }}>
              {user?.firstName?.[0] || user?.username?.[0]?.toUpperCase() || 'U'}
            </span>
          )}
          <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
            <span style={{ fontWeight: 700, color: 'var(--text-main)' }}>{user?.fullName}</span>
            <div style={{ display: 'flex', gap: '10px', alignItems: 'center' }}>
              <label className="ghost-btn" style={{ cursor: 'pointer' }}>
                <ImagePlus size={15} /> {savingAvatar ? 'Guardando...' : 'Cambiar foto'}
                <input type="file" accept="image/*" onChange={handleAvatarFile} style={{ display: 'none' }} />
              </label>
              {avatarPreview && (
                <button type="button" className="link-action" style={{ color: 'var(--status-down-text)' }} onClick={() => persistAvatar('')}>
                  Quitar foto
                </button>
              )}
            </div>
          </div>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(min(220px, 100%), 1fr))', gap: '14px' }}>
          <div>
            <div style={{ fontSize: 'var(--text-xs)', color: 'var(--text-muted)', fontWeight: 700 }}>USUARIO</div>
            <div style={{ fontSize: 'var(--text-base)', color: 'var(--text-main)', marginTop: '4px' }}>{user?.username}</div>
          </div>
          <div>
            <div style={{ fontSize: 'var(--text-xs)', color: 'var(--text-muted)', fontWeight: 700 }}>NOMBRE COMPLETO</div>
            <div style={{ fontSize: 'var(--text-base)', color: 'var(--text-main)', marginTop: '4px' }}>{user?.fullName}</div>
          </div>
          <div>
            <div style={{ fontSize: 'var(--text-xs)', color: 'var(--text-muted)', fontWeight: 700 }}>CORREO</div>
            <div style={{ fontSize: 'var(--text-base)', color: 'var(--text-main)', marginTop: '4px' }}>{user?.email}</div>
          </div>
          <div>
            <div style={{ fontSize: 'var(--text-xs)', color: 'var(--text-muted)', fontWeight: 700 }}>DEPARTAMENTO</div>
            <div style={{ fontSize: 'var(--text-base)', color: 'var(--text-main)', marginTop: '4px' }}>
              {user?.department || '—'}
            </div>
          </div>
        </div>

        <div style={{ marginTop: '18px', display: 'flex', flexWrap: 'wrap', gap: '10px' }}>
          <div className="profile-chip">
            <ShieldCheck size={16} color="var(--primary)" />
            <span><strong>{roles.length}</strong> {roles.length === 1 ? 'rol asignado' : 'roles asignados'}</span>
          </div>
          <div className="profile-chip">
            <KeyRound size={16} color="var(--accent-cyan)" />
            <span><strong>{permissions.length}</strong> {permissions.length === 1 ? 'permiso habilitado' : 'permisos habilitados'}</span>
          </div>
          <div className="profile-chip">
            <CheckCircle2 size={16} color="var(--status-up)" />
            <span>Sesión protegida con JWT</span>
          </div>
        </div>

        <div style={{ marginTop: '18px' }}>
          <div style={{ fontSize: 'var(--text-xs)', color: 'var(--text-muted)', fontWeight: 700, marginBottom: '6px' }}>
            ROLES ASIGNADOS
          </div>
          <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
            {roles.length > 0 ? (
              roles.map((r) => (
                <Badge key={r} variant="primary" size="sm">{r}</Badge>
              ))
            ) : (
              <span style={{ fontSize: 'var(--text-sm)', color: 'var(--text-secondary)' }}>Sin roles</span>
            )}
          </div>
        </div>
      </Card>

      {/* Cambio de contraseña */}
      <Card
        title={
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <Lock size={20} color="var(--accent-cyan)" />
            <span>Cambiar Contraseña</span>
          </div>
        }
        subtitle="La contraseña debe tener entre 8 y 100 caracteres y ser distinta a la actual"
      >
        {successMsg && (
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              padding: '10px 12px',
              marginBottom: '16px',
              borderRadius: 'var(--radius-md)',
              backgroundColor: 'rgba(16, 185, 129, 0.1)',
              border: '1px solid rgba(16, 185, 129, 0.35)',
              color: '#6ee7b7',
              fontSize: 'var(--text-sm)',
            }}
          >
            <CheckCircle2 size={16} />
            <span>{successMsg}</span>
          </div>
        )}

        {errorMsg && (
          <div
            role="alert"
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              padding: '10px 12px',
              marginBottom: '16px',
              borderRadius: 'var(--radius-md)',
              backgroundColor: 'rgba(244, 63, 94, 0.1)',
              border: '1px solid rgba(244, 63, 94, 0.35)',
              color: '#fda4af',
              fontSize: 'var(--text-sm)',
            }}
          >
            <AlertTriangle size={16} />
            <span>{errorMsg}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}>
          <div>
            <label htmlFor="profile-current-password" style={{ fontSize: 'var(--text-xs)', fontWeight: 600, color: 'var(--text-muted)', display: 'block', marginBottom: '6px' }}>
              CONTRASEÑA ACTUAL
            </label>
            <input
              id="profile-current-password"
              type="password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              autoComplete="current-password"
              required
              style={{
                width: '100%',
                backgroundColor: 'var(--bg-app)',
                border: '1px solid var(--border-light)',
                borderRadius: 'var(--radius-md)',
                padding: '9px 12px',
                color: 'var(--text-main)',
                fontSize: 'var(--text-base)',
                fontFamily: 'inherit',
                boxSizing: 'border-box',
              }}
            />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(min(200px, 100%), 1fr))', gap: '14px' }}>
            <div>
              <label htmlFor="profile-new-password" style={{ fontSize: 'var(--text-xs)', fontWeight: 600, color: 'var(--text-muted)', display: 'block', marginBottom: '6px' }}>
                NUEVA CONTRASEÑA
              </label>
              <input
                id="profile-new-password"
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                autoComplete="new-password"
                required
                minLength={8}
                maxLength={PASSWORD_MAX_LENGTH}
                style={{
                  width: '100%',
                  backgroundColor: 'var(--bg-app)',
                  border: '1px solid var(--border-light)',
                  borderRadius: 'var(--radius-md)',
                  padding: '9px 12px',
                  color: 'var(--text-main)',
                  fontSize: 'var(--text-base)',
                  fontFamily: 'inherit',
                  boxSizing: 'border-box',
                }}
              />
            </div>
            <div>
              <label htmlFor="profile-confirm-password" style={{ fontSize: 'var(--text-xs)', fontWeight: 600, color: 'var(--text-muted)', display: 'block', marginBottom: '6px' }}>
                CONFIRMAR NUEVA CONTRASEÑA
              </label>
              <input
                id="profile-confirm-password"
                type="password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                autoComplete="new-password"
                required
                minLength={8}
                maxLength={PASSWORD_MAX_LENGTH}
                style={{
                  width: '100%',
                  backgroundColor: 'var(--bg-app)',
                  border: '1px solid var(--border-light)',
                  borderRadius: 'var(--radius-md)',
                  padding: '9px 12px',
                  color: 'var(--text-main)',
                  fontSize: 'var(--text-base)',
                  fontFamily: 'inherit',
                  boxSizing: 'border-box',
                }}
              />
            </div>
          </div>

          <ul className="password-rules" aria-label="Requisitos de la nueva contraseña">
            {evaluatePassword(newPassword).map((rule) => (
              <li key={rule.id} className={rule.valid ? 'is-valid' : ''}>
                {rule.valid
                  ? <CheckCircle2 size={12} aria-hidden="true" />
                  : <AlertTriangle size={12} aria-hidden="true" />}
                {rule.label}
              </li>
            ))}
          </ul>

          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <Button type="submit" variant="primary" isLoading={isSubmitting}>
              Actualizar Contraseña
            </Button>
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: 'var(--text-xs)', color: 'var(--text-muted)' }}>
              <ShieldCheck size={14} color="var(--status-up)" />
              Cifrada con BCrypt
            </span>
          </div>
        </form>
      </Card>

      {/* Configuración de verificación en dos pasos */}
      <Card
        title={
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <ShieldCheck size={20} color="var(--status-up)" />
            <span>Seguridad</span>
          </div>
        }
        subtitle="Protege tu cuenta con un segundo factor además de la contraseña."
      >
        {mfaStatusError && (
          <div role="alert" className="mfa-alert">
            <AlertTriangle size={16} aria-hidden="true" />
            <span>{mfaStatusError}</span>
            <Button type="button" variant="outline" size="sm" onClick={() => void loadMfaStatus()}>
              Reintentar
            </Button>
          </div>
        )}

        <div className="mfa-status-row">
          <span className="icon-tile" aria-hidden="true" style={{ color: 'var(--status-up)' }}>
            <ShieldCheck size={22} />
          </span>
          <div className="mfa-status-copy">
            <div className="mfa-status-title">
              <strong>Verificación en dos pasos (MFA)</strong>
              {mfaStatusLoading ? (
                <Badge variant="outline" size="sm">Consultando…</Badge>
              ) : mfaEnabled ? (
                <Badge variant="success" size="sm" dot>Activado</Badge>
              ) : (
                <Badge variant="outline" size="sm">Desactivado</Badge>
              )}
            </div>
            <p>
              {mfaEnabled
                ? 'Al iniciar sesión se solicitará un código temporal de tu aplicación autenticadora.'
                : 'Añade una capa adicional de seguridad usando una aplicación autenticadora (TOTP).'}
            </p>
          </div>
          <Button
            type="button"
            variant={mfaEnabled ? 'danger' : 'primary'}
            size="sm"
            leftIcon={<ShieldCheck size={16} />}
            onClick={mfaEnabled ? openMfaDisable : openMfaSetup}
            disabled={mfaStatusLoading || mfaEnabled === null}
          >
            {mfaEnabled ? 'Desactivar MFA' : 'Activar MFA'}
          </Button>
        </div>

        {mfaEnabled === false && (
          <p className="mfa-inline-note">
            <KeyRound size={14} aria-hidden="true" />
            Guarda tus códigos de recuperación en un lugar seguro: son la alternativa si pierdes acceso a la app.
          </p>
        )}
      </Card>

      {mfaModal === 'setup' && (
        <Modal
          title="Activar verificación en dos pasos"
          subtitle="Configura tu aplicación autenticadora y confirma el primer código."
          icon={<ShieldCheck size={20} />}
          onClose={resetMfaModal}
          size="lg"
        >
          {mfaSetupLoading ? (
            <p className="mfa-loading">Generando clave secreta y códigos de recuperación…</p>
          ) : mfaSetup ? (
            <form className="mfa-form" onSubmit={handleConfirmMfa} noValidate>
              <ol className="mfa-steps">
                <li>Abre tu aplicación autenticadora (Google Authenticator, Authy, 1Password…).</li>
                <li>Añade una cuenta nueva y copia la clave secreta o el enlace <code>otpauth</code>.</li>
                <li>Guarda los códigos de recuperación y confirma el código de 6 dígitos.</li>
              </ol>

              <div className="mfa-field">
                <span className="mfa-field-label">Clave secreta</span>
                <div className="mfa-copy-row">
                  <code className="mfa-secret">{mfaSetup.secret}</code>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    leftIcon={<Copy size={14} />}
                    onClick={() => void copyMfaValue(mfaSetup.secret, 'secret')}
                  >
                    {copiedField === 'secret' ? 'Copiado' : 'Copiar'}
                  </Button>
                </div>
              </div>

              <div className="mfa-field">
                <span className="mfa-field-label">Enlace otpauth</span>
                <div className="mfa-copy-row">
                  <code className="mfa-uri">{mfaSetup.otpauthUri}</code>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    leftIcon={<Copy size={14} />}
                    onClick={() => void copyMfaValue(mfaSetup.otpauthUri, 'uri')}
                  >
                    {copiedField === 'uri' ? 'Copiado' : 'Copiar enlace'}
                  </Button>
                </div>
                <p className="field-hint">
                  No se requiere cámara ni QR: pega la clave o el enlace en tu aplicación autenticadora.
                </p>
              </div>

              <div className="mfa-field">
                <div className="mfa-field-head">
                  <span className="mfa-field-label">Códigos de recuperación</span>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    leftIcon={<Copy size={14} />}
                    onClick={() => void copyMfaValue(mfaSetup.recoveryCodes.join('\n'), 'codes')}
                  >
                    {copiedField === 'codes' ? 'Copiado' : 'Copiar códigos'}
                  </Button>
                </div>
                <ul className="mfa-recovery-list">
                  {mfaSetup.recoveryCodes.map((recoveryCode) => (
                    <li key={recoveryCode}><code>{recoveryCode}</code></li>
                  ))}
                </ul>
                <p className="field-hint">
                  Cada código se puede usar una sola vez. Guárdalos fuera de este equipo: no volverán a mostrarse.
                </p>
              </div>

              {mfaModalError && (
                <div role="alert" className="mfa-alert">
                  <AlertTriangle size={16} aria-hidden="true" />
                  <span>{mfaModalError}</span>
                </div>
              )}

              <div className="mfa-field">
                <label className="field-label" htmlFor="mfa-confirm-code">
                  Código de 6 dígitos
                </label>
                <input
                  ref={mfaCodeRef}
                  id="mfa-confirm-code"
                  type="text"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  maxLength={6}
                  pattern="[0-9]{6}"
                  value={mfaCode}
                  onChange={(e) => {
                    setMfaCode(e.target.value.replace(/\D/g, '').slice(0, 6));
                    if (mfaModalError) setMfaModalError(null);
                  }}
                  placeholder="123456"
                  aria-invalid={!!mfaModalError}
                  required
                />
              </div>

              <div className="mfa-modal-actions">
                <Button type="button" variant="secondary" onClick={resetMfaModal} disabled={mfaSubmitting}>
                  Cancelar
                </Button>
                <Button type="submit" variant="primary" isLoading={mfaSubmitting}>
                  Confirmar y activar
                </Button>
              </div>
            </form>
          ) : (
            <div className="mfa-form">
              {mfaModalError && (
                <div role="alert" className="mfa-alert">
                  <AlertTriangle size={16} aria-hidden="true" />
                  <span>{mfaModalError}</span>
                </div>
              )}
              <div className="mfa-modal-actions">
                <Button type="button" variant="secondary" onClick={resetMfaModal}>
                  Cancelar
                </Button>
                <Button type="button" variant="primary" onClick={() => void openMfaSetup()}>
                  Reintentar
                </Button>
              </div>
            </div>
          )}
        </Modal>
      )}

      {mfaModal === 'disable' && (
        <Modal
          title="Desactivar verificación en dos pasos"
          subtitle="Confirma tu identidad para quitar el segundo factor de la cuenta."
          icon={<ShieldCheck size={20} />}
          onClose={resetMfaModal}
        >
          <form className="mfa-form" onSubmit={handleDisableMfa} noValidate>
            <p className="mfa-help">
              Al desactivar MFA, tu cuenta quedará protegida únicamente por la contraseña. Podrás volver a activarlo cuando quieras.
            </p>

            {mfaModalError && (
              <div role="alert" className="mfa-alert">
                <AlertTriangle size={16} aria-hidden="true" />
                <span>{mfaModalError}</span>
              </div>
            )}

            <div className="mfa-field">
              <label className="field-label" htmlFor="mfa-disable-password">
                Contraseña actual
              </label>
              <input
                id="mfa-disable-password"
                type="password"
                autoComplete="current-password"
                value={mfaPassword}
                onChange={(e) => {
                  setMfaPassword(e.target.value);
                  if (mfaModalError) setMfaModalError(null);
                }}
                required
              />
            </div>

            <div className="mfa-field">
              <label className="field-label" htmlFor="mfa-disable-code">
                Código de 6 dígitos
              </label>
              <input
                id="mfa-disable-code"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={6}
                pattern="[0-9]{6}"
                value={mfaCode}
                onChange={(e) => {
                  setMfaCode(e.target.value.replace(/\D/g, '').slice(0, 6));
                  if (mfaModalError) setMfaModalError(null);
                }}
                placeholder="123456"
                aria-invalid={!!mfaModalError}
                required
              />
            </div>

            <div className="mfa-modal-actions">
              <Button type="button" variant="secondary" onClick={resetMfaModal} disabled={mfaSubmitting}>
                Cancelar
              </Button>
              <Button type="submit" variant="danger" isLoading={mfaSubmitting}>
                Desactivar MFA
              </Button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
};
