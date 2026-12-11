package org.delcom.ifs25056springboot.framework.view;

import com.lowagie.text.DocumentException;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import org.delcom.ifs25056springboot.adapter.export.PdfExporter;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.adapter.presenter.SvgCharts;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.framework.auth.AuthSession;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.delcom.ifs25056springboot.usecase.VaultMessageUseCase;
import org.delcom.ifs25056springboot.usecase.FairnessAiUseCase;
import org.delcom.ifs25056springboot.usecase.ReleaseUseCase;
import org.delcom.ifs25056springboot.usecase.DashboardUseCase;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Route(value = "vaults/:vaultId", layout = MainLayout.class)
@PageTitle("Detail Kapsul | KapsulKunci")
public class VaultDetailView extends VerticalLayout implements BeforeEnterObserver {
    private final transient IUserRepository users;
    private final transient VaultUseCase vaultUseCase;
    private final transient ContributionUseCase contributionUseCase;
    private final transient FairnessAnalyzer fairnessAnalyzer;
    private final transient ExitSimulator exitSimulator;
    private final transient FairnessAiUseCase fairnessAiUseCase;
    private final transient VaultMessageUseCase vaultMessageUseCase;
    private final transient ReleaseUseCase releaseUseCase;
    private final transient DashboardUseCase dashboardUseCase;
    private final transient SvgCharts charts;
    private final transient Clock applicationClock;
    private final KapsulKunciPresenter presenter = new KapsulKunciPresenter();
    private final Tabs tabs = new Tabs();
    private final VerticalLayout content = new VerticalLayout();
    private final TextField vaultName = new TextField("Nama kapsul");
    private final TextArea vaultDescription = new TextArea("Deskripsi");
    private final Select<VaultStatus> vaultStatus = new Select<>();
    private final IntegerField requiredApprovals = new IntegerField("Persetujuan wajib");
    private final TextField roleName = new TextField("Nama peran");
    private final TextField roleRate = eagerField("Tarif per jam (Rp)");
    private final Button saveRole = new Button("Tambah peran");
    private final Grid<MemberRole> roleGrid = new Grid<>();
    private final TextField memberName = new TextField("Nama anggota");
    private final TextField memberEmail = new TextField("Email (opsional)");
    private final ComboBox<MemberRole> memberRole = new ComboBox<>("Peran");
    private final Button saveMember = new Button("Tambah anggota");
    private final Grid<VaultMember> memberGrid = new Grid<>();
    private final TextField hoursWeight = eagerField("Bobot jam");
    private final TextField capitalWeight = eagerField("Bobot modal");
    private final TextField ipWeight = eagerField("Bobot IP");
    private final TextField royaltyPool = eagerField("Pool royalti (%)");
    private final TextField royaltyRevenue = eagerField("Pendapatan royalti (Rp)");
    private final VerticalLayout roleRateFields = new VerticalLayout();
    private final Paragraph calculationStatus = new Paragraph();
    private final Grid<CalculationLine> allocations = new Grid<>();
    private final Map<Integer, TextField> roleRateInputs = new HashMap<>();
    private User actor;
    private int vaultId;
    private Integer editingRoleId;
    private Integer editingMemberId;
    private boolean loading;
    private List<MemberRole> currentRoles = List.of();
    private List<VaultMember> currentMembers = List.of();
    private Vault currentVault;

