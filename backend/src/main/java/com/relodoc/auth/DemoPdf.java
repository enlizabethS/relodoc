package com.relodoc.auth;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

final class DemoPdf {
    private DemoPdf() {}

    static byte[] create(int step) {
        String text =
                "BT /F1 20 Tf 60 760 Td (RELODOC DEMO - NOT A REAL DOCUMENT) Tj 0 -45 Td /F1 12 Tf"
                    + " (Fictional requirement "
                        + step
                        + " - portfolio preview only.) Tj 0 -30 Td (No personal data. No government"
                        + " validity.) Tj ET";
        String[] objects = {
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R"
                + " >> >> /Contents 5 0 R >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            "<< /Length "
                    + text.getBytes(StandardCharsets.US_ASCII).length
                    + " >>\nstream\n"
                    + text
                    + "\nendstream"
        };
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));
        var offsets = new ArrayList<Integer>();
        for (int i = 0; i < objects.length; i++) {
            offsets.add(out.size());
            out.writeBytes(
                    ((i + 1) + " 0 obj\n" + objects[i] + "\nendobj\n")
                            .getBytes(StandardCharsets.US_ASCII));
        }
        int xref = out.size();
        out.writeBytes(("xref\n0 6\n0000000000 65535 f \n").getBytes(StandardCharsets.US_ASCII));
        for (int offset : offsets)
            out.writeBytes(
                    String.format(java.util.Locale.ROOT, "%010d 00000 n \n", offset)
                            .getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(
                ("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n")
                        .getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }
}
