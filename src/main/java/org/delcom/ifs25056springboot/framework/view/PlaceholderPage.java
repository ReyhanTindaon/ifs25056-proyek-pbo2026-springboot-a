package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

class PlaceholderPage extends VerticalLayout {
    PlaceholderPage(String title) {
        add(new H1(title), new Paragraph("segera hadir"));
        addClassName("kk-placeholder");
        getElement().setAttribute("role", "main");
        setPadding(true);
        setWidthFull();
    }
}
