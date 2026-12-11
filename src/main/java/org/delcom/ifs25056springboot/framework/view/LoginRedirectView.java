package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@Route("login-redirect")
@PageTitle("Mengarahkan | KapsulKunci")
public class LoginRedirectView extends Div {
    public LoginRedirectView() {
        getElement().setAttribute("role", "main");
        add(new H1("Mengarahkan ke halaman masuk..."));
        getElement().executeJs("window.location.replace('/login')");
    }
}
