package com.magnifier.export;

import com.magnifier.engine.Category;
import com.magnifier.engine.Confidence;
import com.magnifier.engine.Finding;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvExporterTest {

    @Test
    void writesHeaderAndOneRowPerFinding() throws Exception {
        List<Finding> findings = List.of(
                new Finding(Category.URL, "https://a/", "Absolute URL", Confidence.LOW,
                        Finding.Source.RESPONSE, "a", "GET", "https://a/"),
                new Finding(Category.PII, "x@y.com", "Email Address", Confidence.MEDIUM,
                        Finding.Source.REQUEST, "a", "POST", "https://a/login"));
        StringWriter sw = new StringWriter();
        CsvExporter.export(findings, sw);

        String[] lines = sw.toString().split("\r\n|\n");
        assertTrue(lines[0].startsWith("Category,Value,Pattern,Confidence,Source,Host,Method,URL,Count"));
        // header + 2 data rows
        assertEquals(3, lines.length);
    }

    @Test
    void quotesFieldsContainingCommaAndQuote() throws Exception {
        Finding f = new Finding(Category.CUSTOM, "a,b\"c", "rule", Confidence.HIGH,
                Finding.Source.RESPONSE, "h", "GET", "u");
        StringWriter sw = new StringWriter();
        CsvExporter.export(List.of(f), sw);

        String out = sw.toString();
        // value becomes "a,b""c" (quotes doubled, whole field quoted)
        assertTrue(out.contains("\"a,b\"\"c\""), "value not RFC-4180 quoted: " + out);
    }
}
