package com.relodoc.storage;

import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;

import org.apache.tika.Tika;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

@Service
public class FileValidationService {
    private final Tika tika = new Tika();

    public String validate(Path file, String declared) throws IOException {
        String detected = tika.detect(file);
        if (!Set.of("application/pdf", "image/jpeg", "image/png").contains(detected)
                || declared != null && !declared.equals(detected))
            throw new ApplicationException(ErrorCode.UNSUPPORTED_FILE);
        return detected;
    }
}
