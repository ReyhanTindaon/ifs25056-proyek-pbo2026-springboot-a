package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMessageRepository;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryVaultMessageRepositoryTests {
    @Test
    void supportsMessageCrudAndVaultFiltering() {
        InMemoryVaultMessageRepository repository = new InMemoryVaultMessageRepository();
        LocalDateTime created = LocalDateTime.of(2026, 12, 11, 9, 0);
        VaultMessage saved = repository.saveNew(new VaultMessage(0, 7, null, "Title", "encrypted", created));
        repository.saveNew(new VaultMessage(0, 8, 2, "Other", "also-encrypted", created.plusMinutes(1)));

        assertEquals(2, repository.findAll().size());
        assertEquals(1, repository.findByVaultId(7).size());
        assertEquals(saved.getId(), repository.findById(saved.getId()).orElseThrow().getId());
        assertEquals(0, repository.findBy(message -> message.getTitle().equals("Missing")).size());
        assertTrue(repository.findById(-1).isEmpty());

        saved.update(4, "Updated", "new-encrypted");
        repository.update(saved);
        assertEquals(4, repository.findById(saved.getId()).orElseThrow().getRecipientMemberId());
        assertEquals("new-encrypted", repository.findById(saved.getId()).orElseThrow().getEncryptedBody());
        assertTrue(repository.deleteById(saved.getId()));
        assertFalse(repository.deleteById(saved.getId()));
    }
}
