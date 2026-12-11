package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.UI;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.FairnessAiUseCase;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class FairnessPanel extends VerticalLayout {
    FairnessPanel(int vaultId, User actor, List<VaultMember> members, List<MemberRole> roles,
                  ContributionUseCase contributionUseCase, FairnessAnalyzer analyzer,
                  FairnessAiUseCase aiUseCase, KapsulKunciPresenter presenter) {
        List<Contribution> contributions = contributionUseCase.list(vaultId, actor, null, null, null);
        FairnessAnalyzer.AnalysisResult result = analyzer.analyze(contributions, members, roles);
        Map<Integer, String> memberNames = members.stream()
                .collect(Collectors.toMap(VaultMember::getId, VaultMember::getName));
        Map<Integer, String> contributionSummaries = contributions.stream().collect(Collectors.toMap(
                Contribution::getId, presenter::formatContributionSummary));
        H2 score = new H2("Skor kewajaran: " + result.score() + "/100");
        Paragraph emptyState = new Paragraph("Belum ditemukan temuan kewajaran.");
        emptyState.setVisible(result.findings().isEmpty());

        Grid<FairnessAnalyzer.Finding> findings = new Grid<>();
        findings.addComponentColumn(finding -> severityBadge(finding.severity())).setHeader("Tingkat");
        findings.addColumn(finding -> presenter.formatFairnessRule(finding.ruleCode())).setHeader("Pemeriksaan");
        findings.addColumn(finding -> memberNames.getOrDefault(finding.memberId(), "Anggota tidak ditemukan"))
                .setHeader("Anggota");
        findings.addColumn(finding -> contributionSummaries.getOrDefault(finding.contributionId(),
                "Kontribusi tidak ditemukan")).setHeader("Kontribusi");
        findings.addComponentColumn(finding -> {
            Span message = new Span(finding.message());
            message.getElement().setAttribute("title", finding.message());
            message.addClassName("kk-wrapping-cell");
            return message;
        }).setHeader("Temuan").setFlexGrow(1);
        findings.setItems(result.findings());
        findings.setAllRowsVisible(true);
        findings.setMinHeight("7rem");
        findings.setWidthFull();
        findings.addClassName("kk-wrapping-grid");
        Button explain = new Button("Minta penjelasan AI");
        explain.addClassName("kk-touch-button");
        ProgressBar loading = new ProgressBar();
        loading.setIndeterminate(true);
        loading.setVisible(false);
        Paragraph explanation = new Paragraph();
        Paragraph suggestions = new Paragraph();
        explain.addClickListener(event -> {
            UI ui = UI.getCurrent();
            explain.setEnabled(false);
            loading.setVisible(true);
            aiUseCase.explainFindings(result.findings(), result.score()).whenComplete((answer, failure) ->
                    ui.access(() -> {
                        loading.setVisible(false);
                        explain.setEnabled(true);
                        if (failure != null) {
                            explanation.setText("Penjelasan AI tidak tersedia. Hasil deterministik tetap ditampilkan.");
                            suggestions.setText("Gunakan daftar temuan kewajaran yang ditampilkan untuk meninjau data.");
                        } else {
                            explanation.setText(answer.explanation().explanation());
                            suggestions.setText(answer.explanation().suggestions());
                        }
                    }));
        });
        add(score, emptyState, findings, explain, loading, explanation, suggestions);
    }

    private static Span severityBadge(FairnessAnalyzer.Severity severity) {
        Span badge = new Span(switch (severity) {
            case CRITICAL -> "Kritis";
            case WARNING -> "Peringatan";
            case INFO -> "Info";
        });
        badge.addClassName("kk-severity-badge");
        badge.addClassName("kk-severity-" + severity.name().toLowerCase(java.util.Locale.ROOT));
        return badge;
    }
}
