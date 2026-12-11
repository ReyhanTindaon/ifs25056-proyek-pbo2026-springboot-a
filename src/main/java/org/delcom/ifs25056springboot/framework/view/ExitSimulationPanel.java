package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.UI;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.usecase.FairnessAiUseCase;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.ExitSimulator.ExitParams;
import org.delcom.ifs25056springboot.usecase.ExitSimulator.LeaverType;
import org.delcom.ifs25056springboot.usecase.ExitSimulator.ScenarioResult;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class ExitSimulationPanel extends VerticalLayout {
    private final int vaultId;
    private final User actor;
    private final Vault vault;
    private final List<VaultMember> members;
    private final List<MemberRole> roles;
    private final ContributionUseCase contributionUseCase;
    private final VaultUseCase vaultUseCase;
    private final ExitSimulator simulator;
    private final FairnessAiUseCase aiUseCase;
    private final KapsulKunciPresenter presenter;
    private final Runnable afterApplied;
    private final ComboBox<VaultMember> leaver = new ComboBox<>("Anggota keluar");
    private final Select<LeaverType> leaverType = new Select<>();
    private final DatePicker exitDate = new DatePicker("Tanggal keluar");
    private final IntegerField vestingMonths = new IntegerField("Vesting (bulan)");
    private final IntegerField cliffMonths = new IntegerField("Cliff (bulan)");
    private final TextField goodFactor = new TextField("Faktor GOOD_LEAVER");
    private final TextField badFactor = new TextField("Faktor BAD_LEAVER");
    private final TextField availableCash = new TextField("Kas tersedia (Rp)");
    private final Grid<ScenarioResult> scenarios = new Grid<>();
    private final Paragraph simulationSummary = new Paragraph("Atur parameter, lalu pilih Simulasikan.");
    private final Paragraph recommendation = new Paragraph();
    private final Button explain = new Button("Minta penjelasan AI");
    private final ProgressBar aiLoading = new ProgressBar();
    private final Paragraph aiExplanation = new Paragraph();
    private final Paragraph aiSuggestions = new Paragraph();
    private final Button apply = new Button("Terapkan");
    private ExitSimulator.SimulationResult lastResult;
    private long explanationRequestId;

    ExitSimulationPanel(int vaultId, User actor, Vault vault, List<VaultMember> members, List<MemberRole> roles,
                        ContributionUseCase contributionUseCase, VaultUseCase vaultUseCase,
                        ExitSimulator simulator, FairnessAiUseCase aiUseCase, KapsulKunciPresenter presenter,
                        Runnable afterApplied) {
        this.vaultId = vaultId;
        this.actor = actor;
        this.vault = vault;
        this.members = List.copyOf(members);
        this.roles = List.copyOf(roles);
        this.contributionUseCase = contributionUseCase;
        this.vaultUseCase = vaultUseCase;
        this.simulator = simulator;
        this.aiUseCase = aiUseCase;
        this.presenter = presenter;
        this.afterApplied = afterApplied;
        configureForm();
        leaver.addValueChangeListener(event -> invalidate());
        leaverType.addValueChangeListener(event -> invalidate());
        exitDate.addValueChangeListener(event -> invalidate());
        vestingMonths.addValueChangeListener(event -> invalidate());
        cliffMonths.addValueChangeListener(event -> invalidate());
        goodFactor.addValueChangeListener(event -> invalidate());
        badFactor.addValueChangeListener(event -> invalidate());
        availableCash.addValueChangeListener(event -> invalidate());
        configureGrid();
        Button run = new Button("Simulasikan", event -> simulate());
        run.addClassName("kk-touch-button");
        explain.setEnabled(false);
        explain.addClassName("kk-touch-button");
        aiLoading.setIndeterminate(true);
        aiLoading.setVisible(false);
        explain.addClickListener(event -> explainSimulation());
        apply.setEnabled(false);
        apply.addClassName("kk-touch-button");
        apply.addClickListener(event -> confirmApply());
        HorizontalLayout leaverRow = new HorizontalLayout(leaver, leaverType, exitDate);
        leaverRow.addClassName("kk-responsive-row");
        HorizontalLayout parametersRow = new HorizontalLayout(
                vestingMonths, cliffMonths, goodFactor, badFactor, availableCash);
        parametersRow.addClassName("kk-responsive-row");
        add(new H2("Simulator keluarnya anggota"),
                new Paragraph("Simulasi tidak mengubah data kapsul. Penerapan hanya menandai anggota sebagai LEFT."),
                leaverRow, parametersRow,
                run, simulationSummary, scenarios, recommendation, explain, aiLoading, aiExplanation,
                aiSuggestions, apply);
    }

    private void configureForm() {
        leaver.setItems(members.stream().filter(member -> member.getStatus() == VaultMemberStatus.ACTIVE).toList());
        leaver.setItemLabelGenerator(VaultMember::getName);
        leaverType.setLabel("Jenis leaver");
        leaverType.setItems(LeaverType.values());
        leaverType.setItemLabelGenerator(type -> type == LeaverType.GOOD_LEAVER
                ? "Anggota keluar dengan itikad baik" : "Anggota keluar dengan pelanggaran");
        leaverType.setValue(LeaverType.GOOD_LEAVER);
        exitDate.setValue(LocalDate.now());
        vestingMonths.setMin(1);
        vestingMonths.setValue(24);
        cliffMonths.setMin(0);
        cliffMonths.setValue(3);
        goodFactor.setValue("1.0");
        badFactor.setValue("0.5");
        availableCash.setValue("0");
    }

    private void configureGrid() {
        Map<Integer, String> memberNames = members.stream()
                .collect(Collectors.toMap(VaultMember::getId, VaultMember::getName));
        scenarios.addColumn(item -> schemeLabel(item.scheme())).setHeader("Skema");
        scenarios.addColumn(item -> presenter.formatRupiah(item.cashPayment())).setHeader("Pembayaran");
        scenarios.addColumn(item -> presenter.formatPercent(item.maxShareChangePp()))
                .setHeader("Perubahan porsi maksimum");
        scenarios.addColumn(item -> item.cashEligible() ? "Layak" : "Kas tidak cukup").setHeader("Kelayakan kas");
        scenarios.addColumn(item -> item.shares().stream()
                .map(share -> memberNames.getOrDefault(share.memberId(), share.memberName()) + " "
                        + presenter.formatPercent(share.sharePercent()))
                .collect(Collectors.joining("; "))).setHeader("Porsi baru semua anggota").setFlexGrow(1);
        scenarios.setAllRowsVisible(true);
        scenarios.setMinHeight("7rem");
        scenarios.setWidthFull();
    }

    private void simulate() {
        try {
            if (leaver.getValue() == null) {
                ViewKit.error("Pilih anggota keluar");
                return;
            }
            ExitParams params = new ExitParams(required(vestingMonths), required(cliffMonths),
                    decimal(goodFactor), decimal(badFactor), decimal(availableCash));
            lastResult = simulator.simulate(vault, leaver.getValue(), leaverType.getValue(), exitDate.getValue(),
                    params, members, roles, contributionUseCase.list(vaultId, actor, null, null, null));
            explain.setEnabled(true);
            scenarios.setItems(lastResult.scenarios());
            simulationSummary.setText("Masa kontribusi VERIFIED: " + lastResult.monthsWorked()
                    + " bulan · vested " + presenter.formatPercent(lastResult.vestedRatio().movePointRight(2))
                    + " · nilai keluar " + presenter.formatRupiah(lastResult.exitValue())
                    + " · modal terverifikasi " + presenter.formatRupiah(lastResult.capitalReturned())
                    + " · IP kembali ke kapsul " + presenter.formatRupiah(lastResult.ipReturnedToVault()));
            ScenarioResult selected = lastResult.scenarios().stream()
                    .filter(item -> item.scheme() == lastResult.recommendedScheme()).findFirst().orElseThrow();
            recommendation.setText("Rekomendasi: " + schemeLabel(lastResult.recommendedScheme())
                    + " — " + String.join(" ", lastResult.recommendationReasons())
                    + " Kas: " + (selected.cashEligible() ? "layak" : "tidak cukup") + ".");
            apply.setEnabled(selected.cashEligible());
        } catch (NumberFormatException exception) {
            ViewKit.error("Periksa format angka parameter simulator");
        } catch (IllegalArgumentException exception) {
            ViewKit.error(exception.getMessage());
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void confirmApply() {
        if (lastResult == null || leaver.getValue() == null) {
            ViewKit.error("Jalankan simulasi sebelum menerapkan hasil");
            return;
        }
        int memberId = leaver.getValue().getId();
        String memberName = leaver.getValue().getName();
        Dialog dialog = new Dialog();
        dialog.add(new Paragraph("Tandai " + memberName
                + " sebagai LEFT? Tindakan ini mengecualikan anggota dari perhitungan porsi berikutnya."));
        Button confirm = new Button("Konfirmasi", event -> {
            try {
                if (lastResult == null || leaver.getValue() == null || leaver.getValue().getId() != memberId) {
                    dialog.close();
                    ViewKit.error("Jalankan ulang simulasi untuk anggota yang dipilih");
                    return;
                }
                vaultUseCase.markMemberLeft(vaultId, memberId, actor);
                dialog.close();
                ViewKit.success("Anggota ditandai keluar");
                afterApplied.run();
            } catch (DomainException exception) {
                ViewKit.error(exception.getMessage());
            }
        });
        dialog.add(new HorizontalLayout(confirm, new Button("Batal", event -> dialog.close())));
        dialog.open();
    }

    private void explainSimulation() {
        if (lastResult == null) {
            ViewKit.error("Jalankan simulasi sebelum meminta penjelasan AI");
            return;
        }
        ExitSimulator.SimulationResult result = lastResult;
        long requestId = ++explanationRequestId;
        UI ui = UI.getCurrent();
        explain.setEnabled(false);
        aiLoading.setVisible(true);
        aiExplanation.setText("");
        aiSuggestions.setText("");
        aiUseCase.explainExit(result).whenComplete((answer, failure) -> ui.access(() -> {
            if (requestId != explanationRequestId || result != lastResult) {
                return;
            }
            aiLoading.setVisible(false);
            explain.setEnabled(true);
            if (failure != null) {
                aiExplanation.setText("Penjelasan AI tidak tersedia. Hasil deterministik tetap ditampilkan.");
                aiSuggestions.setText("Gunakan nilai keluar dan perbandingan skema yang ditampilkan untuk meninjau keputusan.");
            } else {
                aiExplanation.setText(answer.explanation().explanation());
                aiSuggestions.setText(answer.explanation().suggestions());
            }
        }));
    }

    private void invalidate() {
        explanationRequestId++;
        lastResult = null;
        explain.setEnabled(false);
        aiLoading.setVisible(false);
        aiExplanation.setText("");
        aiSuggestions.setText("");
        scenarios.setItems(List.of());
        recommendation.setText("");
        simulationSummary.setText("Parameter berubah. Jalankan Simulasikan kembali.");
        apply.setEnabled(false);
    }

    private static String schemeLabel(ExitSimulator.Scheme scheme) {
        return switch (scheme) {
            case REDISTRIBUTION -> "A · Redistribusi proporsional";
            case CASH_BUYOUT -> "B · Buyout tunai";
            case HYBRID -> "C · Hibrida";
        };
    }

    private static BigDecimal decimal(TextField field) {
        String value = field.getValue();
        if (value == null || value.isBlank()) {
            throw new NumberFormatException("Nilai wajib diisi");
        }
        return new BigDecimal(value.strip());
    }

    private static int required(IntegerField field) {
        if (field.getValue() == null) {
            throw new NumberFormatException("Jumlah bulan wajib diisi");
        }
        return field.getValue();
    }
}
