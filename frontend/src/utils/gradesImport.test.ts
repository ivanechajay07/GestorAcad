import { describe, expect, it } from 'vitest';
import { parseGradesCsv, previewGradesImport } from './gradesImport';

describe('parseGradesCsv', () => {
  it('lee una planilla con cabecera y cuatro columnas', () => {
    const result = parseGradesCsv(
      [
        'Código,Estudiante,Nota,Observación',
        '2023-010482,"Vega, Lucía",16.5,"Buen desempeño"',
        '2022-020914,Rodrigo Mendoza,12,',
      ].join('\n'),
      20
    );

    expect(result.errors).toEqual([]);
    expect(result.rows).toEqual([
      { code: '2023-010482', score: 16.5, observation: 'Buen desempeño' },
      { code: '2022-020914', score: 12, observation: '' },
    ]);
  });

  it('acepta tres columnas, punto y coma y coma decimal', () => {
    const result = parseGradesCsv('2023-010482;15,5;Participó en clase', 20);

    expect(result.errors).toEqual([]);
    expect(result.rows).toEqual([
      { code: '2023-010482', score: 15.5, observation: 'Participó en clase' },
    ]);
  });

  it('informa notas fuera de rango, códigos repetidos y filas incompletas', () => {
    const result = parseGradesCsv(
      [
        '2023-010482,25',
        '2023-010482,15',
        '2022-020914',
        '2024-010115,abc',
      ].join('\n'),
      20
    );

    expect(result.rows).toEqual([]);
    expect(result.errors).toHaveLength(4);
    expect(result.errors[0]).toContain('entre 0 y 20');
    expect(result.errors[1]).toContain('repetido');
    expect(result.errors[2]).toContain('al menos código y nota');
    expect(result.errors[3]).toContain('no es válida');
  });

  it('devuelve un error cuando no hay contenido', () => {
    expect(parseGradesCsv('   ').errors[0]).toContain('vacío');
  });
});

describe('previewGradesImport', () => {
  const students = [
    {
      studentId: 1,
      studentCode: '2023-010482',
      studentName: 'Lucía Vega',
      score: 14,
      observation: 'Participó',
    },
    {
      studentId: 2,
      studentCode: '2022-020914',
      studentName: 'Rodrigo Mendoza',
      score: null,
      observation: null,
    },
  ];

  it('cruza códigos sin distinguir mayúsculas y conserva la nota anterior', () => {
    const result = previewGradesImport(
      ['2023-010482,16.5,Mejoró', '2022-020914,12'].join('\n'),
      20,
      students
    );

    expect(result.errors).toEqual([]);
    expect(result.rows).toHaveLength(2);
    expect(result.rows[0]).toMatchObject({
      studentId: 1,
      studentCode: '2023-010482',
      studentName: 'Lucía Vega',
      score: 16.5,
      previousScore: 14,
      previousObservation: 'Participó',
    });
    expect(result.rows[1]).toMatchObject({
      studentId: 2,
      score: 12,
      previousScore: null,
    });
  });

  it('separa códigos desconocidos de las filas válidas', () => {
    const result = previewGradesImport(
      ['9999-000001,15', '2023-010482,17'].join('\n'),
      20,
      students
    );

    expect(result.rows).toHaveLength(1);
    expect(result.unknownCodes).toEqual(['9999-000001']);
    expect(result.errors[0]).toContain('no pertenece a esta evaluación');
  });

  it('propaga errores de formato y respeta el máximo de la evaluación', () => {
    const result = previewGradesImport('2023-010482,25', 20, students);

    expect(result.rows).toEqual([]);
    expect(result.errors[0]).toContain('entre 0 y 20');
  });
});
