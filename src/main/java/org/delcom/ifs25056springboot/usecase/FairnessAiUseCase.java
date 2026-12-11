package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.exception.AiServiceException;
import org.delcom.ifs25056springboot.domain.service.AiExplanation;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class FairnessAiUseCase {
    private static final AiExplanation UNAVAILABLE = new AiExplanation(
            "Penjelasan AI tidak tersedia. Hasil deterministik tetap ditampilkan.",
            "Gunakan temuan dan hasil simulasi deterministik untuk meninjau keputusan.");

    private final IFairnessAiService aiService;

    public FairnessAiUseCase(IFairnessAiService aiService) {
        if (aiService == null) {
            throw new IllegalArgumentException("Layanan penjelasan AI wajib diisi");
        }
        this.aiService = aiService;
    }

    public CompletableFuture<ExplanationResult> explainFindings(List<FairnessAnalyzer.Finding> findings, int score) {
        return CompletableFuture.supplyAsync(() -> invoke(() -> aiService.explainFindings(findings, score)));
    }

    public CompletableFuture<ExplanationResult> explainExit(ExitSimulator.SimulationResult simulationResult) {
        return CompletableFuture.supplyAsync(() -> invoke(() -> aiService.explainExit(simulationResult)));
    }

    private static ExplanationResult invoke(Supplier<AiExplanation> request) {
        try {
            return new ExplanationResult(request.get(), true);
        } catch (AiServiceException exception) {
            return new ExplanationResult(UNAVAILABLE, false);
        }
    }

    public record ExplanationResult(AiExplanation explanation, boolean available) {
    }
}
