package com.relodoc.storage;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;

public interface StorageService {
    StoredFile store(InputStream input, String declaredType) throws IOException;

    InputStream open(String key) throws IOException;

    void delete(String key) throws IOException;

    List<String> oldKeys(Instant before) throws IOException;
}
