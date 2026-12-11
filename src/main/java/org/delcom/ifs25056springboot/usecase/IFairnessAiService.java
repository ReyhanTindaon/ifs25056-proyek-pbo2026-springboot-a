package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.service.AiExplanation;

import java.util.List;

public interface IFairnessAiService {
    AiExplanation explainFindings(List<FairnessAnalyzer.Finding> findings, int score);

    AiExplanation explainExit(ExitSimulator.SimulationResult simulationResult);
}
