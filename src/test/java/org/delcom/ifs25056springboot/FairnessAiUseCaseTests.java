package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.domain.exception.AiServiceException;
import org.delcom.ifs25056springboot.domain.service.AiExplanation;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.FairnessAiUseCase;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.IFairnessAiService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FairnessAiUseCaseTests {
    private static final AiExplanation GENERATED = new AiExplanation("Penjelasan", "Saran");

    @Test
    void explainsBothResultsAsynchronously() throws Exception {
        Thread callingThread = Thread.currentThread();
        FairnessAiUseCase useCase = new FairnessAiUseCase(new IFairnessAiService() {
            @Override
            public AiExplanation explainFindings(List<FairnessAnalyzer.Finding> findings, int score) {
                assertEquals(85, score);
                assertEquals(1, findings.size());
                assertNotSame(callingThread, Thread.currentThread());
                return GENERATED;
            }

            @Override
            public AiExplanation explainExit(ExitSimulator.SimulationResult simulationResult) {
                assertEquals(ExitSimulator.Scheme.HYBRID, simulationResult.recommendedScheme());
                assertNotSame(callingThread, Thread.currentThread());
                return GENERATED;
            }
        });
        List<FairnessAnalyzer.Finding> findings = List.of(new FairnessAnalyzer.Finding(
                FairnessAnalyzer.Severity.WARNING, "DUPLICATE_ENTRY", 2, 5, "Duplikat."));

        FairnessAiUseCase.ExplanationResult fairness = useCase.explainFindings(findings, 85).get();
        FairnessAiUseCase.ExplanationResult exit = useCase.explainExit(simulation()).get();

        assertTrue(fairness.available());
        assertEquals(GENERATED, fairness.explanation());
        assertTrue(exit.available());
        assertEquals(GENERATED, exit.explanation());
    }

    @Test
    void returnsDeterministicFallbackWhenAiServiceFails() throws Exception {
        FairnessAiUseCase useCase = new FairnessAiUseCase(new IFairnessAiService() {
            @Override
            public AiExplanation explainFindings(List<FairnessAnalyzer.Finding> findings, int score) {
                throw new AiServiceException("provider unavailable");
            }

            @Override
            public AiExplanation explainExit(ExitSimulator.SimulationResult simulationResult) {
                throw new AiServiceException("provider unavailable");
            }
        });

        FairnessAiUseCase.ExplanationResult fairness = useCase.explainFindings(List.of(), 100).get();
        FairnessAiUseCase.ExplanationResult exit = useCase.explainExit(simulation()).get();

        assertFalse(fairness.available());
        assertFalse(exit.available());
        assertTrue(fairness.explanation().explanation().contains("Hasil deterministik"));
        assertTrue(exit.explanation().suggestions().contains("deterministik"));
    }

    @Test
    void requiresAnAiService() {
        assertThrows(IllegalArgumentException.class, () -> new FairnessAiUseCase(null));
    }

    private static ExitSimulator.SimulationResult simulation() {
        ExitSimulator.ScenarioResult scenario = new ExitSimulator.ScenarioResult(
                ExitSimulator.Scheme.HYBRID, List.of(new ExitSimulator.MemberShare(
                2, "Bima", new BigDecimal("100.00"))), new BigDecimal("20.00"),
                new BigDecimal("10.00"), true);
        return new ExitSimulator.SimulationResult(5, new BigDecimal("0.2"), new BigDecimal("100.00"),
                new BigDecimal("40.00"), new BigDecimal("0.00"), new BigDecimal("20.00"),
                List.of(scenario), ExitSimulator.Scheme.HYBRID, List.of("Rekomendasi deterministik."));
    }
}
