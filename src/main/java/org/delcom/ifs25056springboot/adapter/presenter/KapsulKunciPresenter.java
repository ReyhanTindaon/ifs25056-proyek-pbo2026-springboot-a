package org.delcom.ifs25056springboot.adapter.presenter;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public class KapsulKunciPresenter {
    private static final int MAX_CONTRIBUTION_DESCRIPTION_LENGTH = 72;
    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
            "Jul", "Agu", "Sep", "Okt", "Nov", "Des"};

    public String formatDate(LocalDate date) {
        return date == null ? "—" : String.format("%02d %s %d", date.getDayOfMonth(),
                MONTHS[date.getMonthValue() - 1], date.getYear());
    }

    public String formatDateTime(LocalDateTime value) {
        return formatDate(value.toLocalDate()) + String.format(" %02d:%02d", value.getHour(), value.getMinute());
    }

    public String formatRupiah(BigDecimal value) {
        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID"));
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(value == null ? BigDecimal.ZERO : value);
    }

    public String formatPercent(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
                + "%";
    }

    public String formatVaultStatus(VaultStatus status) {
        return switch (status) {
            case DRAFT -> "Draf";
            case SEALED -> "Tersegel";
            case RELEASED -> "Dirilis";
            case CANCELLED -> "Dibatalkan";
        };
    }

    public String formatContributionType(ContributionType type) {
        return switch (type) {
            case HOURS -> "Jam kerja";
            case CAPITAL -> "Modal";
            case IP -> "Kekayaan intelektual";
        };
    }

    public String formatContributionStatus(ContributionStatus status) {
        return switch (status) {
            case PENDING -> "Menunggu";
            case VERIFIED -> "Terverifikasi";
            case REJECTED -> "Ditolak";
        };
    }

    public String formatFairnessRule(String ruleCode) {
        if (ruleCode == null) {
            return "Pemeriksaan kewajaran";
        }
        return switch (ruleCode) {
            case "FUTURE_DATE" -> "Tanggal kontribusi di masa depan";
            case "NON_POSITIVE_VALUE" -> "Nilai kontribusi tidak valid";
            case "HOURS_OVER_24" -> "Jam per entri melebihi 24";
            case "HOURS_OVER_16" -> "Jam per entri melebihi 16";
            case "IMPLICIT_RATE_OUTLIER" -> "Tarif implisit jauh dari tarif peran";
            case "MEMBER_HOURS_LIMIT" -> "Total jam anggota melewati batas harian";
            case "CAPITAL_IP_OVER_MEDIAN" -> "Nilai modal atau IP jauh di atas median";
            case "DUPLICATE_ENTRY" -> "Kontribusi duplikat";
            default -> "Pemeriksaan kewajaran tambahan";
        };
    }

    public String formatContributionSummary(Contribution contribution) {
        if (contribution == null) {
            return "Kontribusi tidak ditemukan";
        }
        String description = contribution.getDescription();
        if (description == null || description.isBlank()) {
            description = switch (contribution.getType()) {
                case HOURS -> contribution.getHours().toPlainString() + " jam";
                case CAPITAL -> formatRupiah(contribution.getAmount());
                case IP -> "Nilai taksiran " + formatRupiah(contribution.getAmount());
            };
        } else {
            description = description.strip();
        }
        if (description.length() > MAX_CONTRIBUTION_DESCRIPTION_LENGTH) {
            description = description.substring(0, MAX_CONTRIBUTION_DESCRIPTION_LENGTH - 1) + "…";
        }
        return formatDate(contribution.getDate()) + " · " + formatContributionType(contribution.getType())
                + " · " + description;
    }
}