    public VaultDetailView(IUserRepository users, VaultUseCase vaultUseCase,
                           ContributionUseCase contributionUseCase, FairnessAnalyzer fairnessAnalyzer,
                           ExitSimulator exitSimulator, FairnessAiUseCase fairnessAiUseCase,
                           VaultMessageUseCase vaultMessageUseCase, ReleaseUseCase releaseUseCase,
                           DashboardUseCase dashboardUseCase, SvgCharts charts, Clock applicationClock) {
        this.users = users;
        this.vaultUseCase = vaultUseCase;
        this.contributionUseCase = contributionUseCase;
        this.fairnessAnalyzer = fairnessAnalyzer;
        this.exitSimulator = exitSimulator;
        this.fairnessAiUseCase = fairnessAiUseCase;
        this.vaultMessageUseCase = vaultMessageUseCase;
        this.releaseUseCase = releaseUseCase;
        this.dashboardUseCase = dashboardUseCase;
        this.charts = charts;
        this.applicationClock = applicationClock;
        Tab overview = new Tab("Ringkasan");
        Tab people = new Tab("Anggota & Peran");
        Tab calculatorTab = new Tab("Kalkulator");
        Tab contributionsTab = new Tab("Log Kontribusi");
        Tab simulatorTab = new Tab("Simulator AI");
        Tab messagesTab = new Tab("Pesan & Jadwal");
        tabs.add(overview, people, contributionsTab, calculatorTab, simulatorTab, messagesTab);
        tabs.setWidthFull();
        tabs.addClassName("kk-scroll-tabs");
        tabs.getElement().setAttribute("aria-label", "Bagian detail kapsul");
        tabs.addSelectedChangeListener(event -> showSelectedTab());
        saveRole.addClickListener(event -> persistRole());
        saveMember.addClickListener(event -> persistMember());
        content.setWidthFull();
        content.addClassName("kk-view-content");
        add(tabs, content);
        configureGrids();
        configureLiveFields();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        actor = AuthSession.currentUser(users).orElse(null);
        if (actor == null) {
            event.forwardTo(LoginRedirectView.class);
            return;
        }
        try {
            vaultId = Integer.parseInt(event.getRouteParameters().get("vaultId").orElseThrow());
            Vault vault = vaultUseCase.getVault(vaultId, actor);
            loadVault(vault);
        } catch (NumberFormatException exception) {
            ViewKit.error("ID kapsul tidak valid");
            event.forwardTo(VaultListView.class);
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
            event.forwardTo(VaultListView.class);
        }
    }

    private void configureGrids() {
        roleGrid.addColumn(MemberRole::getName).setHeader("Peran");
        roleGrid.addColumn(role -> presenter.formatRupiah(role.getHourlyRate())).setHeader("Tarif per jam");
        roleGrid.addComponentColumn(role -> {
            HorizontalLayout actions = new HorizontalLayout(
                    new Button("Ubah", event -> editRole(role)),
                    new Button("Hapus", event -> removeRole(role)));
            actions.addClassName("kk-grid-actions");
            return actions;
        }).setHeader("Aksi").setWidth("12rem").setFlexGrow(0);
        memberGrid.addColumn(VaultMember::getName).setHeader("Nama");
        memberGrid.addColumn(member -> member.getEmail() == null ? "—" : member.getEmail()).setHeader("Email");
        memberGrid.addColumn(member -> currentRoles.stream().filter(role -> role.getId() == member.getRoleId())
                .map(MemberRole::getName).findFirst().orElse("Peran tidak ditemukan")).setHeader("Peran");
        memberGrid.addColumn(member -> member.getStatus() == VaultMemberStatus.ACTIVE ? "Aktif" : "Keluar")
                .setHeader("Status");
        memberGrid.addComponentColumn(member -> {
            HorizontalLayout actions = new HorizontalLayout(
                    new Button("Ubah", event -> editMember(member)),
                    new Button("Hapus", event -> removeMember(member)));
            actions.addClassName("kk-grid-actions");
            return actions;
        }).setHeader("Aksi").setWidth("12rem").setFlexGrow(0);
        allocations.addColumn(CalculationLine::memberName).setHeader("Anggota");
        allocations.addColumn(line -> presenter.formatPercent(line.sharePercent())).setHeader("Porsi hak");
        allocations.addColumn(line -> presenter.formatRupiah(line.royalty())).setHeader("Royalti");
        for (Grid<?> grid : List.of(roleGrid, memberGrid, allocations)) {
            grid.setAllRowsVisible(true);
            grid.setMinHeight("7rem");
            grid.setWidthFull();
        }
        roleGrid.getElement().setAttribute("aria-label", "Daftar peran kapsul");
        memberGrid.getElement().setAttribute("aria-label", "Daftar anggota kapsul");
        allocations.getElement().setAttribute("aria-label", "Pratinjau pembagian hak dan royalti");
    }

    private void configureLiveFields() {
        for (TextField field : List.of(hoursWeight, capitalWeight, ipWeight, royaltyPool, royaltyRevenue)) {
            field.addValueChangeListener(event -> recalculate());
        }
        roleRate.addValueChangeListener(event -> recalculate());
    }

