package com.finora.report;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight, dependency-free PDF 1.4 document builder for Finora financial report exports (FR-10-005).
 * Produces valid multi-page A4 PDF files readable in Chrome, Safari, Firefox, Preview, and Adobe Reader.
 */
public final class SimplePdfBuilder {

    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final int MARGIN_X = 42;
    private static final int LINES_PER_PAGE = 46;

    private SimplePdfBuilder() {}

    public static byte[] buildReport(String title, String subtitle, List<String> lines) {
        List<List<String>> pages = new ArrayList<>();
        List<String> allLines = new ArrayList<>();
        allLines.add(title);
        allLines.add(subtitle);
        allLines.add("-".repeat(88));
        allLines.addAll(lines);

        for (int i = 0; i < allLines.size(); i += LINES_PER_PAGE) {
            pages.add(allLines.subList(i, Math.min(i + LINES_PER_PAGE, allLines.size())));
        }
        if (pages.isEmpty()) {
            pages.add(List.of(title, subtitle));
        }

        // Object numbering:
        // 1: Catalog, 2: Pages, 3: Font (Courier for crisp tabular alignment),
        // then for each page p: (4 + 2*p) = Page, (5 + 2*p) = Content stream
        int numPages = pages.size();
        List<String> objects = new ArrayList<>();

        objects.add("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        StringBuilder kids = new StringBuilder();
        for (int p = 0; p < numPages; p++) {
            kids.append(4 + 2 * p).append(" 0 R ");
        }
        objects.add("2 0 obj\n<< /Type /Pages /Kids [ " + kids + "] /Count " + numPages + " >>\nendobj\n");
        objects.add("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n");

        for (int p = 0; p < numPages; p++) {
            int pageObjNum = 4 + 2 * p;
            int contentObjNum = 5 + 2 * p;

            objects.add(pageObjNum + " 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "
                    + PAGE_WIDTH + " " + PAGE_HEIGHT
                    + "] /Resources << /Font << /F1 3 0 R >> >> /Contents "
                    + contentObjNum + " 0 R >>\nendobj\n");

            StringBuilder stream = new StringBuilder();
            stream.append("BT\n/F1 10 Tf\n");
            int y = PAGE_HEIGHT - 50;
            for (String line : pages.get(p)) {
                String safe = escapePdf(line.length() > 92 ? line.substring(0, 92) : line);
                stream.append("1 0 0 1 ").append(MARGIN_X).append(" ").append(y).append(" Tm (")
                        .append(safe).append(") Tj\n");
                y -= 16;
            }
            stream.append("ET\n");
            byte[] streamBytes = stream.toString().getBytes(StandardCharsets.ISO_8859_1);
            objects.add(contentObjNum + " 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n"
                    + stream + "endstream\nendobj\n");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "%PDF-1.4\n");

        List<Integer> offsets = new ArrayList<>();
        offsets.add(0);
        for (String obj : objects) {
            offsets.add(out.size());
            writeAscii(out, obj);
        }

        int xrefOffset = out.size();
        writeAscii(out, "xref\n0 " + (objects.size() + 1) + "\n");
        writeAscii(out, "0000000000 65535 f \n");
        for (int i = 1; i <= objects.size(); i++) {
            writeAscii(out, String.format("%010d 00000 n \n", offsets.get(i)));
        }
        writeAscii(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\n");
        writeAscii(out, "startxref\n" + xrefOffset + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static void writeAscii(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.ISO_8859_1);
        out.write(bytes, 0, bytes.length);
    }

    private static String escapePdf(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            if (c == '\\' || c == '(' || c == ')') {
                sb.append('\\').append(c);
            } else if (c >= 32 && c <= 126) {
                sb.append(c);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }
}
