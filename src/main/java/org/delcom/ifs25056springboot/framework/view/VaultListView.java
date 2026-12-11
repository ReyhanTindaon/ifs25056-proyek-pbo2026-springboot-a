package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.framework.auth.AuthSession;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;

@Route(value = "", layout = MainLayout.class)
@PageTitle("Kapsul Saya | KapsulKunci")
public class VaultListView extends VerticalLayout implements BeforeEnterObserver {
    private final transient IUserRepository users;
    private final transient VaultUseCase vaultUseCase;
    private final TextField name = new TextField("Nama kapsul");
    private final TextArea description = new TextArea("Deskripsi");
    private final Grid<Vault> grid = new Grid<>();
    private final KapsulKunciPresenter presenter = new KapsulKunciPresenter();
    private final Paragraph emptyState = new Paragraph("Belum ada kapsul. Buat kapsul pertama Anda.");
    private User currentUser;

    public VaultListView(IUserRepository users, VaultUseCase vaultUseCase) {
        this.users = users;
        this.vaultUseCase = vaultUseCase;
        add(new H1("Kapsul Saya"), new Paragraph("Kelola kapsul aset dan pembagian royalti."));
        name.setRequired(true);
        name.setMaxLength(150);
        name.setWidthFull();
        description.setMaxLength(2000);
        description.addClassName("kk-vault-description");
        description.setWidthFull();
        Button create = new Button("Buat kapsul", event -> createVault());
        create.addClassName("kk-touch-button");
        HorizontalLayout form = new HorizontalLayout(name, description, create);
        form.addClassName("kk-responsive-row");
        form.setWidthFull();
        form.setAlignItems(Alignment.END);
        grid.addColumn(Vault::getName).setHeader("Nama").setAutoWidth(true);
        grid.addColumn(vault -> vault.getDescription() == null ? "—" : vault.getDescription())
                .setHeader("Deskripsi").setFlexGrow(1);
        grid.addComponentColumn(vault -> statusBadge(vault.getStatus()))
                .setHeader("Status").setAutoWidth(true);
        grid.addComponentColumn(vault -> new Button("Buka", event ->
                UI.getCurrent().navigate(VaultDetailView.class,
                        new RouteParameters(new RouteParam("vaultId", String.valueOf(vault.getId()))))))
                .setHeader("Aksi").setWidth("7rem").setFlexGrow(0);
        grid.setAllRowsVisible(true);
        grid.setMinHeight("7rem");
        grid.setWidthFull();
        add(form, emptyState, grid);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        currentUser = AuthSession.currentUser(users).orElse(null);
        if (currentUser == null) {
            event.forwardTo(LoginRedirectView.class);
            return;
        }
        refreshVaults();
    }

    private void createVault() {
        if (currentUser == null) {
            ViewKit.error("Sesi pengguna tidak ditemukan. Silakan masuk kembali.");
            return;
        }
        try {
            vaultUseCase.createVault(currentUser, name.getValue(), description.getValue());
            name.clear();
            description.clear();
            refreshVaults();
            ViewKit.success("Kapsul berhasil dibuat");
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void refreshVaults() {
        var vaults = vaultUseCase.listVaults(currentUser);
        grid.setItems(vaults);
        emptyState.setVisible(vaults.isEmpty());
        grid.setVisible(!vaults.isEmpty());
    }

    private Span statusBadge(VaultStatus status) {
        Span badge = new Span(presenter.formatVaultStatus(status));
        badge.addClassName("kk-status-badge");
        badge.addClassName("kk-status-" + status.name().toLowerCase(java.util.Locale.ROOT));
        return badge;
    }
}
