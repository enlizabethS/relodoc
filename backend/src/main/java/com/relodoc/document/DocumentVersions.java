package com.relodoc.document;

import java.util.*;

public final class DocumentVersions {
    private DocumentVersions() {}

    public static List<Document> current(List<Document> documents) {
        Map<UUID, Document> latest = new LinkedHashMap<>();
        for (var d : documents)
            if (d.getDeletedAt() == null)
                latest.merge(
                        d.getChecklistItem().getId(),
                        d,
                        (a, b) -> a.getUploadRevision() >= b.getUploadRevision() ? a : b);
        return List.copyOf(latest.values());
    }
}
