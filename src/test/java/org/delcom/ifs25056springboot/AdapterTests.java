package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.storage.FileStorage;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdapterTests {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0, 0, 0, 0};

    // ------------------------------------------------------------------ FileStorage
    @Test
    void storageSavesValidImage() throws IOException {
        FileStorage storage = new FileStorage(Files.createTempDirectory("kapsulkunci-up").resolve("sub"));
        String name = storage.save(PNG, "image/png");
        assertTrue(name.endsWith(".png"));
        assertEquals(PNG.length, Files.readAllBytes(storage.pathOf(name)).length);
        assertTrue(storage.save(new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 1}, "IMAGE/JPEG").endsWith(".jpg"));
        assertTrue(storage.save(new byte[] {'R', 'I', 'F', 'F', 1}, "image/webp").endsWith(".webp"));
        assertTrue(Files.isDirectory(storage.root()));
    }

    @Test
    void storageRejectsBadTypeSignatureAndSize() throws IOException {
        FileStorage storage = new FileStorage(Files.createTempDirectory("kapsulkunci-up"));
        assertThrows(IllegalArgumentException.class, () -> storage.save(PNG, "application/pdf"));
        assertThrows(IllegalArgumentException.class, () -> storage.save(PNG, null));
        assertThrows(IllegalArgumentException.class, () -> storage.save("GIF89a....".getBytes(), "image/png"));
        assertThrows(IllegalArgumentException.class, () -> storage.save(new byte[0], "image/png"));
        assertThrows(IllegalArgumentException.class, () -> storage.save(null, "image/png"));
        assertThrows(IllegalArgumentException.class, () -> storage.save(new byte[2], "image/png")); // lebih pendek dari signature
        byte[] huge = new byte[(int) FileStorage.MAX_FILE_SIZE + 1];
        System.arraycopy(PNG, 0, huge, 0, PNG.length);
        assertThrows(IllegalArgumentException.class, () -> storage.save(huge, "image/png"));
    }

    @Test
    void storageBlocksPathTraversalAndDeletesIdempotently() throws IOException {
        Path base = Files.createTempDirectory("kapsulkunci-up");
        FileStorage storage = new FileStorage(base.resolve("up"));
        Path outside = base.resolve("secret.txt");
        Files.writeString(outside, "rahasia");
        assertNull(storage.pathOf("../secret.txt"));
        assertNull(storage.pathOf(null));
        assertNull(storage.pathOf(" "));
        assertNull(storage.pathOf("tidak-ada.png"));
        assertThrows(IllegalArgumentException.class, () -> storage.delete("../secret.txt"));
        assertTrue(Files.exists(outside));
        String name = storage.save(PNG, "image/png");
        storage.delete(name);
        storage.delete(name);
        storage.delete(null);
        storage.delete("");
        assertNull(storage.pathOf(name));
    }

    @Test
    void storageRejectsFilesystemRootAsAStoredFile() {
        FileStorage storage = new FileStorage(Path.of(".").toAbsolutePath().getRoot());
        assertNull(storage.pathOf(".."));
        assertThrows(IllegalArgumentException.class, () -> storage.delete(".."));
    }

    // ------------------------------------------------------------------ DotEnv
    @Test
    void dotEnvAppliesLinesWithoutOverriding() throws IOException {
        Path file = Files.createTempFile("kapsulkunci", ".env");
        Files.writeString(file, "# komentar\nCM_A=1\nCM_B=\"dua\"\nCM_C = 'tiga'\nCM_F=\"mismatch'\n"
                + "CM_G='mismatch\"\nBARIS_RUSAK\n=kosong\nCM_D=x=y\nPATH=timpa\n");
        DotEnv.load(file);
        assertEquals("1", System.getProperty("CM_A"));
        assertEquals("dua", System.getProperty("CM_B"));
        assertEquals("tiga", System.getProperty("CM_C"));
        assertEquals("\"mismatch'", System.getProperty("CM_F"));
        assertEquals("'mismatch\"", System.getProperty("CM_G"));
        assertEquals("x=y", System.getProperty("CM_D"));
        assertTrue(System.getProperty("PATH") == null); // variabel environment tidak ditimpa
        System.setProperty("CM_A", "asli");
        DotEnv.applyLine("CM_A=baru");
        assertEquals("asli", System.getProperty("CM_A"));
        DotEnv.load(Path.of("tidak-ada.env")); // tidak error
        DotEnv.applyLine("CM_E=\"");
        assertEquals("\"", System.getProperty("CM_E"));
    }
}
