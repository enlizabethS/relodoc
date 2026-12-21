package com.relodoc.storage;

public record StoredFile(String key, String contentType, long size, String sha256) {}
