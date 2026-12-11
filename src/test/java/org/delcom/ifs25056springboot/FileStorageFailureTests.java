package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.storage.FileStorage;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Menguji jalur galat I/O penyimpanan berkas. */
class FileStorageFailureTests {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 1};

    @Test
    void constructorFailsWhenRootCannotBeCreated() throws IOException {
        Path file = Files.createTempFile("kapsulkunci", ".txt");
        assertThrows(IllegalStateException.class, () -> new FileStorage(file.resolve("sub")));
    }

    @Test
    void saveFailsWhenFolderDisappears() throws IOException {
        FileStorage storage = new FileStorage(Files.createTempDirectory("kapsulkunci-up").resolve("up"));
        Files.delete(storage.root());
        assertThrows(IllegalStateException.class, () -> storage.save(PNG, "image/png"));
    }

    @Test
    void deleteFailsForNonEmptyDirectory() throws IOException {
        FileStorage storage = new FileStorage(Files.createTempDirectory("kapsulkunci-up").resolve("up"));
        Files.createDirectories(storage.root().resolve("sub"));
        Files.writeString(storage.root().resolve("sub").resolve("x.txt"), "x");
        assertThrows(IllegalStateException.class, () -> storage.delete("sub"));
    }
}
