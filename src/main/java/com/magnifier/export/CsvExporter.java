package com.magnifier.export;

import com.magnifier.engine.Finding;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

/** Exports findings to RFC-4180 CSV (opens directly in Excel). */
public final class CsvExporter {

    static final String[] HEADER = {
            "Category", "Value", "Pattern", "Confidence", "Source", "Host", "Method", "URL", "Count"
    };

    private CsvExporter() {
    }

    public static void export(List<Finding> findings, Writer writer) throws IOException {
        writeRow(writer, HEADER);
        for (Finding f : findings) {
            writeRow(writer, new String[]{
                    f.getCategory().name(),
                    f.getValue(),
                    f.getPatternName(),
                    f.getConfidence().name(),
                    f.getSource().name(),
                    f.getHost(),
                    f.getMethod(),
                    f.getUrl(),
                    Integer.toString(f.getCount())
            });
        }
        writer.flush();
    }

    private static void writeRow(Writer writer, String[] fields) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(quote(fields[i]));
        }
        sb.append("\r\n");
        writer.write(sb.toString());
    }

    private static String quote(String field) {
        String s = field == null ? "" : field;
        boolean needsQuote = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
        if (!needsQuote) {
            return s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
