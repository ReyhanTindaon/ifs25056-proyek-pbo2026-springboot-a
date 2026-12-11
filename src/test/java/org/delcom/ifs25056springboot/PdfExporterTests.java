package org.delcom.ifs25056springboot;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.delcom.ifs25056springboot.adapter.export.PdfExporter;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.usecase.DashboardUseCase;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfExporterTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2025-03-04T05:06:00Z"), ZoneOffset.UTC);

    @Test
    void exportsReportWithVaultMemberFindingsAndClockDate() throws Exception {
        byte[] pdf = PdfExporter.export(dashboard(VaultStatus.DRAFT, "Kapsul Demo", "Ringkasan pemilik",
                List.of(member("Ayu & Bima", "Pengembang")), List.of(new FairnessAnalyzer.Finding(
                        FairnessAnalyzer.Severity.WARNING, "DUPLICATE_ENTRY", 1, 4,
                        "Kontribusi perlu ditinjau.")), fullCounts()), CLOCK);
        assertTrue(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF-"));
        String text = extract(pdf).replaceAll("\\s+", " ");
        assertTrue(text.contains("Kapsul Demo"), text);
        assertTrue(text.contains("Ayu & Bima"), text);
        assertTrue(text.contains("Ringkasan pemilik"));
        assertTrue(text.contains("04 Mar 2025 05:06"));
        assertTrue(text.contains("Kontribusi perlu ditinjau."));
        assertTrue(text.contains("100.00%"));
        assertTrue(text.contains("bukan akta hukum"));
    }

    @Test
    void exportsAnEmptyVaultAndHandlesBlankTextAndMissingCounts() {
        DashboardUseCase.VaultDashboard empty = dashboard(VaultStatus.SEALED, "Kapsul kosong", null,
                List.of(member("", "")), List.of(), Map.of());
        byte[] pdf = assertDoesNotThrow(() -> PdfExporter.export(empty, CLOCK));
        String text = extract(pdf).replaceAll("\\s+", " ");
        assertTrue(text.startsWith("Ringkasan Pembagian Hak"));
        assertTrue(text.contains("Belum ada kontribusi terverifikasi"));
        assertTrue(text.contains("Tidak ada temuan kewajaran."));
        assertTrue(text.contains("Menunggu: 0"));
        assertTrue(text.contains("—"));
    }

    @Test
    void supportsEmptyMemberListAndEveryVaultStatus() throws Exception {
        for (VaultStatus status : VaultStatus.values()) {
            byte[] pdf = PdfExporter.export(dashboard(status, "Vault", "Detail", List.of(), List.of(),
                    fullCounts()), CLOCK);
            assertTrue(extract(pdf).contains("Belum ada kontribusi terverifikasi"));
        }
    }

    @Test
    void generatesSafeSluggedFileNames() {
        assertEquals("kapsul-demo-r-d.pdf", PdfExporter.fileName("Kapsúl: Demo & R&D"));
        assertEquals("kapsul.pdf", PdfExporter.fileName(""));
        assertEquals("kapsul.pdf", PdfExporter.fileName("!!!"));
        assertEquals("kapsul.pdf", PdfExporter.fileName(null));
    }

    @Test
    void rejectsMissingDashboardOrClock() {
        assertThrows(IllegalArgumentException.class, () -> PdfExporter.export(null, CLOCK));
        assertThrows(IllegalArgumentException.class, () -> PdfExporter.export(
                dashboard(VaultStatus.DRAFT, "Vault", null, List.of(), List.of(), fullCounts()), null));
    }

    @Test
    void utilityClassHasPrivateConstructor() throws Exception {
        Constructor<PdfExporter> constructor = PdfExporter.class.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        constructor.setAccessible(true);
        constructor.newInstance();
    }

    private static String extract(byte[] bytes) {
        try {
            PdfReader reader = new PdfReader(bytes);
            try {
                return new PdfTextExtractor(reader).getTextFromPage(1);
            } finally {
                reader.close();
            }
        } catch (Exception exception) {
            throw new AssertionError("Tidak dapat membaca teks PDF hasil ekspor", exception);
        }
    }

    private static DashboardUseCase.VaultDashboard dashboard(
            VaultStatus status, String name, String description, List<DashboardUseCase.MemberDashboard> members,
            List<FairnessAnalyzer.Finding> findings, Map<ContributionStatus, Integer> counts) {
        BigDecimal verifiedTotal = members.stream().anyMatch(member -> !member.name().isBlank())
                ? new BigDecimal("125.00") : new BigDecimal("0.00");
        return new DashboardUseCase.VaultDashboard(1, name, status, "Belum diatur", "Progress",
                members.size(), counts, verifiedTotal, new BigDecimal("20.00"), 92, members,
                description, new RiskWeights(), new BigDecimal("10.00"), new BigDecimal("1000.00"), findings);
    }

    private static DashboardUseCase.MemberDashboard member(String name, String role) {
        return new DashboardUseCase.MemberDashboard(1, name, VaultMemberStatus.ACTIVE, role,
                new BigDecimal("2.00"), new BigDecimal("50.00"), new BigDecimal("25.00"),
                new BigDecimal("150.00"), new BigDecimal("100.00"), new BigDecimal("100.00"), 0);
    }

    private static Map<ContributionStatus, Integer> fullCounts() {
        Map<ContributionStatus, Integer> counts = new EnumMap<>(ContributionStatus.class);
        counts.put(ContributionStatus.PENDING, 2);
        counts.put(ContributionStatus.VERIFIED, 3);
        counts.put(ContributionStatus.REJECTED, 1);
        return counts;
    }
}
