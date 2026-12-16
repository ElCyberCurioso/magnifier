package com.magnifier.export;

import com.magnifier.engine.Category;
import com.magnifier.engine.Finding;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

/** Exports findings to an .xlsx workbook: an "All" summary sheet plus one sheet per populated category. */
public final class ExcelExporter {

    private static final String[] HEADER = CsvExporter.HEADER;

    private ExcelExporter() {
    }

    public static void export(List<Finding> findings, File file) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CellStyle headerStyle = headerStyle(wb);

            Sheet all = wb.createSheet("All");
            writeSheet(all, findings, headerStyle);

            for (Category cat : Category.values()) {
                List<Finding> subset = findings.stream()
                        .filter(f -> f.getCategory() == cat)
                        .toList();
                if (subset.isEmpty()) {
                    continue;
                }
                Sheet sheet = wb.createSheet(cat.name());
                writeSheet(sheet, subset, headerStyle);
            }

            try (FileOutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
        }
    }

    private static CellStyle headerStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private static void writeSheet(Sheet sheet, List<Finding> findings, CellStyle headerStyle) {
        Row header = sheet.createRow(0);
        for (int c = 0; c < HEADER.length; c++) {
            Cell cell = header.createCell(c);
            cell.setCellValue(HEADER[c]);
            cell.setCellStyle(headerStyle);
        }
        int r = 1;
        for (Finding f : findings) {
            Row row = sheet.createRow(r++);
            row.createCell(0).setCellValue(f.getCategory().name());
            row.createCell(1).setCellValue(f.getValue());
            row.createCell(2).setCellValue(f.getPatternName());
            row.createCell(3).setCellValue(f.getConfidence().name());
            row.createCell(4).setCellValue(f.getSource().name());
            row.createCell(5).setCellValue(f.getHost());
            row.createCell(6).setCellValue(f.getMethod());
            row.createCell(7).setCellValue(f.getUrl());
            row.createCell(8).setCellValue(f.getCount());
        }
        for (int c = 0; c < HEADER.length; c++) {
            sheet.autoSizeColumn(c);
        }
    }
}
