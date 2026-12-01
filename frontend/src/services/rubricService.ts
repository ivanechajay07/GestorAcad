import api from './api';
import type { ApiResponse } from './healthService';

export interface RubricCriterionDto {
  id?: number;
  evaluationId?: number;
  name: string;
  description?: string | null;
  competency?: string | null;
  weight: number;
  order?: number;
}

export interface CompetencyLevelDto {
  competency: string;
  average: number | null;
  weight: number;
}

export interface RubricEvaluationDto {
  evaluationId: number;
  criteria: RubricCriterionDto[];
  totalWeight: number;
  competencies: CompetencyLevelDto[];
}

export interface RubricCriterionPayload {
  name: string;
  description?: string;
  competency?: string;
  weight: number;
  order?: number;
}

export interface RubricPayload {
  criteria: RubricCriterionPayload[];
}

export interface RubricScorePayload {
  criterionId: number;
  score: number;
}

export interface RubricNotePayload {
  criteria: RubricScorePayload[];
  observation?: string;
}

export interface RubricNoteCriterionDto {
  criterionId: number;
  name: string;
  description?: string | null;
  competency?: string | null;
  weight: number;
  order?: number;
  score: number | null;
}

export interface RubricNoteDto {
  evaluationId: number;
  studentId: number;
  studentCode: string;
  studentName: string;
  criteria: RubricNoteCriterionDto[];
  finalScore: number | null;
  observation?: string | null;
  competencies: CompetencyLevelDto[];
}

export const rubricService = {
  async getTeacherRubric(evaluationId: number): Promise<ApiResponse<RubricEvaluationDto>> {
    const response = await api.get<ApiResponse<RubricEvaluationDto>>(
      `/v1/portal/teacher/evaluations/${evaluationId}/rubric`
    );
    return response.data;
  },

  async saveTeacherRubric(
    evaluationId: number,
    payload: RubricPayload
  ): Promise<ApiResponse<RubricEvaluationDto>> {
    const response = await api.put<ApiResponse<RubricEvaluationDto>>(
      `/v1/portal/teacher/evaluations/${evaluationId}/rubric`,
      payload
    );
    return response.data;
  },

  async getTeacherStudentRubric(
    evaluationId: number,
    studentId: number
  ): Promise<ApiResponse<RubricNoteDto>> {
    const response = await api.get<ApiResponse<RubricNoteDto>>(
      `/v1/portal/teacher/evaluations/${evaluationId}/students/${studentId}/rubric`
    );
    return response.data;
  },

  async saveTeacherStudentRubric(
    evaluationId: number,
    studentId: number,
    payload: RubricNotePayload
  ): Promise<ApiResponse<RubricNoteDto>> {
    const response = await api.put<ApiResponse<RubricNoteDto>>(
      `/v1/portal/teacher/evaluations/${evaluationId}/students/${studentId}/rubric`,
      payload
    );
    return response.data;
  },

  async getMyRubric(evaluationId: number): Promise<ApiResponse<RubricNoteDto>> {
    const response = await api.get<ApiResponse<RubricNoteDto>>(
      `/v1/portal/student/evaluations/${evaluationId}/rubric`
    );
    return response.data;
  },
};
