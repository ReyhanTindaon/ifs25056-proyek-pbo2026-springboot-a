package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.ai.DemoFairnessService;
import org.delcom.ifs25056springboot.domain.service.AiExplanation;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DemoFairnessServiceTests {
    private final DemoFairnessService service = new DemoFairnessService();

    @Test
    void explainsEmptyAndPopulatedFairnessResultsWithoutNetwork() {
        AiExplanation empty = service.explainFindings(List.of(), 100);
        AiExplanation populated = service.explainFindings(List.of(
                new FairnessAnalyzer.Finding(FairnessAnalyzer.Severity.CRITICAL, "FUTURE_DATE", 2, 8,
                        "Tanggal kontribusi berada di masa depan.")), 80);

        assertTrue(empty.explanation().contains("Tidak ada temuan"));
        assertTrue(empty.suggestions().contains("bukti"));
        assertTrue(populated.explanation().contains("80/100"));
        assertTrue(populated.suggestions().contains("bukti"));
    }

    @Test
    void explainsExitRecommendationAndRejectsInvalidInputs() {
        AiExplanation explanation = service.explainExit(simulation());

        assertTrue(explanation.explanation().contains("HYBRID"));
        assertTrue(explanation.suggestions().contains("kelayakan kas"));
        assertThrows(IllegalArgumentException.class, () -> service.explainExit(null));
        assertThrows(IllegalArgumentException.class, () -> service.explainFindings(null, 50));
        assertThrows(IllegalArgumentException.class,
                () -> service.explainFindings(java.util.Arrays.asList((FairnessAnalyzer.Finding) null), 50));
        assertThrows(IllegalArgumentException.class, () -> service.explainFindings(List.of(), -1));
        assertThrows(IllegalArgumentException.class, () -> service.explainFindings(List.of(), 101));
    }

    private static ExitSimulator.SimulationResult simulation() {
        ExitSimulator.ScenarioResult scenario = new ExitSimulator.ScenarioResult(
                ExitSimulator.Scheme.HYBRID,
                List.of(new ExitSimulator.MemberShare(1, "Ayu", new BigDecimal("100.00"))),
                new BigDecimal("50.00"), new BigDecimal("15.00"), true);
        return new ExitSimulator.SimulationResult(12, new BigDecimal("0.5000000000"),
                new BigDecimal("100.00"), new BigDecimal("60.00"), new BigDecimal("10.00"),
                new BigDecimal("50.00"), List.of(scenario), ExitSimulator.Scheme.HYBRID,
                List.of("Kas tersedia mencukupi."));
    }
}
