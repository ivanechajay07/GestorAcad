package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoLibroNotas;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDataFormat;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Genera el libro de notas consolidado en formato XLSX con encabezados,
 * panel congelado, formato numérico y estado por estudiante.
 */
@Component
public class GeneradorLibroNotasExcel {

    private static final String CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    public String contentType() {
        return CONTENT_TYPE;
    }

    public String filename(DtoLibroNotas book) {
        String base = "libreta_" + book.getCourseCode() + "-" + book.getSectionCode()
                + "_" + book.getPeriodCode();
        return base.replaceAll("[^a-zA-Z0-9._-]+", "_") + ".xlsx";
    }

    public byte[] generate(DtoLibroNotas book) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Libreta");
            Styles styles = new Styles(workbook);

            int evaluationCount = book.getEvaluations().size();
            int lastColumn = 2 + evaluationCount + 2;

            writeTitle(sheet, styles, book, lastColumn);
            writeMetadata(sheet, styles, book);
            int headerRowIndex = 3;
            writeHeader(sheet, styles, book, headerRowIndex);
            int lastRow = writeStudents(sheet, styles, book, headerRowIndex + 1);

            sheet.createFreezePane(2, headerRowIndex + 1);
            if (lastRow > headerRowIndex) {
                sheet.setAutoFilter(new CellRangeAddress(headerRowIndex, lastRow, 0, lastColumn));
            }
            sheet.setColumnWidth(0, 16 * 256);
            sheet.setColumnWidth(1, 34 * 256);
            for (int index = 2; index < 2 + evaluationCount; index++) {
                sheet.setColumnWidth(index, 15 * 256);
            }
            sheet.setColumnWidth(2 + evaluationCount, 13 * 256);
            sheet.setColumnWidth(3 + evaluationCount, 15 * 256);
            sheet.setColumnWidth(4 + evaluationCount, 13 * 256);
            sheet.getRow(headerRowIndex).setHeightInPoints(34);

