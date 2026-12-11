package org.delcom.ifs25056springboot.adapter.export;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfWriter;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.usecase.DashboardUseCase;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer.Finding;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

public final class PdfExporter {
    private static final KapsulKunciPresenter PRESENTER = new KapsulKunciPresenter();

    private PdfExporter() {
    }

    public static byte[] export(DashboardUseCase.VaultDashboard data, Clock clock)
            throws DocumentException, IOException {
        if (data == null || clock == null) {
            throw new IllegalArgumentException("Data dashboard dan Clock wajib diisi");
        }
        Document document = new Document(PageSize.A4.rotate(), 36, 36, 36, 36);
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            try {
                PdfWriter.getInstance(document, output);
                BaseFont documentFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI,
                        BaseFont.NOT_EMBEDDED);
                Font titleFont = new Font(documentFont, 16, Font.BOLD);
                Font headingFont = new Font(documentFont, 11, Font.BOLD);
                Font bodyFont = new Font(documentFont, 9);
                Font headerFont = new Font(documentFont, 8, Font.BOLD);
                document.open();

                document.add(new Paragraph("Ringkasan Pembagian Hak", titleFont));
                document.add(new Paragraph(data.name(), headingFont));
                document.add(new Paragraph("Deskripsi: " + valueOrDash(data.description()), bodyFont));
                document.add(new Paragraph("Status: " + statusLabel(data.status()), bodyFont));
                document.add(new Paragraph("Tanggal cetak: "
                        + PRESENTER.formatDateTime(LocalDateTime.now(clock)), bodyFont));
                document.add(new Paragraph(" "));

                addMemberTable(document, data, headerFont, bodyFont);
                document.add(new Paragraph(" "));
                document.add(new Paragraph("Parameter kalkulasi", headingFont));
                document.add(new Paragraph("Bobot jam: " + data.riskWeights().getHours().toPlainString()
                        + " · Bobot modal: " + data.riskWeights().getCapital().toPlainString()
                        + " · Bobot IP: " + data.riskWeights().getIp().toPlainString(), bodyFont));
                document.add(new Paragraph("Pool royalti: " + PRESENTER.formatPercent(data.royaltyPoolPercent())
                        + " · Pendapatan royalti: " + PRESENTER.formatRupiah(data.royaltyRevenue()), bodyFont));
                document.add(new Paragraph(" "));

                addFairness(document, data.fairnessScore(), data.findings(), headingFont, bodyFont);
                document.add(new Paragraph(" "));
                addVerificationSummary(document, data.contributionCounts(), headingFont, bodyFont);
                document.add(new Paragraph(" "));
                document.add(new Paragraph("Catatan: Dokumen ini merupakan ringkasan, bukan akta hukum.",
                        bodyFont));
            } finally {
                document.close();
            }
            return output.toByteArray();
        }
    }

    public static String fileName(String vaultName) {
        String normalized = Normalizer.normalize(vaultName == null ? "" : vaultName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        return normalized.isBlank() ? "kapsul.pdf" : normalized + ".pdf";
    }

    private static void addMemberTable(Document document, DashboardUseCase.VaultDashboard data,
                                       Font headerFont, Font bodyFont) throws DocumentException {
        document.add(new Paragraph("Rincian anggota", headerFont));
        PdfPTable table = new PdfPTable(new float[]{2.2f, 1.4f, 0.8f, 1.3f, 1.3f, 1.5f, 1.0f, 1.5f});
        table.setWidthPercentage(100);
        addHeader(table, "Anggota", headerFont);
        addHeader(table, "Peran", headerFont);
        addHeader(table, "Jam", headerFont);
        addHeader(table, "Modal", headerFont);
        addHeader(table, "Nilai IP", headerFont);
        addHeader(table, "Total terbobot", headerFont);
        addHeader(table, "Porsi", headerFont);
        addHeader(table, "Estimasi royalti", headerFont);
        if (data.members().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Belum ada anggota.", bodyFont));
            empty.setColspan(8);
            table.addCell(empty);
        } else {
            for (DashboardUseCase.MemberDashboard member : data.members()) {
                addCell(table, member.name(), bodyFont);
                addCell(table, member.roleName(), bodyFont);
                addCell(table, member.verifiedHours().toPlainString(), bodyFont);
                addCell(table, PRESENTER.formatRupiah(member.verifiedCapital()), bodyFont);
                addCell(table, PRESENTER.formatRupiah(member.verifiedIp()), bodyFont);
                addCell(table, PRESENTER.formatRupiah(member.verifiedWeightedValue()), bodyFont);
                addCell(table, PRESENTER.formatPercent(member.sharePercent()), bodyFont);
                addCell(table, PRESENTER.formatRupiah(member.royaltyEstimate()), bodyFont);
            }
        }
        document.add(table);
        if (data.verifiedWeightedTotal().signum() == 0) {
            document.add(new Paragraph("Belum ada kontribusi terverifikasi.", bodyFont));
        }
    }

    private static void addFairness(Document document, int score, java.util.List<Finding> findings,
                                    Font headingFont, Font bodyFont) throws DocumentException {
        document.add(new Paragraph("Kewajaran kontribusi — skor " + score + " / 100", headingFont));
        if (findings.isEmpty()) {
            document.add(new Paragraph("Tidak ada temuan kewajaran.", bodyFont));
            return;
        }
        for (Finding finding : findings) {
            document.add(new Paragraph(finding.severity() + " · " + finding.ruleCode() + " · "
                    + finding.message(), bodyFont));
        }
    }

    private static void addVerificationSummary(Document document, Map<ContributionStatus, Integer> counts,
                                               Font headingFont, Font bodyFont) throws DocumentException {
        document.add(new Paragraph("Ringkasan verifikasi", headingFont));
        document.add(new Paragraph("Disetujui: " + count(counts, ContributionStatus.VERIFIED)
                + " · Ditolak: " + count(counts, ContributionStatus.REJECTED)
                + " · Menunggu: " + count(counts, ContributionStatus.PENDING), bodyFont));
    }

    private static int count(Map<ContributionStatus, Integer> counts, ContributionStatus status) {
        return counts.getOrDefault(status, 0);
    }

    private static void addHeader(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new java.awt.Color(222, 235, 231));
        table.addCell(cell);
    }

    private static void addCell(PdfPTable table, String text, Font font) {
        table.addCell(new Phrase(valueOrDash(text), font));
    }

    private static String valueOrDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private static String statusLabel(VaultStatus status) {
        return switch (status) {
            case DRAFT -> "Draf";
            case SEALED -> "Tersegel";
            case RELEASED -> "Dirilis";
            case CANCELLED -> "Dibatalkan";
        };
    }
}
