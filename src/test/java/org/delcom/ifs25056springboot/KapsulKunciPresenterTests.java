package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KapsulKunciPresenterTests {
    private final KapsulKunciPresenter presenter = new KapsulKunciPresenter();

    @Test
    void formatsDates() {
        assertEquals("05 Des 2026", presenter.formatDate(LocalDate.of(2026, 12, 5)));
        assertEquals("—", presenter.formatDate(null));
        assertEquals("05 Des 2026 09:07", presenter.formatDateTime(LocalDateTime.of(2026, 12, 5, 9, 7)));
    }

    @Test
    void formatsRupiahAndPercent() {
        String rupiah = presenter.formatRupiah(new java.math.BigDecimal("1234.56"));
        org.junit.jupiter.api.Assertions.assertTrue(rupiah.startsWith("Rp"));
        org.junit.jupiter.api.Assertions.assertTrue(rupiah.endsWith(",56"));
        org.junit.jupiter.api.Assertions.assertTrue(presenter.formatRupiah(null).startsWith("Rp"));
        assertEquals("12.35%", presenter.formatPercent(new java.math.BigDecimal("12.345")));
        assertEquals("0.00%", presenter.formatPercent(null));
    }

    @Test
    void formatsStatusesAndContributionTypesInIndonesian() {
        assertEquals("Draf", presenter.formatVaultStatus(VaultStatus.DRAFT));
        assertEquals("Tersegel", presenter.formatVaultStatus(VaultStatus.SEALED));
        assertEquals("Dirilis", presenter.formatVaultStatus(VaultStatus.RELEASED));
        assertEquals("Dibatalkan", presenter.formatVaultStatus(VaultStatus.CANCELLED));
        assertEquals("Menunggu", presenter.formatContributionStatus(ContributionStatus.PENDING));
        assertEquals("Terverifikasi", presenter.formatContributionStatus(ContributionStatus.VERIFIED));
        assertEquals("Ditolak", presenter.formatContributionStatus(ContributionStatus.REJECTED));
        assertEquals("Jam kerja", presenter.formatContributionType(ContributionType.HOURS));
        assertEquals("Modal", presenter.formatContributionType(ContributionType.CAPITAL));
        assertEquals("Kekayaan intelektual", presenter.formatContributionType(ContributionType.IP));
    }

    @Test
    void replacesTechnicalFairnessRuleCodesWithIndonesianLabels() {
        assertEquals("Tanggal kontribusi di masa depan", presenter.formatFairnessRule("FUTURE_DATE"));
        assertEquals("Nilai kontribusi tidak valid", presenter.formatFairnessRule("NON_POSITIVE_VALUE"));
        assertEquals("Jam per entri melebihi 24", presenter.formatFairnessRule("HOURS_OVER_24"));
        assertEquals("Jam per entri melebihi 16", presenter.formatFairnessRule("HOURS_OVER_16"));
        assertEquals("Tarif implisit jauh dari tarif peran", presenter.formatFairnessRule("IMPLICIT_RATE_OUTLIER"));
        assertEquals("Total jam anggota melewati batas harian", presenter.formatFairnessRule("MEMBER_HOURS_LIMIT"));
        assertEquals("Nilai modal atau IP jauh di atas median", presenter.formatFairnessRule("CAPITAL_IP_OVER_MEDIAN"));
        assertEquals("Kontribusi duplikat", presenter.formatFairnessRule("DUPLICATE_ENTRY"));
        assertEquals("Pemeriksaan kewajaran tambahan", presenter.formatFairnessRule("UNKNOWN_RULE"));
        assertEquals("Pemeriksaan kewajaran", presenter.formatFairnessRule(null));
    }

    @Test
    void summarizesContributionDescriptionsWithTypeAndDate() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        assertEquals("05 Des 2026 · Jam kerja · 3.50 jam",
                presenter.formatContributionSummary(contribution(ContributionType.HOURS, date,
                        new BigDecimal("3.5"), null, null)));

        Contribution capital = contribution(ContributionType.CAPITAL, date, null, new BigDecimal("1234.50"), "");
        assertEquals("05 Des 2026 · Modal · " + presenter.formatRupiah(new BigDecimal("1234.50")),
                presenter.formatContributionSummary(capital));

        Contribution ip = contribution(ContributionType.IP, date, null, new BigDecimal("500.00"), null);
        assertEquals("05 Des 2026 · Kekayaan intelektual · Nilai taksiran "
                        + presenter.formatRupiah(new BigDecimal("500.00")),
                presenter.formatContributionSummary(ip));

        Contribution described = contribution(ContributionType.HOURS, date, BigDecimal.ONE, null,
                "  Catatan penting  ");
        assertEquals("05 Des 2026 · Jam kerja · Catatan penting",
                presenter.formatContributionSummary(described));

        String longDescription = "x".repeat(80);
        Contribution longEntry = contribution(ContributionType.HOURS, date, BigDecimal.ONE, null,
                longDescription);
        assertEquals("05 Des 2026 · Jam kerja · " + "x".repeat(71) + "…",
                presenter.formatContributionSummary(longEntry));
        assertEquals("Kontribusi tidak ditemukan", presenter.formatContributionSummary(null));
    }

    private static Contribution contribution(ContributionType type, LocalDate date, BigDecimal hours,
                                             BigDecimal amount, String description) {
        return new Contribution(1, 1, 1, type, date, hours, amount, description, null,
                ContributionStatus.PENDING, LocalDateTime.of(2026, 12, 5, 9, 0));
    }
}