    private void loadVault(Vault vault) {
        currentVault = vault;
        loading = true;
        vaultName.setValue(vault.getName());
        vaultDescription.setValue(vault.getDescription() == null ? "" : vault.getDescription());
        vaultStatus.setItems(VaultStatus.values());
        vaultStatus.setItemLabelGenerator(presenter::formatVaultStatus);
        vaultStatus.setValue(vault.getStatus());
        requiredApprovals.setMin(1);
        requiredApprovals.setValue(vault.getRequiredApprovals());
        currentRoles = vaultUseCase.listRoles(vaultId, actor);
        currentMembers = vaultUseCase.listMembers(vaultId, actor);
        roleGrid.setItems(currentRoles);
        memberGrid.setItems(currentMembers);
        memberRole.setItems(currentRoles);
        memberRole.setItemLabelGenerator(MemberRole::getName);
        hoursWeight.setValue(vault.getRiskWeights().getHours().toPlainString());
        capitalWeight.setValue(vault.getRiskWeights().getCapital().toPlainString());
        ipWeight.setValue(vault.getRiskWeights().getIp().toPlainString());
        royaltyPool.setValue(vault.getRoyaltyPoolPercent().toPlainString());
        royaltyRevenue.setValue(vault.getRoyaltyRevenue().toPlainString());
        populateRoleRateInputs();
        loading = false;
        recalculate();
        showSelectedTab();
    }

    private void showSelectedTab() {
        content.removeAll();
        String label = tabs.getSelectedTab() == null ? "Ringkasan" : tabs.getSelectedTab().getLabel();
        switch (label) {
            case "Anggota & Peran" -> content.add(buildPeoplePanel());
            case "Kalkulator" -> {
                recalculate();
                content.add(buildCalculatorPanel());
            }
            case "Log Kontribusi" -> {
                ContributionLogPanel panel = new ContributionLogPanel(vaultId, actor, currentMembers,
                        contributionUseCase, presenter);
                content.add(panel);
                panel.refresh();
            }
            case "Simulator AI" -> content.add(new SimulatorPanel(vaultId, actor, currentVault, currentMembers,
                    currentRoles, contributionUseCase, vaultUseCase, fairnessAnalyzer, exitSimulator,
                    fairnessAiUseCase, presenter, this::refreshChildren));
            case "Pesan & Jadwal" -> content.add(new VaultMessagePanel(vaultId, actor, currentVault, currentMembers,
                    vaultUseCase, vaultMessageUseCase, releaseUseCase, applicationClock));
            default -> content.add(buildOverviewPanel());
        }
    }

    private VerticalLayout buildOverviewPanel() {
        VerticalLayout panel = new VerticalLayout(new H2("Ringkasan"));
        try {
            DashboardUseCase.VaultDashboard dashboard = dashboardUseCase.vault(vaultId, actor);
            panel.add(new Div(new H2("Skor kewajaran: " + dashboard.fairnessScore() + " / 100"),
                    new Paragraph("Status rilis: " + releaseUseCase.statusLabel(vaultId, actor)),
                    new Paragraph(dashboard.releaseCondition()),
                    new Paragraph(dashboard.releaseProgress())));
            panel.add(new H2("Porsi hak"),
                    new Html(charts.donut(dashboard.members().stream()
                            .map(member -> new SvgCharts.Slice(member.name(), member.sharePercent())).toList())));
            panel.add(new H2("Kontribusi terverifikasi per anggota"),
                    new Html(charts.bar(dashboard.members().stream()
                            .map(member -> new SvgCharts.BarItem(member.name(), member.verifiedWeightedValue()))
                            .toList())));
            Anchor download = new Anchor(DownloadHandler.fromInputStream(event -> {
                try {
                    byte[] content = PdfExporter.export(dashboard, applicationClock);
                    return new DownloadResponse(new ByteArrayInputStream(content),
                            PdfExporter.fileName(dashboard.name()), "application/pdf", content.length);
                } catch (DocumentException | java.io.IOException exception) {
                    return DownloadResponse.error(500, exception);
                }
            }), "Ekspor PDF");
            panel.add(download);
        } catch (DomainException exception) {
            panel.add(new Paragraph("Ringkasan belum dapat dimuat saat ini. Silakan coba lagi."));
            ViewKit.error("Ringkasan kapsul tidak dapat dimuat saat ini.");
        }
        Button save = new Button("Simpan ringkasan", event -> saveVault());
        panel.add(vaultName, vaultDescription, vaultStatus, requiredApprovals, save);
        return panel;
    }

