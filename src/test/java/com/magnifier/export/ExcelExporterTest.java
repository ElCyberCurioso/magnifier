package com.magnifier.export;

import com.magnifier.engine.Category;
import com.magnifier.engine.Confidence;
import com.magnifier.engine.Finding;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExcelExporterTest {

    @Test
    void writesSummaryAndPerCategorySheets() throws Exception {
        List<Finding> findings = List.of(
                new Finding(Category.URL, "https://a/", "Absolute URL", Confidence.LOW,
                        Finding.Source.RESPONSE, "a", "GET", "https://a/"),
                new Finding(Category.API_KEY, "AKIA0000000000000000", "AWS Access Key ID", Confidence.HIGH,
                        Finding.Source.RESPONSE, "a", "GET", "https://a/app.js"));

        File tmp = Files.createTempFile("magnifier", ".xlsx").toFile();
        tmp.deleteOnExit();
        ExcelExporter.export(findings, tmp);

        try (Workbook wb = WorkbookFactory.create(tmp)) {
            Sheet all = wb.getSheet("All");
            assertNotNull(all, "All sheet missing");
            // header row + 2 data rows -> last row index 2
            assertEquals(2, all.getLastRowNum());
            assertEquals("Category", all.getRow(0).getCell(0).getStringCellValue());

            assertNotNull(wb.getSheet("URL"), "URL sheet missing");
            assertNotNull(wb.getSheet("API_KEY"), "API_KEY sheet missing");
            assertNull(wb.getSheet("PII"), "PII sheet should be absent (no findings)");
        }
    }
}