            workbook.write(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo generar el libro de notas en Excel", ex);
        }
    }

    private void writeTitle(Sheet sheet, Styles styles, DtoLibroNotas book, int lastColumn) {
        Row row = sheet.createRow(0);
        row.setHeightInPoints(26);
        Cell cell = row.createCell(0);
        cell.setCellValue("Libro de notas · " + book.getCourseCode() + "-" + book.getSectionCode()
                + " · " + book.getPeriodCode());
        cell.setCellStyle(styles.title);
        if (lastColumn > 0) {
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, lastColumn));
        }
    }

    private void writeMetadata(Sheet sheet, Styles styles, DtoLibroNotas book) {
        writeMetaRow(sheet, styles, 1, List.of(
                "Curso", book.getCourseCode() + " · " + book.getCourseName(),
                "Sección", book.getSectionCode(),
                "Periodo", book.getPeriodCode()));
        writeMetaRow(sheet, styles, 2, List.of(
                "Acta", book.getActaStatus(),
                "Peso total", decimal(book.getTotalWeight()) + " %",
                "Mínimo aprobatorio", decimal(book.getMinimumGrade())));
    }

    private void writeMetaRow(Sheet sheet, Styles styles, int rowIndex, List<String> values) {
        Row row = sheet.createRow(rowIndex);
        for (int index = 0; index < values.size(); index += 2) {
            Cell label = row.createCell(index);
            label.setCellValue(values.get(index));
            label.setCellStyle(styles.metaLabel);
            Cell value = row.createCell(index + 1);
            value.setCellValue(values.get(index + 1));
            value.setCellStyle(styles.metaValue);
        }
    }

    private void writeHeader(Sheet sheet, Styles styles, DtoLibroNotas book, int rowIndex) {
        Row row = sheet.createRow(rowIndex);
        int column = 0;
        headerCell(row, column++, "Código", styles);
        headerCell(row, column++, "Estudiante", styles);
        for (DtoLibroNotas.EvaluacionLibro evaluation : book.getEvaluations()) {
            String title = evaluation.getName() + "\n" + decimal(evaluation.getWeight()) + "%"
                    + (evaluation.isPublished() ? "" : " · NO PUBLICADA");
            headerCell(row, column++, title, styles);
        }
        headerCell(row, column++, "Promedio", styles);
        headerCell(row, column, "Estado", styles);
        headerCell(row, column + 1, "Calificadas", styles);
    }

    private void headerCell(Row row, int column, String value, Styles styles) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(styles.header);
    }

    private int writeStudents(Sheet sheet, Styles styles, DtoLibroNotas book, int startRow) {
        int rowIndex = startRow;
        for (DtoLibroNotas.FilaLibro student : book.getStudents()) {
            Row row = sheet.createRow(rowIndex);
            CellStyle base = rowIndex % 2 == 0 ? styles.cellAlt : styles.cell;
            Cell code = row.createCell(0);
            code.setCellValue(student.getStudentCode());
            code.setCellStyle(base);
            Cell name = row.createCell(1);
            name.setCellValue(student.getStudentName());
            name.setCellStyle(base);

            int column = 2;
            for (DtoLibroNotas.CeldaNota grade : student.getGrades()) {
                Cell cell = row.createCell(column++);
                if (grade.getScore() != null) {
                    cell.setCellValue(grade.getScore().doubleValue());
                    cell.setCellStyle(styles.score);
                } else {
                    cell.setCellStyle(base);
                }
            }

            Cell average = row.createCell(column++);
            if (student.getAverage() != null) {
                average.setCellValue(student.getAverage().doubleValue());
                average.setCellStyle(styles.average);
            } else {
                average.setCellStyle(base);
            }

            Cell status = row.createCell(column++);
            status.setCellValue(statusLabel(student));
            status.setCellStyle(Boolean.TRUE.equals(student.getApproved())
                    ? styles.approved
                    : Boolean.FALSE.equals(student.getApproved())
                        ? styles.failed
                        : base);

            Cell graded = row.createCell(column);
            graded.setCellValue(student.getGradedCount() + "/" + book.getEvaluations().size());
            graded.setCellStyle(base);
            rowIndex++;
        }
        return rowIndex - 1;
    }

    private String statusLabel(DtoLibroNotas.FilaLibro student) {
        if (student.getAverage() == null) return "Sin nota";
        return Boolean.TRUE.equals(student.getApproved()) ? "Aprobado" : "Desaprobado";
    }

    private String decimal(BigDecimal value) {
        if (value == null) return "";
        return value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static final class Styles {
        private final CellStyle title;
        private final CellStyle header;
        private final CellStyle metaLabel;
        private final CellStyle metaValue;
        private final CellStyle cell;
        private final CellStyle cellAlt;
        private final CellStyle score;
        private final CellStyle average;
        private final CellStyle approved;
        private final CellStyle failed;

        private Styles(XSSFWorkbook workbook) {
            XSSFFont titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
            title = workbook.createCellStyle();
            title.setFont(titleFont);

            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            XSSFCellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(new byte[]{37, 99, (byte) 235}, null));
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setWrapText(true);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            header = headerStyle;

            Font metaFont = workbook.createFont();
            metaFont.setBold(true);
            metaLabel = workbook.createCellStyle();
            metaLabel.setFont(metaFont);
            metaLabel.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            metaLabel.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            metaValue = workbook.createCellStyle();

            cell = workbook.createCellStyle();
            cell.setBorderBottom(BorderStyle.HAIR);

            cellAlt = workbook.createCellStyle();
            cellAlt.cloneStyleFrom(cell);
            cellAlt.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            cellAlt.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFDataFormat format = workbook.createDataFormat();
            score = workbook.createCellStyle();
            score.cloneStyleFrom(cell);
            score.setDataFormat(format.getFormat("0.00"));
            score.setAlignment(HorizontalAlignment.CENTER);

            XSSFFont averageFont = workbook.createFont();
            averageFont.setBold(true);
            average = workbook.createCellStyle();
            average.cloneStyleFrom(score);
            average.setFont(averageFont);

            XSSFFont approvedFont = workbook.createFont();
            approvedFont.setColor(IndexedColors.GREEN.getIndex());
            approvedFont.setBold(true);
            approved = workbook.createCellStyle();
            approved.cloneStyleFrom(cell);
            approved.setFont(approvedFont);
            approved.setAlignment(HorizontalAlignment.CENTER);

            XSSFFont failedFont = workbook.createFont();
            failedFont.setColor(IndexedColors.RED.getIndex());
            failedFont.setBold(true);
            failed = workbook.createCellStyle();
            failed.cloneStyleFrom(cell);
            failed.setFont(failedFont);
            failed.setAlignment(HorizontalAlignment.CENTER);
        }
    }
}
