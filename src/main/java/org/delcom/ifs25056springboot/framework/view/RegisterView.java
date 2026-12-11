package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.UnorderedList;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.framework.auth.AuthSession;
import org.delcom.ifs25056springboot.usecase.AuthUseCase;

@Route("register")
@PageTitle("Daftar | KapsulKunci")
public class RegisterView extends Div implements BeforeEnterObserver {
    private final transient IUserRepository userRepository;

    public RegisterView(AuthUseCase authUseCase, IUserRepository userRepository) {
        this.userRepository = userRepository;
        TextField fullName = new TextField("Nama lengkap");
        TextField username = new TextField("Username");
        PasswordField password = new PasswordField("Password (minimal 8 karakter)");
        PasswordField confirm = new PasswordField("Ulangi password");
        Button submit = new Button("Buat akun", event -> {
            if (!password.getValue().equals(confirm.getValue())) {
                ViewKit.error("Konfirmasi password tidak sama");
                return;
            }
            try {
                AuthSession.login(authUseCase.register(username.getValue(), password.getValue(), fullName.getValue()));
                UI.getCurrent().navigate(VaultListView.class);
            } catch (DomainException ex) {
                ViewKit.error(ex.getMessage());
            }
        });
        submit.addThemeName("primary");
        submit.setWidthFull();

        Div form = new Div(fullName, username, password, confirm, submit);
        form.addClassName("kk-auth-form");
        Paragraph intro = new Paragraph("Buat akun untuk memulai dengan KapsulKunci.");
        intro.addClassName("intro");
        Anchor login = new Anchor("login", "Sudah punya akun? Masuk");
        login.addClassName("kk-link");
        Div card = new Div(new H1("Daftar KapsulKunci"), intro, form, login);
        card.addClassName("kk-auth-card");

        Div theme = new Div(new ThemeSwitcher());
        theme.addClassName("kk-auth-theme");
        Div main = new Div(theme, card);
        main.addClassName("kk-auth-main");

        addClassName("kk-auth-page");
        getElement().setAttribute("role", "main");
        add(hero(), main);
    }

    static Div hero() {
        Span badge = new Span("🔐");
        badge.addClassName("kk-brand-badge");
        Span name = new Span("KapsulKunci");
        name.addClassName("kk-brand-name");
        Div brand = new Div(badge, name);
        brand.addClassName("kk-brand");

        Paragraph tagline = new Paragraph("Brankas pesan dan pewarisan aset digital terjadwal.");
        UnorderedList features = new UnorderedList(
                new ListItem("🔐 Simpan pesan dengan aman"),
                new ListItem("🗓️ Atur jadwal pewarisan digital"),
                new ListItem("👤 Kelola akun dan akses"));
        features.addClassName("kk-feature-list");

        Div floating = new Div(new Span("🔐"), new Span("📨"), new Span("🗝️"));
        floating.addClassName("kk-float-emoji");
        floating.getElement().setAttribute("aria-hidden", "true");

        Div hero = new Div(floating, brand, new H2("Pesanmu, tersimpan untuk waktu yang tepat."), tagline, features);
        hero.addClassName("kk-auth-hero");
        return hero;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (AuthSession.currentUser(userRepository).isPresent()) {
            event.forwardTo(VaultListView.class);
        }
    }
}
