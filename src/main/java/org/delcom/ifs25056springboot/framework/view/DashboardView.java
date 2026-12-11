package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.adapter.presenter.SvgCharts;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.framework.auth.AuthSession;
import org.delcom.ifs25056springboot.usecase.DashboardUseCase;

@Route(value = "dashboard", layout = MainLayout.class)
@PageTitle("Dashboard | KapsulKunci")
public class DashboardView extends VerticalLayout implements BeforeEnterObserver {
    private final transient IUserRepository users;
    private final transient DashboardUseCase dashboardUseCase;
    private final transient SvgCharts charts;
    private final KapsulKunciPresenter presenter = new KapsulKunciPresenter();

    public DashboardView(IUserRepository users, DashboardUseCase dashboardUseCase, SvgCharts charts) {
        this.users = users;
        this.dashboardUseCase = dashboardUseCase;
        this.charts = charts;
        setWidthFull();
        setPadding(true);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        User actor = AuthSession.currentUser(users).orElse(null);
        if (actor == null) {
            event.forwardTo(LoginRedirectView.class);
            return;
        }
        removeAll();
        add(new H1("Dashboard"));
        try {
            DashboardUseCase.DashboardData data = dashboardUseCase.global(actor);
            DashboardUseCase.GlobalSummary summary = data.summary();
            Div cards = new Div(
                    summaryCard("Jumlah kapsul", Integer.toString(summary.vaultCount())),
                    summaryCard("Kontribusi terverifikasi", presenter.formatRupiah(summary.verifiedWeightedTotal())),
                    summaryCard("Menunggu verifikasi", presenter.formatRupiah(summary.pendingWeightedTotal())),
                    summaryCard("Tersegel / dirilis",
                            summary.sealedVaultCount() + " / " + summary.releasedVaultCount()));
            cards.addClassName("kk-dashboard-cards");
            add(cards, new H2("Kapsul Saya"));
            if (data.vaults().isEmpty()) {
                add(new Paragraph("Belum ada kapsul. Buat kapsul untuk mulai mencatat kontribusi."));
                return;
            }
            for (DashboardUseCase.VaultDashboard vault : data.vaults()) {
                add(vaultCard(vault));
            }
        } catch (DomainException exception) {
            add(new Paragraph("Dashboard tidak dapat dimuat saat ini. Silakan coba lagi."));
            ViewKit.error("Dashboard tidak dapat dimuat saat ini.");
        }
    }

    private Div vaultCard(DashboardUseCase.VaultDashboard vault) {
        Div card = new Div();
        card.addClassName("kk-dashboard-vault");
        Span status = new Span(presenter.formatVaultStatus(vault.status()));
        status.addClassName("kk-status-badge");
        status.addClassName("kk-status-" + vault.status().name().toLowerCase(java.util.Locale.ROOT));
        Html donut = new Html(charts.donut(vault.members().stream()
                .map(member -> new SvgCharts.Slice(member.name(), member.sharePercent())).toList()));
        donut.getElement().getStyle().set("max-width", "280px");
        card.add(new H3(vault.name()), status,
                new Paragraph("Terverifikasi: " + presenter.formatRupiah(vault.verifiedWeightedTotal())),
                new Paragraph("Menunggu: " + presenter.formatRupiah(vault.pendingWeightedTotal())),
                new Paragraph("Anggota: " + vault.memberCount() + " · " + vault.releaseCondition()),
                donut, new Anchor("/vaults/" + vault.vaultId(), "Buka kapsul"));
        return card;
    }

    private static Div summaryCard(String label, String value) {
        Div card = new Div(new Span(label), new H2(value));
        card.addClassName("kk-dashboard-card");
        return card;
    }

}
