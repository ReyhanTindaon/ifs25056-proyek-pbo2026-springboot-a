package org.delcom.ifs25056springboot.domain.entity;

public class VaultMember {
    private final int id;
    private final int vaultId;
    private String name;
    private String email;
    private int roleId;
    private VaultMemberStatus status;

    public VaultMember(int id, int vaultId, String name, String email, int roleId) {
        this(id, vaultId, name, email, roleId, VaultMemberStatus.ACTIVE);
    }

    public VaultMember(int id, int vaultId, String name, String email, int roleId, VaultMemberStatus status) {
        this.id = id;
        this.vaultId = vaultId;
        this.name = name;
        this.email = email;
        this.roleId = roleId;
        this.status = status;
    }

    public int getId() { return id; }
    public int getVaultId() { return vaultId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public int getRoleId() { return roleId; }
    public VaultMemberStatus getStatus() { return status; }

    public void update(String name, String email, int roleId) {
        this.name = name;
        this.email = email;
        this.roleId = roleId;
    }

    public void markLeft() {
        status = VaultMemberStatus.LEFT;
    }
}
