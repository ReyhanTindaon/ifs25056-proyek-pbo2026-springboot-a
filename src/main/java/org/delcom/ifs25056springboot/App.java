package org.delcom.ifs25056springboot;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.lumo.Lumo;

/** Konfigurasi shell aplikasi. */
@Push
@StyleSheet(Lumo.STYLESHEET)
@StyleSheet("kapsulkunci.v2.css")
public class App implements AppShellConfigurator {
    @Override
    public void configurePage(AppShellSettings settings) {
        settings.setPageTitle("KapsulKunci");
        settings.addMetaTag("description",
                "KapsulKunci: brankas pesan dan pewarisan aset digital terjadwal.");
        settings.addFavIcon("icon", "icons/favicon.svg", "any");
    }
}