    private VerticalLayout buildPeoplePanel() {
        VerticalLayout panel = new VerticalLayout(new H2("Anggota & Peran"));
        HorizontalLayout roleForm = new HorizontalLayout(roleName, roleRate, saveRole);
        roleForm.addClassName("kk-responsive-row");
        roleForm.setAlignItems(Alignment.END);
        panel.add(new H2("Peran"), roleForm);
        if (currentRoles.isEmpty()) {
            panel.add(new Paragraph("Belum ada peran. Tambahkan peran sebelum mengundang anggota."));
        }
        panel.add(roleGrid);
        memberRole.setEnabled(!currentRoles.isEmpty());
        HorizontalLayout memberForm = new HorizontalLayout(memberName, memberEmail, memberRole, saveMember);
        memberForm.addClassName("kk-responsive-row");
        memberForm.setAlignItems(Alignment.END);
        panel.add(new H2("Anggota"), memberForm);
        if (currentMembers.isEmpty()) {
            panel.add(new Paragraph("Belum ada anggota dalam kapsul ini."));
        }
        panel.add(memberGrid);
        return panel;
    }

    private VerticalLayout buildCalculatorPanel() {
        Button save = new Button("Simpan", event -> persistCalculatorSettings());
        HorizontalLayout weights = new HorizontalLayout(hoursWeight, capitalWeight, ipWeight);
        weights.addClassName("kk-responsive-row");
        HorizontalLayout royalty = new HorizontalLayout(royaltyPool, royaltyRevenue, save);
        royalty.addClassName("kk-responsive-row");
        royalty.setAlignItems(Alignment.END);
        return new VerticalLayout(new H2("Kalkulator ekuitas & royalti"),
                new Paragraph("Pratinjau dihitung dari kontribusi VERIFIED. Perubahan ini baru disimpan saat Anda memilih Simpan."),
                weights, new H2("Tarif peran"), roleRateFields, royalty, calculationStatus, allocations);
    }

    private void populateRoleRateInputs() {
        roleRateInputs.clear();
        roleRateFields.removeAll();
        for (MemberRole role : currentRoles) {
            TextField rate = eagerField(role.getName() + " (Rp/jam)");
            rate.setValue(role.getHourlyRate().toPlainString());
            rate.addValueChangeListener(event -> recalculate());
            roleRateInputs.put(role.getId(), rate);
            roleRateFields.add(rate);
        }
        if (currentRoles.isEmpty()) {
            roleRateFields.add(new Paragraph("Tambahkan peran agar tarif dapat digunakan."));
        }
    }

    private void recalculate() {
        if (loading) {
            return;
        }
        if (currentMembers.isEmpty()) {
            allocations.setItems(List.of());
            calculationStatus.setText("Tambahkan anggota untuk memulai kalkulasi.");
            return;
        }
        try {
            BigDecimal hoursRisk = decimal(hoursWeight);
            BigDecimal capitalRisk = decimal(capitalWeight);
            BigDecimal ipRisk = decimal(ipWeight);
            BigDecimal pool = decimal(royaltyPool);
            BigDecimal revenue = decimal(royaltyRevenue);
            Map<Integer, BigDecimal> rates = new HashMap<>();
            for (MemberRole role : currentRoles) {
                rates.put(role.getId(), decimal(roleRateInputs.get(role.getId())));
            }
            Map<Integer, String> names = new HashMap<>();
            for (VaultMember member : currentMembers) {
                names.put(member.getId(), member.getName());
            }
            List<CalculationLine> rows = contributionUseCase.calculateEquity(vaultId, actor,
                            new RiskWeights(hoursRisk, capitalRisk, ipRisk), pool, revenue, rates).stream()
                    .map(item -> new CalculationLine(names.get(item.memberId()),
                            item.sharePercent(), item.royalty())).toList();
            allocations.setItems(rows);
            calculationStatus.setText("Porsi total: " + presenter.formatPercent(rows.stream()
                    .map(CalculationLine::sharePercent).reduce(BigDecimal.ZERO, BigDecimal::add)));
        } catch (IllegalArgumentException exception) {
            allocations.setItems(List.of());
            calculationStatus.setText("Periksa nilai angka, rentang bobot, pool royalti, dan tarif.");
        }
    }

