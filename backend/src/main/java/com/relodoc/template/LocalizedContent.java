package com.relodoc.template;

import java.util.Objects;

public record LocalizedContent(Text ru, Text en) {
    public record Text(String title, String body, String note) {
        public Text {
            title = Objects.requireNonNull(title);
            body = Objects.requireNonNull(body);
            note = Objects.requireNonNull(note);
            if (title.length() > 160 || body.length() > 4000 || note.length() > 2000)
                throw new IllegalArgumentException("Localized content exceeds limits");
        }
    }

    public LocalizedContent {
        Objects.requireNonNull(ru);
        Objects.requireNonNull(en);
    }

    public static LocalizedContent same(String title, String body, String note) {
        return new LocalizedContent(new Text(title, body, note), new Text(title, body, note));
    }

    public static final LocalizedContent EMPTY = same("", "", "");
}
