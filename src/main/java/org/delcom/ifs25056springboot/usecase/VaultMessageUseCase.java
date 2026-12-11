package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IVaultCipher;
import org.delcom.ifs25056springboot.domain.repository.IVaultMessageRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

public class VaultMessageUseCase {
    public static final String LOCKED_MESSAGE = "Pesan baru dapat dibuka setelah kapsul dirilis";
    private static final int MAX_TITLE_LENGTH = 150;
    private static final int MAX_BODY_LENGTH = 5000;

    private final IVaultMessageRepository messages;
    private final IVaultCipher cipher;
    private final VaultUseCase vaultUseCase;
    private final Clock clock;

    public VaultMessageUseCase(IVaultMessageRepository messages, IVaultCipher cipher,
                               VaultUseCase vaultUseCase, Clock clock) {
        this.messages = messages;
        this.cipher = cipher;
        this.vaultUseCase = vaultUseCase;
        this.clock = clock;
    }

    public VaultMessage write(int vaultId, User actor, Integer recipientMemberId, String title, String body) {
        Vault vault = editableVault(vaultId, actor);
        validate(recipientMemberId, vaultId, actor, title, body);
        return messages.saveNew(new VaultMessage(0, vault.getId(), recipientMemberId, title.strip(),
                cipher.encrypt(body), LocalDateTime.now(clock)));
    }

    public VaultMessage update(int vaultId, int messageId, User actor, Integer recipientMemberId,
                               String title, String body) {
        editableVault(vaultId, actor);
        VaultMessage message = requireMessage(vaultId, messageId);
        validate(recipientMemberId, vaultId, actor, title, body);
        message.update(recipientMemberId, title.strip(), cipher.encrypt(body));
        messages.update(message);
        return message;
    }

    public void delete(int vaultId, int messageId, User actor) {
        editableVault(vaultId, actor);
        requireMessage(vaultId, messageId);
        messages.deleteById(messageId);
    }

    public List<VaultMessage> list(int vaultId, User actor) {
        vaultUseCase.getVault(vaultId, actor);
        return messages.findByVaultId(vaultId);
    }

    public String readBody(int vaultId, int messageId, User actor) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        if (vault.getStatus() != VaultStatus.RELEASED) {
            throw new ValidationException(LOCKED_MESSAGE);
        }
        return cipher.decrypt(requireMessage(vaultId, messageId).getEncryptedBody());
    }

    private Vault editableVault(int vaultId, User actor) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        if (vault.getStatus() != VaultStatus.DRAFT && vault.getStatus() != VaultStatus.SEALED) {
            throw new ValidationException("Pesan hanya dapat ditulis saat kapsul DRAFT atau SEALED");
        }
        return vault;
    }

    private void validate(Integer recipientMemberId, int vaultId, User actor, String title, String body) {
        if (title == null || title.isBlank()) {
            throw new ValidationException("Judul pesan wajib diisi");
        }
        if (title.strip().length() > MAX_TITLE_LENGTH) {
            throw new ValidationException("Judul pesan maksimal 150 karakter");
        }
        if (body == null || body.isBlank()) {
            throw new ValidationException("Isi pesan wajib diisi");
        }
        if (body.length() > MAX_BODY_LENGTH) {
            throw new ValidationException("Isi pesan maksimal 5000 karakter");
        }
        if (recipientMemberId != null) {
            vaultUseCase.getMember(vaultId, recipientMemberId, actor);
        }
    }

    private VaultMessage requireMessage(int vaultId, int messageId) {
        VaultMessage message = messages.findById(messageId)
                .orElseThrow(() -> new EntityNotFoundException(messageId, "Pesan"));
        if (message.getVaultId() != vaultId) {
            throw new EntityNotFoundException(messageId, "Pesan");
        }
        return message;
    }
}
