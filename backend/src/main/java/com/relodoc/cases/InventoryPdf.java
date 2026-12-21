package com.relodoc.cases;

import com.relodoc.document.*;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** A4 inventory with embedded Cyrillic font, measured wrapping and page numbers. */
public final class InventoryPdf {
    private InventoryPdf() {}

    public static byte[] create(
            CaseDtos.View relocation,
            List<DocumentDtos.View> documents,
            String language,
            LocalDate generated)
            throws IOException {
        return create(relocation, documents, language, generated, false);
    }

    public static byte[] create(
            CaseDtos.View relocation,
            List<DocumentDtos.View> documents,
            String language,
            LocalDate generated,
            boolean selfPrepared)
            throws IOException {
        boolean ru = language.equals("ru");
        try (PDDocument pdf = new PDDocument();
                InputStream font =
                        InventoryPdf.class.getResourceAsStream("/fonts/DejaVuSans.ttf")) {
            if (font == null) throw new IOException("Inventory font is missing");
            var writer = new Writer(pdf, PDType0Font.load(pdf, font));
            writer.line("RELODOC", 22, true);
            writer.line(ru ? "Опись документов" : "Document inventory", 17, true);
            writer.line(
                    (ru ? "Кейс: " : "Case: ")
                            + (!ru && relocation.title().equals("JKU Linz · Демо-релокация")
                                    ? "JKU Linz · Demo relocation"
                                    : relocation.title()),
                    12,
                    false);
            writer.line(
                    (ru ? "Маршрут: " : "Route: ")
                            + (ru
                                    ? relocation.routeLocalization().ru().title()
                                    : relocation.routeLocalization().en().title())
                            + " ["
                            + relocation.countryCode()
                            + "]"
                            + " / "
                            + (ru ? "версия шаблона " : "template version ")
                            + relocation.templateVersion(),
                    10,
                    false);
            writer.line(
                    (ru ? "Плановая подача: " : "Planned submission: ")
                            + date(relocation.targetSubmissionDate(), ru),
                    10,
                    false);
            writer.line((ru ? "Сформировано: " : "Generated: ") + date(generated, ru), 10, false);
            writer.line(
                    ru
                            ? "Снимок подготовки. Не является подтверждением приёма или решением"
                                    + " ведомства."
                            : "Planning snapshot. Not a filing receipt or an authority decision.",
                    9,
                    false);
            if (selfPrepared)
                writer.line(
                        ru
                                ? "Самостоятельная подготовка. Статус эксперта указан отдельно."
                                : "Self-prepared package. Expert status is reported separately.",
                        9,
                        false);
            int phase = 0;
            String[][] phases = {
                {
                    "Подготовка и основания",
                    "Доказательства и переводы",
                    "Подача в ведомство",
                    "После въезда"
                },
                {
                    "Preparation and eligibility",
                    "Evidence and translations",
                    "Submission to the authority",
                    "After arrival"
                }
            };
            for (var item : relocation.items()) {
                if (item.phase() != phase) {
                    phase = item.phase();
                    writer.ensure(125);
                    writer.gap(12);
                    writer.line(
                            (ru ? "Этап " : "Phase ")
                                    + phase
                                    + ". "
                                    + phases[ru ? 0 : 1][phase - 1],
                            13,
                            true);
                }
                var content = ru ? item.localization().ru() : item.localization().en();
                String title = content.title().isBlank() ? item.title() : content.title();
                String status =
                        item.completed()
                                ? (item.documentRequired()
                                        ? (selfPrepared ? "PREPARED" : "APPROVED")
                                        : "DONE")
                                : "PENDING";
                String translated =
                        switch (status) {
                            case "PREPARED" -> ru ? "Подготовлено самостоятельно" : "Self-prepared";
                            case "APPROVED" -> ru ? "Одобрено" : "Approved";
                            case "DONE" -> ru ? "Выполнено" : "Done";
                            default -> ru ? "Ожидает выполнения" : "Pending";
                        };
                writer.ensure(item.documentRequired() ? 100 : 60);
                writer.gap(7);
                writer.line(
                        String.format(Locale.ROOT, "%02d. %s", item.position(), title), 11, true);
                writer.line(translated + " (" + status + ")", 9, false);
                var latest =
                        documents.stream()
                                .filter(d -> d.checklistItemId().equals(item.id()))
                                .max(Comparator.comparingInt(DocumentDtos.View::uploadRevision));
                if (latest.isPresent()) {
                    var d = latest.get();
                    writer.line(
                            (ru ? "Файл: " : "File: ")
                                    + d.originalFilename()
                                    + " / v"
                                    + d.uploadRevision(),
                            9,
                            false);
                    String copyStatus =
                            switch (d.status()) {
                                case DRAFT -> ru ? "Черновик" : "Draft";
                                case UNDER_REVIEW -> ru ? "На проверке" : "Under review";
                                case APPROVED -> ru ? "Одобрено" : "Approved";
                                case REJECTED -> ru ? "Отклонено" : "Rejected";
                            };
                    writer.line((ru ? "Статус копии: " : "Copy status: ") + copyStatus, 9, false);
                    writer.line(
                            (ru ? "Выдан: " : "Issued: ")
                                    + date(d.issuedOn(), ru)
                                    + " | "
                                    + (ru ? "Окончание: " : "Expires: ")
                                    + date(d.expiresOn(), ru),
                            9,
                            false);
                    for (var review : d.reviews())
                        if (review.comment() != null && !review.comment().isBlank())
                            writer.line(
                                    (ru ? "Комментарий: " : "Comment: ")
                                            + comment(review.comment(), ru),
                                    9,
                                    false);
                } else
                    writer.line(
                            item.documentRequired()
                                    ? (ru ? "Файл не загружен." : "No file uploaded.")
                                    : (ru ? "Файл не требуется." : "No file is required."),
                            9,
                            false);
                if (item.freshness().expiresBeforeSubmission())
                    writer.line(
                            ru
                                    ? "ВНИМАНИЕ: документ истечёт до подачи."
                                    : "WARNING: the document expires before submission.",
                            9,
                            true);
                if (item.freshness().earliestSafeIssueDate() != null)
                    writer.line(
                            (ru ? "Получать не раньше: " : "Obtain on or after: ")
                                    + date(item.freshness().earliestSafeIssueDate(), ru),
                            9,
                            false);
            }
            writer.finish(ru);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pdf.save(out);
            return out.toByteArray();
        }
    }

