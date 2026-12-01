package com.gestoracad.service;

import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.service.impl.GeneradorLibroNotasExcel;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneradorLibroNotasExcelTest {

    private final GeneradorLibroNotasExcel generator = new GeneradorLibroNotasExcel();

    @Test
    void generaUnXlsxConEncabezadosYNotas() throws Exception {
        DtoLibroNotas book = book();

        byte[] bytes = generator.generate(book);

        assertTrue(bytes.length > 0);
        assertEquals('P', bytes[0]);
        assertEquals('K', bytes[1]);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("Libreta");
            assertEquals("Libreta", sheet.getSheetName());
            assertEquals("Código", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("Estudiante", sheet.getRow(3).getCell(1).getStringCellValue());
            assertTrue(sheet.getRow(3).getCell(2).getStringCellValue().contains("Práctica 1"));
            assertEquals(15.5, sheet.getRow(4).getCell(2).getNumericCellValue(), 0.001);
            assertEquals(15.5, sheet.getRow(4).getCell(3).getNumericCellValue(), 0.001);
            Row student = sheet.getRow(4);
            assertEquals("Lucía Vega", student.getCell(1).getStringCellValue());
            assertEquals("Aprobado", student.getCell(4).getStringCellValue());
            assertEquals("1/1", student.getCell(5).getStringCellValue());
        }
    }

    @Test
    void generaUnNombreDeArchivoSeguro() {
        assertEquals("libreta_MAT-101-A_2026-II.xlsx", generator.filename(book()));
    }

    private static DtoLibroNotas book() {
        DtoLibroNotas book = new DtoLibroNotas();
        book.setCourseCode("MAT-101");
        book.setCourseName("Matemática I");
        book.setSectionCode("A");
        book.setPeriodCode("2026-II");
        book.setActaStatus("ABIERTA");
        book.setTotalWeight(new BigDecimal("100"));
        book.setMinimumGrade(new BigDecimal("12"));

        DtoLibroNotas.EvaluacionLibro evaluation = new DtoLibroNotas.EvaluacionLibro();
        evaluation.setId(10L);
        evaluation.setName("Práctica 1");
        evaluation.setWeight(new BigDecimal("100"));
        evaluation.setMaxScore(new BigDecimal("20"));
        evaluation.setPublished(true);
        book.getEvaluations().add(evaluation);

        DtoLibroNotas.FilaLibro student = new DtoLibroNotas.FilaLibro();
        student.setStudentId(1L);
        student.setStudentCode("2023-010482");
        student.setStudentName("Lucía Vega");
        student.setAverage(new BigDecimal("15.50"));
        student.setApproved(true);
        student.setGradedCount(1);
        student.setPendingCount(0);
        student.setComplete(true);
        student.setHasGrades(true);
        DtoLibroNotas.CeldaNota cell = new DtoLibroNotas.CeldaNota();
        cell.setEvaluationId(10L);
        cell.setScore(new BigDecimal("15.50"));
        cell.setGraded(true);
        student.getGrades().add(cell);
        book.getStudents().add(student);
        book.setStudentCount(1);
        book.setEvaluationCount(1);
        return book;
    }
}
