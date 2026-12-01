import api from './api';
import type { ApiResponse } from './healthService';

export interface LoginPayload {
  usernameOrEmail: string;
  password: string;
}

export interface AuthUser {
  id: number;
  username: string;
  email: string;
  firstName: string;
  lastName: string;
  fullName: string;
  phone?: string;
  department?: string;
  avatar?: string;
  active: boolean;
  accountLocked: boolean;
  roles: string[];
  permissions: string[];
}

export interface ProfileUpdatePayload {
  firstName: string;
  lastName: string;
  phone?: string;
  department?: string;
  avatar?: string;
}

export interface LoginResponse {
  /** Ausente cuando el backend responde con un desafío MFA. */
  token?: string;
  tokenType: string;
  expiresIn: number;
  /** Se mantiene por compatibilidad; el refresh real viaja en una cookie HttpOnly. */
  refreshToken: string;
  refreshExpiresIn: number;
  user: AuthUser;
  roles: string[];
  permissions: string[];
  /** El login requiere completar la verificación en dos pasos. */
  mfaRequired?: boolean;
  /** Token temporal que identifica el desafío MFA. */
  mfaToken?: string;
}

export interface MfaStatusDto {
  enabled: boolean;
}

export interface MfaSetupDto {
  secret: string;
  otpauthUri: string;
  recoveryCodes: string[];
}

export interface ForgotPasswordRequest {
  email: string;
}

export interface ResetPasswordRequest {
  token: string;
  nuevaContrasena: string;
}

export const authService = {
  async login(payload: LoginPayload): Promise<ApiResponse<LoginResponse>> {
    const response = await api.post<ApiResponse<LoginResponse>>('/v1/auth/login', payload);
    return response.data;
  },

  /** Completa el desafío MFA y devuelve la sesión completa. */
  async verifyMfa(mfaToken: string, code: string): Promise<ApiResponse<LoginResponse>> {
    const response = await api.post<ApiResponse<LoginResponse>>('/v1/auth/mfa/verify', {
      mfaToken,
      code,
    });
    return response.data;
  },

  /** Indica si la cuenta autenticada tiene la verificación en dos pasos activa. */
  async getMfaStatus(): Promise<ApiResponse<MfaStatusDto>> {
    const response = await api.get<ApiResponse<MfaStatusDto>>('/v1/auth/mfa/status');
    return response.data;
  },

  /** Inicia la configuración de MFA; queda pendiente de confirmación. */
  async setupMfa(): Promise<ApiResponse<MfaSetupDto>> {
    const response = await api.post<ApiResponse<MfaSetupDto>>('/v1/auth/mfa/setup');
    return response.data;
  },

  /** Confirma el código TOTP y activa MFA en la cuenta. */
  async confirmMfa(code: string): Promise<ApiResponse<MfaStatusDto>> {
    const response = await api.post<ApiResponse<MfaStatusDto>>('/v1/auth/mfa/confirm', { code });
    return response.data;
  },

  /** Desactiva MFA tras validar la contraseña y el código actual. */
  async disableMfa(password: string, code: string): Promise<ApiResponse<MfaStatusDto>> {
    const response = await api.post<ApiResponse<MfaStatusDto>>('/v1/auth/mfa/disable', {
      password,
      code,
    });
    return response.data;
  },

  /** Cierra la sesión y revoca la cookie HttpOnly de refresco. */
  async logout(): Promise<ApiResponse<null>> {
    const response = await api.post<ApiResponse<null>>('/v1/auth/logout');
    return response.data;
  },

  /** Renueva el acceso usando la cookie HttpOnly; no requiere token en el cuerpo. */
  async refresh(): Promise<ApiResponse<LoginResponse>> {
    const response = await api.post<ApiResponse<LoginResponse>>('/v1/auth/refresh', {});
    return response.data;
  },

  /** Solicita el envío de instrucciones de recuperación (respuesta genérica). */
  async forgotPassword(email: string): Promise<ApiResponse<null>> {
    const payload: ForgotPasswordRequest = { email };
    const response = await api.post<ApiResponse<null>>('/v1/auth/forgot-password', payload);
    return response.data;
  },

  /** Restablece la contraseña con el token recibido por correo. */
  async resetPassword(token: string, nuevaContrasena: string): Promise<ApiResponse<null>> {
    const payload: ResetPasswordRequest = { token, nuevaContrasena };
    const response = await api.post<ApiResponse<null>>('/v1/auth/reset-password', payload);
    return response.data;
  },

  async getProfile(): Promise<ApiResponse<AuthUser>> {
    const response = await api.get<ApiResponse<AuthUser>>('/v1/auth/me');
    return response.data;
  },

  async changePassword(currentPassword: string, newPassword: string): Promise<ApiResponse<null>> {
    const response = await api.post<ApiResponse<null>>('/v1/auth/change-password', {
      currentPassword,
      newPassword,
    });
    return response.data;
  },

  async updateProfile(payload: ProfileUpdatePayload): Promise<ApiResponse<AuthUser>> {
    const response = await api.put<ApiResponse<AuthUser>>('/v1/auth/profile', payload);
    return response.data;
  },

  async heartbeat(): Promise<ApiResponse<null>> {
    const response = await api.post<ApiResponse<null>>('/v1/auth/heartbeat');
    return response.data;
  },
};
