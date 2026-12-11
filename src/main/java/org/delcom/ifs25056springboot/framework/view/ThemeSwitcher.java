package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;

/** Pilihan mode tampilan: terang, gelap, atau mengikuti perangkat (bawaan). Berjalan sepenuhnya di browser. */
final class ThemeSwitcher extends Div {
    ThemeSwitcher() {
        addClassName("kk-theme-switch");
        getElement().setAttribute("role", "group");
        getElement().setAttribute("aria-label", "Mode tampilan");
        add(option("light", "sun", "Terang"), option("dark", "moon", "Gelap"), option("system", "monitor", "Perangkat"));
    }

    private static NativeButton option(String mode, String icon, String label) {
        NativeButton button = new NativeButton();
        button.addClassName("kk-theme-btn");
        button.getElement().setAttribute("data-mode", mode);
        button.getElement().setAttribute("title", "Mode " + label.toLowerCase());
        button.getElement().setAttribute("aria-label", "Mode " + label.toLowerCase());
        Span iconSpan = new Span(Icons.of(icon, 16));
        iconSpan.addClassName("kk-theme-icon");
        iconSpan.getElement().setAttribute("aria-hidden", "true");
        Span text = new Span(label);
        text.addClassName("kk-theme-label");
        button.add(iconSpan, text);
        return button;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        getElement().executeJs(ThemeScript.BIND_BUTTONS);
    }
}
