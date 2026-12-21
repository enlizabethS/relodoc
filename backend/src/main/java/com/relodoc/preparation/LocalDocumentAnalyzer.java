package com.relodoc.preparation;

import com.relodoc.document.Document;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.*;
import java.time.*;
import java.util.*;

import javax.imageio.ImageIO;

@Component
public class LocalDocumentAnalyzer {
    public record Analysis(PreCheckReport report, String text) {}

    public Analysis analyze(Document d, byte[] bytes, Instant now) {
        var findings = new ArrayList<PreCheckReport.Finding>();
        String text = "";
        boolean usable = true;
        try {
            if (d.getContentType().equals("application/pdf")) {
                try (var pdf = Loader.loadPDF(bytes)) {
                    if (pdf.isEncrypted()
                            || pdf.getNumberOfPages() < 1
                            || pdf.getNumberOfPages() > 100)
                        throw new IOException("Unsupported PDF");
                    var stripper = new PDFTextStripper();
                    stripper.setEndPage(Math.min(20, pdf.getNumberOfPages()));
                    text = stripper.getText(pdf);
                    if (text.length() > 12000) text = text.substring(0, 12000);
                    if (pdf.getNumberOfPages() > 20)
                        add(
                                findings,
                                "PAGE_LIMIT",
                                "WARN",
                                "Проверены первые 20 страниц.",
                                "Only the first 20 pages were checked.");
                    if (text.strip().length() < 24) {
                        add(
                                findings,
                                "NO_TEXT",
                                "WARN",
                                "Текстовый слой недоступен. Без OCR нельзя подтвердить читаемость,"
                                        + " реквизиты или апостиль скана.",
                                "No usable text layer. Without OCR, scan readability, details and"
                                        + " apostille cannot be confirmed.");
                        var box = pdf.getPage(0).getMediaBox();
                        if (box.getWidth() > 2000 || box.getHeight() > 2000)
                            throw new IOException("Page bounds");
                        var renderer = new org.apache.pdfbox.rendering.PDFRenderer(pdf);
                        renderer.setSubsamplingAllowed(true);
                        var image = renderer.renderImageWithDPI(0, 36);
                        double sum = 0, squares = 0;
                        int samples = 0;
                        for (int y = 0; y < image.getHeight(); y += 3)
                            for (int x = 0; x < image.getWidth(); x += 3) {
                                int rgb = image.getRGB(x, y);
                                double v =
                                        (((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255))
                                                / 3.0;
                                sum += v;
                                squares += v * v;
                                samples++;
                            }
                        if (samples == 0 || squares / samples - Math.pow(sum / samples, 2) < 3)
                            throw new IOException("Blank PDF");
                    } else
                        add(
                                findings,
                                "TEXT_EXTRACTED",
                                "INFO",
                                "Текстовый слой извлечён; наличие текста не подтверждает"
                                        + " подлинность.",
                                "Text layer extracted; text presence does not establish"
                                        + " authenticity.");
                }
            } else {
                try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                    var readers = ImageIO.getImageReaders(input);
                    if (!readers.hasNext()) throw new IOException("Invalid image");
                    var reader = readers.next();
                    try {
                        reader.setInput(input);
                        int width = reader.getWidth(0), height = reader.getHeight(0);
                        if ((long) width * height > 24000000 || width < 100 || height < 100)
                            throw new IOException("Image limits");
                        var parameters = reader.getDefaultReadParam();
                        parameters.setSourceSubsampling(
                                Math.max(1, (width + 1199) / 1200),
                                Math.max(1, (height + 1199) / 1200),
                                0,
                                0);
                        var image = reader.read(0, parameters);
                        double sum = 0, squares = 0;
                        int samples = 0;
                        for (int y = 0;
                                y < image.getHeight();
                                y += Math.max(1, image.getHeight() / 100))
                            for (int x = 0;
                                    x < image.getWidth();
                                    x += Math.max(1, image.getWidth() / 100)) {
                                int rgb = image.getRGB(x, y);
                                double v =
                                        (((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255))
                                                / 3.0;
                                sum += v;
                                squares += v * v;
                                samples++;
                            }
                        if (squares / samples - Math.pow(sum / samples, 2) < 3)
                            throw new IOException("Blank scan");
                        if (width < 600 || height < 600)
                            add(
                                    findings,
                                    "LOW_RESOLUTION",
                                    "WARN",
                                    "Низкое разрешение: рекомендуем более чёткий скан.",
                                    "Low resolution: a clearer scan is recommended.");
                        add(
                                findings,
                                "IMAGE_ONLY",
                                "WARN",
                                "Изображение декодируется. OCR не выполнялся: текст, реквизиты и"
                                        + " апостиль требуют визуальной проверки.",
                                "Image decodes. OCR was not performed: text, details and apostille"
                                        + " require visual checking.");
                    } finally {
                        reader.dispose();
                    }
                }
            }
        } catch (IOException | RuntimeException ex) {
            usable = false;
            add(
                    findings,
                    "UNREADABLE",
                    "FAIL",
                    "Файл пустой, повреждён, защищён или превышает пределы безопасного анализа."
                            + " Загрузите другую копию.",
                    "File is blank, damaged, protected or exceeds safe analysis limits. Upload"
                            + " another copy.");
        }
        var today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        var target = d.getChecklistItem().getRelocationCase().getPlannedSubmissionOn();
        var expiry = d.getExpiresOn();
        if (expiry != null && expiry.isBefore(today))
            add(
                    findings,
                    "EXPIRED",
                    "FAIL",
                    "Срок документа уже истёк.",
                    "The document has expired.");
        else if (expiry != null && target != null && expiry.isBefore(target))
            add(
                    findings,
                    "EXPIRES_BEFORE_FILING",
                    "WARN",
                    "Документ истечёт до подачи. Обновите копию в безопасном окне требования.",
                    "The document expires before filing. Renew it within the requirement's safe"
                            + " window.");
        add(
                findings,
                "ENTERED_DATES",
                "INFO",
                "Сроки сверены по введённым датам. Сопоставьте их с оригиналом документа.",
                "Dates were checked against entered metadata. Compare them with the original"
                        + " document.");
        var rule = d.getChecklistItem().getKnowledge();
        if (rule.validityDays() != null || rule.validityMonths() != null)
            add(
                    findings,
                    "FRESHNESS_RULE",
                    "INFO",
                    "Свежесть проверяется по сроку этого требования; правило 90 дней не применяется"
                            + " ко всем документам.",
                    "Freshness follows this requirement's duration; a 90-day rule is not applied"
                            + " universally.");
        String normalized = text.toLowerCase(Locale.ROOT);
        if (normalized.strip().length() >= 24) {
            if (d.getChecklistItem().isRequiresApostille()) {
                boolean found = normalized.contains("apostille") || normalized.contains("апостил");
                add(
                        findings,
                        found ? "APOSTILLE_FOUND" : "APOSTILLE_UNCONFIRMED",
                        found ? "INFO" : "WARN",
                        found
                                ? "В тексте найден маркер апостиля. Его подлинность и применимость"
                                        + " не подтверждены."
                                : "Маркер апостиля в доступном тексте не найден. Проверьте"
                                        + " отдельный лист и читаемость.",
                        found
                                ? "An apostille marker was found. Authenticity and applicability"
                                        + " are not verified."
                                : "No apostille marker found in available text. Check the separate"
                                        + " sheet and readability.");
            }
            String key = Objects.toString(d.getChecklistItem().getStepKey(), "");
            String[] markers =
                    switch (key) {
                        case "POLICE" ->
                                new String[] {
                                    "criminal",
                                    "несудим",
                                    "police",
                                    "antecedentes",
                                    "führungszeugnis"
                                };
                        case "ADMISSION" -> new String[] {"admission", "zulassung", "jku"};
                        case "FUNDING" ->
                                new String[] {"bank", "balance", "income", "выписк", "доход"};
                        case "INSURANCE", "FAMILY_INSURANCE" ->
                                new String[] {"insurance", "страхов", "versicherung", "seguro"};
                        case "FAMILY_PASSPORT" -> new String[] {"passport", "паспорт", "reisepass"};
                        case "CHILD_BIRTH" -> new String[] {"birth", "рождени", "geburt"};
                        default -> new String[0];
                    };
            if (markers.length > 0) {
                boolean found = Arrays.stream(markers).anyMatch(normalized::contains);
                add(
                        findings,
                        found ? "TYPE_MARKER_FOUND" : "TYPE_UNCONFIRMED",
                        found ? "INFO" : "WARN",
                        found
                                ? "Найдены признаки ожидаемого типа документа."
                                : "Тип документа по доступному тексту не подтверждён. Сверьте файл"
                                        + " с требованием.",
                        found
                                ? "Markers of the expected document type were found."
                                : "Document type is unconfirmed from available text. Compare the"
                                        + " file with the requirement.");
            }
        }
        add(
                findings,
                "LIMITATION",
                "INFO",
                "Предварительный анализ не подтверждает юридическую силу, подлинность или решение"
                        + " ведомства.",
                "Pre-check does not establish legal validity, authenticity or an authority"
                        + " decision.");
        String status =
                findings.stream().anyMatch(f -> f.severity().equals("FAIL"))
                        ? "FAIL"
                        : findings.stream().anyMatch(f -> f.severity().equals("WARN"))
                                ? "WARNING"
                                : "PASS";
        return new Analysis(
                new PreCheckReport("LOCAL", status, usable, text.strip().length(), now, findings),
                text);
    }

    private void add(
            List<PreCheckReport.Finding> f, String code, String severity, String ru, String en) {
        f.add(new PreCheckReport.Finding(code, severity, ru, en));
    }
}
