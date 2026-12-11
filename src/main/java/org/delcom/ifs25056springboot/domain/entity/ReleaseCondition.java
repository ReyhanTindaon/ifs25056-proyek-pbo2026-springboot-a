package org.delcom.ifs25056springboot.domain.entity;

import java.time.LocalDateTime;

public record ReleaseCondition(Type type, LocalDateTime releaseAt, Integer inactivityDays,
                               Integer requiredApprovals) {
    public enum Type {
        DATE,
        INACTIVITY,
        GUARDIAN_APPROVAL
    }

    public static ReleaseCondition date(LocalDateTime releaseAt) {
        return new ReleaseCondition(Type.DATE, releaseAt, null, null);
    }

    public static ReleaseCondition inactivity(int days) {
        return new ReleaseCondition(Type.INACTIVITY, null, days, null);
    }

    public static ReleaseCondition guardianApproval(int requiredApprovals) {
        return new ReleaseCondition(Type.GUARDIAN_APPROVAL, null, null, requiredApprovals);
    }
}
