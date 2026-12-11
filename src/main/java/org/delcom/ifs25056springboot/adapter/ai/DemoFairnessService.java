package org.delcom.ifs25056springboot.adapter.ai;

import org.delcom.ifs25056springboot.domain.service.AiExplanation;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.IFairnessAiService;

import java.util.List;
import java.util.stream.Collectors;

public class DemoFairnessService implements IFairnessAiService {
    @Override
    public AiExplanation explainFindings(List<FairnessAnalyzer.Finding> findings, int score) {
        if (findings == null || findings.stream().anyMatch(finding -> finding == null)
                || score < 0 || score > 100) {
            throw new IllegalArgumentException("Data penjelasan kewajaran tidak valid");
        }
        String rules = findings.stream().map(FairnessAnalyzer.Finding::ruleCode).distinct()
                .collect(Collectors.joining(", "));
        String explanation = findings.isEmpty()
                ? "Tidak ada temuan kewajaran yang perlu ditindaklanjuti."
                : "Skor kewajaran deterministik adalah " + score
                        + "/100. Aturan yang muncul: " + rules
                        + ". Tinjau temuan berseverity CRITICAL terlebih dahulu.";
        return new AiExplanation(explanation,
                "Periksa kembali bukti dan konteks kontribusi sebelum mengambil keputusan.");
    }

    @Override
    public AiExplanation explainExit(ExitSimulator.SimulationResult simulationResult) {
        if (simulationResult == null) {
            throw new IllegalArgumentException("Hasil simulasi keluar wajib diisi");
        }
        return new AiExplanation("Skema " + simulationResult.recommendedScheme()
                + " direkomendasikan berdasarkan hasil deterministik simulator.",
                "Tinjau kelayakan kas dan perubahan porsi pada setiap skema sebelum menerapkan keputusan.");
    }
}
