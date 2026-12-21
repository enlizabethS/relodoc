package com.relodoc.storage;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.common.exception.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class FileValidationServiceTest {
    @TempDir Path temp;

    @Test
    void pdfDetectedByContent() throws Exception {
        Path p = temp.resolve("misleading.part");
        Files.writeString(p, "%PDF-1.4\n%%EOF");
        assertThat(new FileValidationService().validate(p, "application/pdf"))
                .isEqualTo("application/pdf");
    }

    @Test
    void spoofedMimeRejected() throws Exception {
        Path p = temp.resolve("fake.pdf");
        Files.writeString(p, "ordinary text");
        assertThatThrownBy(() -> new FileValidationService().validate(p, "application/pdf"))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void declaredTypeMustMatchContent() throws Exception {
        Path p = temp.resolve("file");
        Files.writeString(p, "%PDF-1.4\n%%EOF");
        assertThatThrownBy(() -> new FileValidationService().validate(p, "image/png"))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void imageFormatsDetected() throws Exception {
        for (String format : List.of("png", "jpeg")) {
            Path p = temp.resolve(format);
            javax.imageio.ImageIO.write(
                    new java.awt.image.BufferedImage(
                            1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB),
                    format,
                    p.toFile());
            assertThat(new FileValidationService().validate(p, null)).isEqualTo("image/" + format);
        }
    }
}
