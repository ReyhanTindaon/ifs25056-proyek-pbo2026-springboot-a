package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultRepository;
import org.delcom.ifs25056springboot.adapter.security.VaultCipher;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.usecase.VaultMessageUseCase;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VaultMessageUseCaseTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC);

    private InMemoryUserRepository users;
    private InMemoryVaultRepository vaults;
    private InMemoryVaultMemberRepository members;
    private InMemoryVaultMessageRepository messages;
    private VaultUseCase vaultUseCase;
    private VaultMessageUseCase useCase;
    private User owner;
    private User other;
    private User admin;
    private int vaultId;
    private int recipientId;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        owner = users.saveNew("owner", "hash", "Owner", Role.USER);
        other = users.saveNew("other", "hash", "Other", Role.USER);
        admin = users.saveNew("admin", "hash", "Admin", Role.ADMIN);
        vaults = new InMemoryVaultRepository();
        var roles = new InMemoryMemberRoleRepository();
        members = new InMemoryVaultMemberRepository();
        messages = new InMemoryVaultMessageRepository();
        vaultUseCase = new VaultUseCase(vaults, roles, members, messages, users);
        var vault = vaultUseCase.createVault(owner, "Private vault", null);
        vaultId = vault.getId();
        int roleId = vaultUseCase.createRole(vaultId, owner, "Member", BigDecimal.ZERO).getId();
        recipientId = vaultUseCase.createMember(vaultId, owner, "Recipient", null, roleId).getId();
        useCase = new VaultMessageUseCase(messages, new VaultCipher(TestEnv.VAULT_SECRET),
                vaultUseCase, CLOCK);
    }

    @Test
    void storesEncryptedMessagesAndAllowsMetadataBeforeRelease() {
        String body = "Isi yang seharusnya privat";
        var message = useCase.write(vaultId, owner, recipientId, "  Wasiat  ", body);

        assertEquals("Wasiat", message.getTitle());
        assertEquals(LocalDateTime.of(2026, 12, 11, 2, 0), message.getCreatedAt());
        assertNotEquals(body, message.getEncryptedBody());
        assertTrue(useCase.list(vaultId, owner).contains(message));
        ValidationException locked = assertThrows(ValidationException.class,
                () -> useCase.readBody(vaultId, message.getId(), owner));
        assertEquals(VaultMessageUseCase.LOCKED_MESSAGE, locked.getMessage());
        assertEquals(1, useCase.list(vaultId, admin).size());
        assertThrows(EntityNotFoundException.class, () -> useCase.list(vaultId, other));
    }

    @Test
    void validatesMessageFieldsAndRecipient() {
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, null, "body"));
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, " ", "body"));
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, "x".repeat(151), "body"));
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, "title", null));
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, "title", ""));
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, "title", "x".repeat(5001)));
        assertThrows(EntityNotFoundException.class, () -> useCase.write(vaultId, owner, 999, "title", "body"));
        var foreignVault = vaultUseCase.createVault(other, "Foreign vault", null);
        int foreignRole = vaultUseCase.createRole(foreignVault.getId(), other, "Foreign role", BigDecimal.ZERO).getId();
        int foreignMember = vaultUseCase.createMember(foreignVault.getId(), other, "Foreign member", null,
                foreignRole).getId();
        assertThrows(EntityNotFoundException.class,
                () -> useCase.write(vaultId, owner, foreignMember, "title", "body"));
        assertThrows(EntityNotFoundException.class, () -> useCase.write(vaultId, other, null, "title", "body"));

        var message = useCase.write(vaultId, owner, null, "Broadcast", "body");
        assertEquals(null, message.getRecipientMemberId());
        var maxLength = useCase.write(vaultId, owner, null, "x".repeat(150), "x".repeat(5000));
        assertEquals(150, maxLength.getTitle().length());
    }

    @Test
    void updatesAndDeletesOnlyEditableMessagesInDraftOrSealedVaults() {
        var message = useCase.write(vaultId, owner, recipientId, "Old", "old body");
        var updated = useCase.update(vaultId, message.getId(), owner, null, "New", "new body");
        assertEquals("New", updated.getTitle());
        assertEquals(null, updated.getRecipientMemberId());
        assertNotEquals("new body", updated.getEncryptedBody());

        var vault = vaultUseCase.getVault(vaultId, owner);
        vault.setReleaseCondition(ReleaseCondition.date(LocalDateTime.now(CLOCK).plusDays(1)));
        vaults.update(vault);
        vaultUseCase.seal(vaultId, owner);
        var sealedUpdate = useCase.update(vaultId, message.getId(), owner, recipientId, "Sealed edit", "replacement");
        assertEquals("Sealed edit", sealedUpdate.getTitle());
        useCase.delete(vaultId, message.getId(), admin);
        assertTrue(useCase.list(vaultId, owner).isEmpty());
        assertThrows(EntityNotFoundException.class, () -> useCase.update(vaultId, message.getId(), owner,
                null, "Missing", "body"));
    }

    @Test
    void decryptsOnlyAfterReleaseAndRejectsOtherVaultMessages() {
        var message = useCase.write(vaultId, owner, recipientId, "Release", "released body");
        assertThrows(EntityNotFoundException.class, () -> useCase.readBody(vaultId + 1, message.getId(), owner));
        var foreignVault = vaultUseCase.createVault(owner, "Other vault", null);
        foreignVault.changeStatus(VaultStatus.RELEASED);
        vaults.update(foreignVault);
        assertThrows(EntityNotFoundException.class,
                () -> useCase.readBody(foreignVault.getId(), message.getId(), owner));
        var vault = vaults.findById(vaultId).orElseThrow();
        vault.changeStatus(VaultStatus.RELEASED);
        vaults.update(vault);

        assertEquals("released body", useCase.readBody(vaultId, message.getId(), owner));
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, "late", "body"));
        assertThrows(ValidationException.class, () -> useCase.delete(vaultId, message.getId(), owner));
    }

    @Test
    void rejectsWritesWhenVaultIsCancelledAndMissingMessage() {
        var vault = vaults.findById(vaultId).orElseThrow();
        vault.changeStatus(VaultStatus.CANCELLED);
        vaults.update(vault);
        assertThrows(ValidationException.class, () -> useCase.write(vaultId, owner, null, "title", "body"));
        assertThrows(ValidationException.class, () -> useCase.readBody(vaultId, 99, owner));
    }
}
