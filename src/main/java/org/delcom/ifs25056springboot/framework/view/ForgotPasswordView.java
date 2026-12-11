package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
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

/** Halaman lupa password: verifikasi username + nama lengkap, lalu atur password baru. */
@Route("forgot-password")
@PageTitle("Lupa Password | KapsulKunci")
public class ForgotPasswordView extends Div implements BeforeEnterObserver {
    private final transient IUserRepository userRepository;

    public ForgotPasswordView(AuthUseCase authUseCase, IUserRepository userRepository) {
        this.userRepository = userRepository;
        TextField username = new TextField("Username");
        username.setId("forgot-username");
        TextField fullName = new TextField("Nama lengkap (sesuai saat mendaftar)");
        fullName.setId("forgot-fullname");
        PasswordField password = new PasswordField("Password baru (minimal 8 karakter)");
        password.setId("forgot-password");
        PasswordField confirm = new PasswordField("Ulangi password baru");
        confirm.setId("forgot-confirm");
        Button submit = new Button("Atur ulang password", event -> {
            if (!password.getValue().equals(confirm.getValue())) {
                ViewKit.error("Konfirmasi password tidak sama");
                return;
            }
            try {
                authUseCase.resetPassword(username.getValue(), fullName.getValue(), password.getValue());
                ViewKit.success("Password berhasil diubah. Silakan masuk.");
                UI.getCurrent().getPage().setLocation("/login");
            } catch (DomainException ex) {
                ViewKit.error(ex.getMessage());
            }
        });
        submit.setId("forgot-submit");
        submit.addThemeName("primary");
        submit.setWidthFull();

        Div form = new Div(username, fullName, password, confirm, submit);
        form.addClassName("kk-auth-form");
        Paragraph intro = new Paragraph("Masukkan username dan nama lengkapmu untuk membuat password baru.");
        intro.addClassName("intro");
        Anchor login = new Anchor("/login", "Kembali ke halaman masuk");
        login.addClassName("kk-link");
        login.setRouterIgnore(true);
        Div card = new Div(new H1("🔑 Lupa Password"), intro, form, login);
        card.addClassName("kk-auth-card");

        Div theme = new Div(new ThemeSwitcher());
        theme.addClassName("kk-auth-theme");
        Div main = new Div(theme, card);
        main.addClassName("kk-auth-main");

        addClassName("kk-auth-page");
        getElement().setAttribute("role", "main");
        add(RegisterView.hero(), main);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (AuthSession.currentUser(userRepository).isPresent()) {
            event.forwardTo(VaultListView.class);
        }
    }
}
