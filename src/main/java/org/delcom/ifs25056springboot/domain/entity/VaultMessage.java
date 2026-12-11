package org.delcom.ifs25056springboot.domain.entity;

import java.time.LocalDateTime;

public class VaultMessage {
    private final int id;
    private final int vaultId;
    private Integer recipientMemberId;
    private String title;
    private String encryptedBody;
    private final LocalDateTime createdAt;

    public VaultMessage(int id, int vaultId, Integer recipientMemberId, String title, String encryptedBody,
                        LocalDateTime createdAt) {
        this.id = id;
        this.vaultId = vaultId;
        this.recipientMemberId = recipientMemberId;
        this.title = title;
        this.encryptedBody = encryptedBody;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public int getVaultId() { return vaultId; }
    public Integer getRecipientMemberId() { return recipientMemberId; }
    public String getTitle() { return title; }
    public String getEncryptedBody() { return encryptedBody; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void update(Integer recipientMemberId, String title, String encryptedBody) {
        this.recipientMemberId = recipientMemberId;
        this.title = title;
        this.encryptedBody = encryptedBody;
    }
}
