package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HighlightConditions;
import com.vaadin.flow.router.PreserveOnRefresh;
import com.vaadin.flow.router.RouterLink;
import org.delcom.ifs25056springboot.adapter.storage.FileStorage;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.framework.auth.AuthSession;

@PreserveOnRefresh
public class MainLayout extends AppLayout implements BeforeEnterObserver {
    private final transient IUserRepository userRepository;
    private final transient FileStorage fileStorage;
    private final VerticalLayout drawer = new VerticalLayout();
    private final Div crumb = new Div();
    private final Div topAvatar = new Div();

    public MainLayout(IUserRepository userRepository, FileStorage fileStorage) {
        this.userRepository = userRepository;
        this.fileStorage = fileStorage;
        setPrimarySection(Section.DRAWER);
        topAvatar.addClassName("kk-top-avatar");

        crumb.addClassName("kk-crumb");
        DrawerToggle drawerToggle = new DrawerToggle();
        drawerToggle.getElement().setAttribute("aria-label", "Buka atau tutup menu navigasi");
        HorizontalLayout header = new HorizontalLayout(drawerToggle, crumb, new ThemeSwitcher(), topAvatar);
        header.addClassName("kk-topbar");
        header.getElement().setAttribute("role", "banner");
        header.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);
        header.setWidthFull();
        header.expand(crumb);
        addToNavbar(header);

        drawer.getElement().setAttribute("role", "navigation");
        drawer.getElement().setAttribute("aria-label", "Menu utama");
        drawer.setPadding(true);
        drawer.setSpacing(true);
        drawer.setHeightFull();
        addToDrawer(drawer);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        User user = AuthSession.currentUser(userRepository).orElse(null);
        if (user == null) {
            event.forwardTo(LoginRedirectView.class);
            return;
        }
        drawer.removeAll();
        drawer.add(brand(), userCard(user));

        Div nav = new Div();
        nav.addClassName("kk-nav");
        String path = event.getLocation().getPath();
        crumb.removeAll();
        Span workspace = new Span("Workspace");
        Span sep = new Span("/");
        sep.addClassName("kk-crumb-sep");
        Span page = new Span(breadcrumb(path));
        page.addClassName("kk-crumb-current");
        crumb.add(workspace, sep, page);
        topAvatar.setText(initials(user.getFullName()));
        topAvatar.getElement().setAttribute("role", "img");
        topAvatar.getElement().setAttribute("aria-label", "Pengguna saat ini: " + user.getFullName());
        nav.add(navLink("box", "Kapsul Saya", "", VaultListView.class, path));
        nav.add(navLink("layers", "Dashboard", "dashboard", DashboardView.class, path));
        nav.add(navLink("user", "Profil", "profile", ProfileView.class, path));
        if (user.isAdmin()) {
            nav.add(navLink("users", "Pengguna", "users", UsersView.class, path));
        }
        drawer.add(nav);

        Button logout = new Button("Keluar", Icons.of("logout"), click -> {
            AuthSession.logout();
            UI.getCurrent().getPage().setLocation("/login");
        });
        logout.addClassName("kk-logout");
        drawer.add(logout);
    }

    private RouterLink navLink(String icon, String label, String route, Class<? extends Component> target,
                               String currentPath) {
        RouterLink link = new RouterLink(label, target);
        link.addClassName("kk-nav-link");
        link.setHighlightCondition(HighlightConditions.sameLocation());
        Span iconSpan = new Span(Icons.of(icon, 18));
        iconSpan.addClassName("icon");
        iconSpan.getElement().setAttribute("aria-hidden", "true");
        link.addComponentAsFirst(iconSpan);
        link.getElement().setAttribute("highlight", route.equals(currentPath));
        return link;
    }

    private static Div brand() {
        Span badge = new Span(Icons.of("box", 20));
        badge.addClassName("kk-brand-badge");
        Span name = new Span("KapsulKunci");
        name.addClassName("kk-brand-name");
        Div brand = new Div(badge, name);
        brand.addClassName("kk-brand");
        return brand;
    }

    private Div userCard(User user) {
        Div card = new Div();
        card.addClassName("kk-user-card");
        if (user.getPhotoPath() != null && fileStorage.pathOf(user.getPhotoPath()) != null) {
            Image photo = new Image("/uploads/" + user.getPhotoPath(), "Foto profil");
            photo.addClassName("kk-avatar");
            card.add(photo);
        } else {
            Span avatar = new Span(initials(user.getFullName()));
            avatar.addClassName("kk-avatar");
            card.add(avatar);
        }
        Span name = new Span(user.getFullName());
        name.addClassName("kk-user-name");
        Span role = new Span(user.isAdmin() ? "Administrator" : "Pengguna");
        role.addClassName("kk-user-role");
        Div meta = new Div(name, role);
        meta.addClassName("kk-user-meta");
        card.add(meta);
        return card;
    }

    private static String breadcrumb(String path) {
        return switch (path) {
            case "dashboard" -> "Dashboard";
            case "profile" -> "Profil";
            case "users" -> "Pengguna";
            case "" -> "Kapsul Saya";
            case "vaults" -> "Detail Kapsul";
            default -> path.startsWith("users/") ? "Pengguna" : "Kapsul Saya";
        };
    }

    static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "?";
        }
        String[] words = fullName.strip().split("\\s+");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < words.length && out.length() < 2; i++) {
            out.appendCodePoint(words[i].codePointAt(0));
        }
        return out.toString().toUpperCase();
    }
}