    private void saveVault() {
        try {
            currentVault = vaultUseCase.updateVault(vaultId, actor, vaultName.getValue(), vaultDescription.getValue(),
                    vaultStatus.getValue(), requiredApprovals.getValue() == null ? 0 : requiredApprovals.getValue());
            ViewKit.success("Ringkasan kapsul tersimpan");
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void persistRole() {
        try {
            BigDecimal rate = decimal(roleRate);
            if (editingRoleId == null) {
                vaultUseCase.createRole(vaultId, actor, roleName.getValue(), rate);
            } else {
                vaultUseCase.updateRole(vaultId, editingRoleId, actor, roleName.getValue(), rate);
            }
            editingRoleId = null;
            roleName.clear();
            roleRate.clear();
            saveRole.setText("Tambah peran");
            refreshChildren();
        } catch (NumberFormatException exception) {
            ViewKit.error("Tarif harus berupa angka");
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void persistMember() {
        try {
            MemberRole role = memberRole.getValue();
            if (role == null) {
                ViewKit.error("Pilih satu peran untuk anggota");
                return;
            }
            if (editingMemberId == null) {
                vaultUseCase.createMember(vaultId, actor, memberName.getValue(), memberEmail.getValue(), role.getId());
            } else {
                vaultUseCase.updateMember(vaultId, editingMemberId, actor, memberName.getValue(),
                        memberEmail.getValue(), role.getId());
            }
            editingMemberId = null;
            memberName.clear();
            memberEmail.clear();
            memberRole.clear();
            saveMember.setText("Tambah anggota");
            refreshChildren();
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void persistCalculatorSettings() {
        try {
            RiskWeights weights = new RiskWeights(decimal(hoursWeight), decimal(capitalWeight), decimal(ipWeight));
            BigDecimal pool = decimal(royaltyPool);
            BigDecimal revenue = decimal(royaltyRevenue);
            for (MemberRole role : currentRoles) {
                vaultUseCase.updateRole(vaultId, role.getId(), actor, role.getName(),
                        decimal(roleRateInputs.get(role.getId())));
            }
            currentVault = vaultUseCase.updateCalculatorSettings(vaultId, actor, weights, pool, revenue);
            currentRoles = vaultUseCase.listRoles(vaultId, actor);
            roleGrid.setItems(currentRoles);
            memberRole.setItems(currentRoles);
            recalculate();
            ViewKit.success("Pengaturan kalkulator tersimpan");
        } catch (NumberFormatException exception) {
            ViewKit.error("Periksa format angka pada bobot, tarif, dan pendapatan");
        } catch (IllegalArgumentException exception) {
            ViewKit.error(exception.getMessage());
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void editRole(MemberRole role) {
        editingRoleId = role.getId();
        roleName.setValue(role.getName());
        roleRate.setValue(role.getHourlyRate().toPlainString());
        saveRole.setText("Simpan peran");
        tabs.setSelectedIndex(1);
    }

    private void removeRole(MemberRole role) {
        try {
            vaultUseCase.deleteRole(vaultId, role.getId(), actor);
            refreshChildren();
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void editMember(VaultMember member) {
        editingMemberId = member.getId();
        memberName.setValue(member.getName());
        memberEmail.setValue(member.getEmail() == null ? "" : member.getEmail());
        memberRole.setValue(currentRoles.stream().filter(role -> role.getId() == member.getRoleId())
                .findFirst().orElse(null));
        saveMember.setText("Simpan anggota");
        tabs.setSelectedIndex(1);
    }

    private void removeMember(VaultMember member) {
        try {
            vaultUseCase.deleteMember(vaultId, member.getId(), actor);
            refreshChildren();
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void refreshChildren() {
        currentVault = vaultUseCase.getVault(vaultId, actor);
        currentRoles = vaultUseCase.listRoles(vaultId, actor);
        currentMembers = vaultUseCase.listMembers(vaultId, actor);
        roleGrid.setItems(currentRoles);
        memberGrid.setItems(currentMembers);
        memberRole.setItems(currentRoles);
        populateRoleRateInputs();
        recalculate();
        showSelectedTab();
    }

    private static BigDecimal decimal(TextField field) {
        String value = field.getValue();
        return value == null || value.isBlank() ? BigDecimal.ZERO : new BigDecimal(value.strip());
    }

    private static TextField eagerField(String label) {
        TextField field = new TextField(label);
        field.setValueChangeMode(ValueChangeMode.EAGER);
        return field;
    }

    private record CalculationLine(String memberName, BigDecimal sharePercent, BigDecimal royalty) { }
}
