package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.framework.auth.AuthSession;

/** Helper kecil yang dipakai bersama oleh semua view. */
final class ViewKit {
    private ViewKit() {
    }

    static User requireUser(IUserRepository userRepository) {
        return AuthSession.currentUser(userRepository)
                .orElseThrow(() -> new IllegalStateException("Sesi login tidak ditemukan"));
    }

    static void error(String message) {
        show(safeMessage(message), NotificationVariant.LUMO_ERROR, 4000, "assertive");
    }

    static void error(Paragraph target, String message) {
        target.setText(safeMessage(message));
        target.addClassName("kk-inline-error");
        target.getElement().setAttribute("role", "alert");
        target.setVisible(true);
    }

    static void success(String message) {
        show(safeMessage(message), NotificationVariant.LUMO_SUCCESS, 2500, "polite");
    }

    private static void show(String message, NotificationVariant variant, int duration, String liveMode) {
        Notification notification = new Notification(new Span(safeMessage(message)));
        notification.addThemeVariants(variant);
        notification.setDuration(duration);
        notification.setPosition(Notification.Position.TOP_CENTER);
        notification.getElement().setAttribute("aria-live", liveMode);
        notification.open();
    }

    private static String safeMessage(String message) {
        if (message == null || message.isBlank()) {
            return "Terjadi kendala. Silakan coba kembali.";
        }
        String text = message.strip();
        if (text.contains("\n\tat ") || text.contains("SQLException") || text.contains("SQLState")
                || text.contains("org.springframework.") || text.contains("java.lang.")) {
            return "Terjadi kendala. Silakan coba kembali.";
        }
        return text;
    }
}