    private static String date(LocalDate date, boolean ru) {
        return date == null
                ? "-"
                : date.format(
                        DateTimeFormatter.ofPattern(
                                ru ? "dd.MM.uuuu" : "dd MMM uuuu",
                                ru ? Locale.forLanguageTag("ru") : Locale.ENGLISH));
    }

    private static String comment(String text, boolean ru) {
        if (ru) return text;
        if (text.equals("Демо-копия проверена. Это не настоящий документ."))
            return "Demo copy checked. This is not a real document.";
        if (text.startsWith("Для демонстрации:"))
            return "Demo: the required apostille is missing. Provide a legalised copy and"
                    + " translation; translation does not renew the certificate.";
        if (text.equals(
                "Копия читаемая, но апостиль по-прежнему отсутствует. Обновите справку с учётом"
                        + " даты подачи."))
            return "The copy is readable, but the apostille is still missing. Renew the certificate"
                    + " with the filing date in mind.";
        return text;
    }

    private static final class Writer {
        private final PDDocument pdf;
        private final PDType0Font font;
        private PDPageContentStream stream;
        private float y;

        Writer(PDDocument pdf, PDType0Font font) throws IOException {
            this.pdf = pdf;
            this.font = font;
            page();
        }

        private void page() throws IOException {
            if (stream != null) stream.close();
            PDPage page = new PDPage(PDRectangle.A4);
            pdf.addPage(page);
            stream = new PDPageContentStream(pdf, page);
            y = 790;
        }

        void ensure(float points) throws IOException {
            if (y - points < 52) page();
        }

        void gap(float points) {
            y -= points;
        }

        private String safe(String source) throws IOException {
            StringBuilder out = new StringBuilder();
            for (int cp : source.codePoints().toArray()) {
                if (Character.isISOControl(cp)) {
                    out.append(' ');
                    continue;
                }
                String ch = new String(Character.toChars(cp));
                try {
                    font.encode(ch);
                    out.append(ch);
                } catch (IllegalArgumentException ex) {
                    out.append('?');
                }
            }
            return out.toString();
        }

        void line(String source, float size, boolean accent) throws IOException {
            String text = safe(source).replaceAll("\\s+", " ").strip();
            if (text.isEmpty()) return;
            StringBuilder buffer = new StringBuilder();
            for (String word : text.split(" ")) {
                String candidate = buffer.isEmpty() ? word : buffer + " " + word;
                if (width(candidate, size) <= 507) {
                    buffer.setLength(0);
                    buffer.append(candidate);
                    continue;
                }
                if (!buffer.isEmpty()) {
                    draw(buffer.toString(), size, accent);
                    buffer.setLength(0);
                }
                for (int cp : word.codePoints().toArray()) {
                    String next = new String(Character.toChars(cp));
                    if (width(buffer + next, size) > 507) {
                        draw(buffer.toString(), size, accent);
                        buffer.setLength(0);
                    }
                    buffer.append(next);
                }
            }
            if (!buffer.isEmpty()) draw(buffer.toString(), size, accent);
        }

        private float width(String text, float size) throws IOException {
            return font.getStringWidth(text) / 1000f * size;
        }

        private void draw(String text, float size, boolean accent) throws IOException {
            if (y < size + 52) page();
            stream.beginText();
            stream.setFont(font, size);
            if (accent) stream.setNonStrokingColor(new java.awt.Color(20, 88, 79));
            else stream.setNonStrokingColor(new java.awt.Color(40, 52, 63));
            stream.newLineAtOffset(44, y);
            stream.showText(text);
            stream.endText();
            y -= size * 1.5f;
        }

        void finish(boolean ru) throws IOException {
            stream.close();
            for (int i = 0; i < pdf.getNumberOfPages(); i++)
                try (var footer =
                        new PDPageContentStream(
                                pdf,
                                pdf.getPage(i),
                                PDPageContentStream.AppendMode.APPEND,
                                true,
                                true)) {
                    footer.beginText();
                    footer.setFont(font, 8);
                    footer.setNonStrokingColor(new java.awt.Color(90, 105, 115));
                    footer.newLineAtOffset(44, 30);
                    footer.showText(
                            (ru ? "Страница " : "Page ")
                                    + (i + 1)
                                    + " / "
                                    + pdf.getNumberOfPages()
                                    + " | Relodoc");
                    footer.endText();
                }
        }
    }
}
