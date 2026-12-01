import type { APIRequestContext } from '@playwright/test';

const API_BASE_URL =
  process.env.E2E_API_URL ??
  (process.env.CI ? 'http://localhost:8080/api/v1' : 'http://localhost:8094/api/v1');

interface ApiResult<T> {
  status: number;
  data: T | null;
}

interface LoginData {
  token: string;
}

interface StudentRow {
  id: number;
  code: string;
}

interface EnrollmentRow {
  studentId: number;
  sectionId: number;
  active?: boolean;
}

interface EvaluationRow {
  id: number;
}

const call = async <T>(
  path: string,
  options: { method?: string; token?: string; data?: unknown } = {}
): Promise<ApiResult<T>> => {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: options.method ?? 'GET',
    headers: {
      ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
      ...(options.data !== undefined ? { 'Content-Type': 'application/json' } : {}),
    },
    body: options.data === undefined ? undefined : JSON.stringify(options.data),
  });
  const text = await response.text();
  let payload: { data?: T } | null = null;
  try {
    payload = text ? JSON.parse(text) : null;
  } catch {
    payload = null;
  }
  return { status: response.status, data: payload?.data ?? null };
};

const login = async (username: string, password: string): Promise<string | null> => {
  const result = await call<LoginData>('/auth/login', {
    method: 'POST',
    data: { usernameOrEmail: username, password },
  });
  return result.status === 200 && result.data?.token ? result.data.token : null;
};

/**
 * Prepara el mínimo de datos que necesitan las pruebas E2E sobre una base
 * recién inicializada por `database/*.sql`:
 * - Lucía matriculada en MAT-101-A.
 * - Al menos dos evaluaciones en la sección para el selector del docente.
 *
 * Es idempotente: en una demo ya sembrada no modifica nada.
 */
export default async function globalSetup(_request: APIRequestContext): Promise<void> {
  const adminToken = await login('admin', 'gestor123');
  const teacherToken = await login('carlos', 'docente123');
  if (!adminToken || !teacherToken) {
    console.warn('[e2e] No se pudo iniciar sesión para preparar datos opcionales.');
    return;
  }

  const students = await call<StudentRow[]>('/students', { token: adminToken });
  const lucia = students.data?.find((student) => student.code === '2023-010482');
  if (!lucia) {
    console.warn('[e2e] No se encontró a Lucía; se omite el seed de matrícula.');
    return;
  }

  const enrollments = await call<EnrollmentRow[]>('/enrollments', { token: adminToken });
  const hasActiveEnrollment = Boolean(
    enrollments.data?.some(
      (enrollment) =>
        enrollment.studentId === lucia.id
        && enrollment.sectionId === 1
        && enrollment.active !== false
    )
  );

  if (!hasActiveEnrollment) {
    const created = await call('/enrollments', {
      method: 'POST',
      token: adminToken,
      data: {
        studentId: lucia.id,
        sectionId: 1,
        enrollmentDate: new Date().toISOString().slice(0, 10),
        status: 'MATRICULADO',
      },
    });
    if (created.status !== 200 && created.status !== 201) {
      console.warn(`[e2e] No se pudo matricular a Lucía (HTTP ${created.status}).`);
    }
  }

  const evaluations = await call<EvaluationRow[]>('/portal/teacher/sections/1/evaluations', {
    token: teacherToken,
  });
  const existing = evaluations.data?.length ?? 0;
  for (let index = existing; index < 2; index += 1) {
    const created = await call('/portal/teacher/sections/1/evaluations', {
      method: 'POST',
      token: teacherToken,
      data: {
        name: `E2E Práctica ${index + 1}`,
        type: 'PRACTICA',
        weight: 20,
        maxScore: 20,
        date: new Date().toISOString().slice(0, 10),
        published: true,
      },
    });
    if (created.status !== 200 && created.status !== 201) {
      // Si la sección ya tiene evaluaciones con peso completo, no es un fallo:
      // las pruebas existentes seguirán usando las evaluaciones disponibles.
      console.warn(`[e2e] No se pudo crear evaluación de apoyo (HTTP ${created.status}).`);
      break;
    }
  }
}
