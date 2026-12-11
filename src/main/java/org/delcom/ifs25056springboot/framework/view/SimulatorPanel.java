package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.FairnessAiUseCase;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;

import java.util.List;

final class SimulatorPanel extends VerticalLayout {
    SimulatorPanel(int vaultId, User actor, Vault vault, List<VaultMember> members, List<MemberRole> roles,
                   ContributionUseCase contributionUseCase, VaultUseCase vaultUseCase,
                   FairnessAnalyzer fairnessAnalyzer, ExitSimulator exitSimulator, FairnessAiUseCase aiUseCase,
                   KapsulKunciPresenter presenter, Runnable afterExitApplied) {
        add(new H2("Analisis kewajaran"),
                new FairnessPanel(vaultId, actor, members, roles, contributionUseCase, fairnessAnalyzer,
                        aiUseCase, presenter),
                new ExitSimulationPanel(vaultId, actor, vault, members, roles, contributionUseCase, vaultUseCase,
                        exitSimulator, aiUseCase, presenter, afterExitApplied));
    }
}
