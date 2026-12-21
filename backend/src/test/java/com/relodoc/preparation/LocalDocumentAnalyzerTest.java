package com.relodoc.preparation;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.cases.*;
import com.relodoc.checklist.*;
import com.relodoc.document.*;
import com.relodoc.template.*;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.*;
import java.time.*;

import javax.imageio.ImageIO;

class LocalDocumentAnalyzerTest {
    static byte[] pdf(String text) throws Exception {
        try (var pdf = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            var page = new PDPage();
            pdf.addPage(page);
            try (var stream = new PDPageContentStream(pdf, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(40, 700);
                stream.showText(text);
                stream.endText();
            }
            pdf.save(out);
            return out.toByteArray();
        }
    }

    private Document doc(String type) {
        var c = mock(RelocationCase.class);
        var i = mock(ChecklistItem.class);
        when(i.getRelocationCase()).thenReturn(c);
        when(i.getKnowledge()).thenReturn(RequirementKnowledge.EMPTY);
        when(i.getStepKey()).thenReturn("POLICE");
        var d = mock(Document.class);
        when(d.getChecklistItem()).thenReturn(i);
        when(d.getContentType()).thenReturn(type);
        return d;
    }

    @Test
    void extractsPdfTextAndFindsApostilleWithoutClaimingAuthenticity() throws Exception {
        var d = doc("application/pdf");
        when(d.getChecklistItem().isRequiresApostille()).thenReturn(true);
        var a =
                new LocalDocumentAnalyzer()
                        .analyze(
                                d,
                                pdf(
                                        "Police criminal record certificate with Apostille."
                                                + " Demonstration only."),
                                Instant.now());
        assertThat(a.report().usable()).isTrue();
        assertThat(a.report().findings())
                .anyMatch(f -> f.code().equals("APOSTILLE_FOUND"))
                .anyMatch(f -> f.code().equals("TYPE_MARKER_FOUND"));
    }

    @Test
    void corruptPdfIsUnusable() {
        var a =
                new LocalDocumentAnalyzer()
                        .analyze(doc("application/pdf"), "%PDF damaged".getBytes(), Instant.now());
        assertThat(a.report().usable()).isFalse();
        assertThat(a.report().status()).isEqualTo("FAIL");
    }

    @Test
    void blankImagesAreRejectedWithoutPretendingToPerformOcr() throws Exception {
        var image = new BufferedImage(800, 800, BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        var a =
                new LocalDocumentAnalyzer()
                        .analyze(doc("image/png"), out.toByteArray(), Instant.now());
        assertThat(a.report().usable()).isFalse();
        assertThat(a.text()).isEmpty();
    }

    @Test
    void expiryBeforeFilingAndMissingMarkersAreWarnings() throws Exception {
        var d = doc("application/pdf");
        when(d.getChecklistItem().isRequiresApostille()).thenReturn(true);
        when(d.getChecklistItem().getRelocationCase().getPlannedSubmissionOn())
                .thenReturn(LocalDate.now().plusDays(40));
        when(d.getExpiresOn()).thenReturn(LocalDate.now().plusDays(10));
        var a =
                new LocalDocumentAnalyzer()
                        .analyze(
                                d,
                                pdf(
                                        "A readable but unrelated letter with no document"
                                                + " identifiers."),
                                Instant.now());
        assertThat(a.report().usable()).isTrue();
        assertThat(a.report().findings())
                .anyMatch(f -> f.code().equals("EXPIRES_BEFORE_FILING"))
                .anyMatch(f -> f.code().equals("APOSTILLE_UNCONFIRMED"));
    }

    @Test
    void scansWithoutTextAreExplicitlyUnconfirmed() throws Exception {
        var a = new LocalDocumentAnalyzer().analyze(doc("application/pdf"), pdf(""), Instant.now());
        assertThat(a.report().findings()).anyMatch(f -> f.code().equals("NO_TEXT"));
        assertThat(a.report().findings()).noneMatch(f -> f.code().equals("APOSTILLE_FOUND"));
    }
}
