package com.relodoc.storage;

import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class LocalStorageService implements StorageService {
    private final Path root;
    private final Path staging;
    private final StorageProperties props;
    private final FileValidationService validation;
    private static final Pattern KEY = Pattern.compile("documents/[0-9a-f]{2}/[0-9a-f-]{36}");

    public LocalStorageService(StorageProperties p, FileValidationService v) throws IOException {
        props = p;
        validation = v;
        root = p.root().toAbsolutePath().normalize();
        Files.createDirectories(root);
        if (Files.isSymbolicLink(root))
            throw new IOException("Storage root cannot be a symbolic link");
        staging = root.resolve(".staging");
        Files.createDirectories(staging);
    }

    public StoredFile store(InputStream input, String declared) throws IOException {
        Path temp = Files.createTempFile(staging, "upload-", ".part");
        try {
            MessageDigest hash;
            try {
                hash = MessageDigest.getInstance("SHA-256");
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
            long size = 0;
            try (OutputStream out = Files.newOutputStream(temp)) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = input.read(buffer)) != -1) {
                    size += n;
                    if (size > props.maxFileSize())
                        throw new ApplicationException(ErrorCode.FILE_TOO_LARGE);
                    hash.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
            }
            if (size == 0) throw new ApplicationException(ErrorCode.INVALID_REQUEST);
            String type = validation.validate(temp, declared);
            String id = UUID.randomUUID().toString();
            String key = "documents/" + id.substring(0, 2) + "/" + id;
            Path target = resolve(key);
            Files.createDirectories(target.getParent());
            if (Files.isSymbolicLink(target.getParent()))
                throw new IOException("Unsafe storage directory");
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            return new StoredFile(key, type, size, HexFormat.of().formatHex(hash.digest()));
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private Path resolve(String key) throws IOException {
        if (!KEY.matcher(key).matches()) throw new IOException("Invalid storage key");
        Path p = root.resolve(key).normalize();
        if (!p.startsWith(root) || Files.isSymbolicLink(p) || Files.isSymbolicLink(p.getParent()))
            throw new IOException("Unsafe storage path");
        return p;
    }

    public InputStream open(String key) throws IOException {
        return Files.newInputStream(resolve(key), LinkOption.NOFOLLOW_LINKS);
    }

    public void delete(String key) throws IOException {
        if (key.startsWith(".staging/")) {
            Path path = root.resolve(key).normalize();
            if (!path.getParent().equals(staging)
                    || !path.getFileName().toString().startsWith("upload-")
                    || !path.getFileName().toString().endsWith(".part")
                    || Files.isSymbolicLink(path)
                    || Files.isSymbolicLink(staging)) throw new IOException("Invalid staging key");
            Files.deleteIfExists(path);
        } else {
            Files.deleteIfExists(resolve(key));
        }
    }

    public List<String> oldKeys(Instant before) throws IOException {
        try (var files = Files.walk(root)) {
            return files.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(
                            p -> {
                                try {
                                    return Files.getLastModifiedTime(p, LinkOption.NOFOLLOW_LINKS)
                                            .toInstant()
                                            .isBefore(before);
                                } catch (IOException e) {
                                    return false;
                                }
                            })
                    .map(this::keyOf)
                    .toList();
        }
    }

    private String keyOf(Path p) {
        return root.relativize(p.toAbsolutePath().normalize())
                .toString()
                .replace(java.io.File.separatorChar, '/');
    }
}
