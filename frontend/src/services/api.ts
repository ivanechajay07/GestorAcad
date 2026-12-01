import axios from 'axios';
import type { InternalAxiosRequestConfig } from 'axios';
import { tokenStorage } from './tokenStorage';

// Instancia base de Axios con interceptores configurados para JWT y manejo de errores
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api';

export const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  // Necesario para enviar y recibir la cookie HttpOnly de refresco.
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

interface ConfiguracionReintentable extends InternalAxiosRequestConfig {
  _reintentado?: boolean;
}

interface RespuestaRefresh {
  success?: boolean;
  data?: {
    token?: string;
  };
}

// Interceptor de Peticiones: inyecta el token Bearer vigente
api.interceptors.request.use(
  (config) => {
    const token = tokenStorage.getAccessToken();
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    if (config.data instanceof FormData) {
      // El navegador debe generar el boundary de multipart automáticamente.
      config.headers.delete('Content-Type');
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Una sola renovación simultánea (single-flight): evita múltiples refresh en paralelo
let renovacionEnCurso: Promise<string | null> | null = null;

/**
 * Renueva el token de acceso usando la cookie HttpOnly de refresco.
 *
 * No se envía ningún token en el cuerpo ni se lee del almacenamiento: la cookie
 * viaja automáticamente gracias a `withCredentials`. Si la renovación falla se
 * limpia la sesión local y se devuelve `null`.
 */
export const renovarTokenAcceso = (): Promise<string | null> => {
  if (renovacionEnCurso) {
    return renovacionEnCurso;
  }

  const peticion = axios
    // Se usa axios directo para no interceptar la propia llamada de refresh.
    .post<RespuestaRefresh>(`${API_BASE_URL}/v1/auth/refresh`, {}, { withCredentials: true })
    .then((respuesta) => {
      const datos = respuesta.data?.data;
      if (!respuesta.data?.success || !datos?.token) {
        tokenStorage.clear();
        return null;
      }
      tokenStorage.saveTokens(datos.token, undefined, tokenStorage.isPersistent());
      window.dispatchEvent(new CustomEvent('gestoracad:token-renovado', { detail: datos.token }));
      return datos.token;
    })
    .catch(() => {
      tokenStorage.clear();
      return null;
    });

  renovacionEnCurso = peticion;
  void peticion.finally(() => {
    renovacionEnCurso = null;
  });
  return peticion;
};

const cerrarSesionLocal = (): void => {
  tokenStorage.clear();
  if (!window.location.pathname.startsWith('/login')) {
    window.location.href = '/login';
  }
};

// Interceptor de Respuestas: ante un 401 intenta renovar una vez y reintenta;
// si la renovación falla, limpia la sesión y redirige al login.
api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const status = error.response?.status;
    const original = error.config as ConfiguracionReintentable | undefined;
    const url = original?.url ?? '';
    const esEndpointAutenticacion =
      url.includes('/auth/login') ||
      url.includes('/auth/mfa/verify') ||
      url.includes('/auth/mfa/confirm') ||
      url.includes('/auth/mfa/disable') ||
      url.includes('/auth/refresh') ||
      url.includes('/auth/logout') ||
      url.includes('/auth/forgot-password') ||
      url.includes('/auth/reset-password');

    if (status === 401 && original && !esEndpointAutenticacion) {
      if (!original._reintentado) {
        original._reintentado = true;
        const nuevoToken = await renovarTokenAcceso();
        if (nuevoToken) {
          original.headers.Authorization = `Bearer ${nuevoToken}`;
          return api(original);
        }
      }
      cerrarSesionLocal();
    }

    return Promise.reject(error);
  }
);

export default api;
