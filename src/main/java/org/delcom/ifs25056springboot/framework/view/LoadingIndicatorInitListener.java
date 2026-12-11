package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;

public class LoadingIndicatorInitListener implements VaadinServiceInitListener {
    private static final String LOADING_INDICATOR_SCRIPT = """
            if (!document.getElementById('kapsulkunci-loading')) {
              document.documentElement.setAttribute('lang', 'id');
              const indicator = document.createElement('div');
              indicator.id = 'kapsulkunci-loading';
              indicator.textContent = 'Memuat...';
              indicator.style.cssText = 'display:none;position:fixed;top:0;left:0;right:0;z-index:9999;'
                + 'height:3px;background:linear-gradient(90deg,#0B5563,#E9A21B);color:transparent;box-shadow:0 0 8px #E9A21B;';
              document.body.appendChild(indicator);
              document.addEventListener('vaadin-router-location-changed', () => {
                indicator.style.display = 'block';
                window.setTimeout(() => { indicator.style.display = 'none'; }, 700);
              });
            }
            """;

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addUIInitListener(uiEvent -> {
            uiEvent.getUI().getPage().executeJs(LOADING_INDICATOR_SCRIPT);
            // Mode tampilan: terang, gelap, atau ikuti perangkat (bawaan).
            uiEvent.getUI().getPage().executeJs(ThemeScript.SOURCE);
        });
    }
}
