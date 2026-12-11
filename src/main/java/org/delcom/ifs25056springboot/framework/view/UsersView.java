package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.framework.auth.AuthSession;

@Route(value = "users", layout = MainLayout.class)
@PageTitle("Pengguna | KapsulKunci")
public class UsersView extends PlaceholderPage implements BeforeEnterObserver {
    private final transient IUserRepository userRepository;

    public UsersView(IUserRepository userRepository) {
        super("Pengguna");
        this.userRepository = userRepository;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        User user = AuthSession.currentUser(userRepository).orElse(null);
        if (user == null) {
            event.forwardTo(LoginRedirectView.class);
        } else if (!user.isAdmin()) {
            ViewKit.error("Halaman ini hanya dapat diakses administrator");
            event.forwardTo(DashboardView.class);
        }
    }
}
