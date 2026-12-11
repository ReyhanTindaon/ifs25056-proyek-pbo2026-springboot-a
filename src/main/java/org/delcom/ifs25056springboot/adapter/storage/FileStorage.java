package org.delcom.ifs25056springboot.adapter.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Penyimpanan foto bahan dan foto profil (padanan FileStorage). */
public class FileStorage {
    public static final long MAX_FILE_SIZE = 5L * 1024 * 1024;

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg", "image/jpg", ".jpg", "image/png", ".png", "image/webp", ".webp");
    private static final Map<String, byte[]> SIGNATURES = Map.of(
            ".jpg", new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff},
            ".png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'},
            ".webp", new byte[] {'R', 'I', 'F', 'F'});

    private final Path root;

    public FileStorage(Path root) {
        this.root = root.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
        } catch (IOException ex) {
            throw new IllegalStateException("Gagal membuat folder upload", ex);
        }
    }

    public Path root() {
        return root;
    }

    /** Menyimpan gambar dan mengembalikan nama berkas acak. */
    public String save(byte[] data, String contentType) {
        String extension = contentType == null ? null : EXTENSIONS.get(contentType.toLowerCase(Locale.ROOT));
        if (extension == null) {
            throw new IllegalArgumentException("Format gambar harus JPEG, PNG, atau WebP");
        }
        if (data == null || data.length == 0 || data.length > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Ukuran gambar harus antara 1 byte dan 5 MB");
        }
        if (!startsWith(data, SIGNATURES.get(extension))) {
            throw new IllegalArgumentException("Isi berkas bukan gambar yang valid");
        }
        String name = UUID.randomUUID().toString().replace("-", "") + extension;
        try {
            Files.write(root.resolve(name), data);
        } catch (IOException ex) {
            throw new IllegalStateException("Gagal menyimpan gambar", ex);
        }
        return name;
    }

    /** Path berkas bila ada dan berada di dalam folder upload; selain itu {@code null}. */
    public Path pathOf(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        Path target = root.resolve(name).normalize();
        return target.getParent() != null && target.getParent().equals(root) && Files.isRegularFile(target)
                ? target : null;
    }

    public void delete(String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        Path target = root.resolve(name).normalize();
        if (target.getParent() == null || !target.getParent().equals(root)) {
            throw new IllegalArgumentException("Path berkas tidak valid");
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Gagal menghapus gambar", ex);
        }
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
