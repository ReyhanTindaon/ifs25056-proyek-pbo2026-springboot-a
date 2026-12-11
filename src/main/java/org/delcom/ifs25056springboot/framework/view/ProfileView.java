package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@Route(value = "profile", layout = MainLayout.class)
@PageTitle("Profil | KapsulKunci")
public class ProfileView extends PlaceholderPage {
    public ProfileView() {
        super("Profil");
    }
}
