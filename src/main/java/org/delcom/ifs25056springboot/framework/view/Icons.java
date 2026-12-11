package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.Html;

import java.util.Map;

/** Ikon bergaya Lucide (SVG inline, tanpa dependensi). Warna mengikuti teks sekitarnya (currentColor). */
final class Icons {
    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("user", "<path d='M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2'/><circle cx='12' cy='7' r='4'/>"),
            Map.entry("users", "<path d='M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2'/><circle cx='9' cy='7' r='4'/><path d='M22 21v-2a4 4 0 0 0-3-3.9M16 3.1a4 4 0 0 1 0 7.8'/>"),
            Map.entry("sun", "<circle cx='12' cy='12' r='4'/><path d='M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4'/>"),
            Map.entry("moon", "<path d='M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z'/>"),
            Map.entry("monitor", "<rect x='2' y='3' width='20' height='14' rx='2'/><path d='M8 21h8M12 17v4'/>"),
            Map.entry("box", "<path d='M21 8 12 3 3 8v8l9 5 9-5ZM3 8l9 5 9-5M12 13v8'/>"),
            Map.entry("layers", "<path d='m12 2 10 5-10 5L2 7Z'/><path d='m2 17 10 5 10-5M2 12l10 5 10-5'/>"),
            Map.entry("logout", "<path d='M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9'/>"));

    private Icons() {
    }

    static Html of(String name) {
        return of(name, 18);
    }

    static Html of(String name, int size) {
        String paths = PATHS.getOrDefault(name, PATHS.get("box"));
        return new Html("<svg class='kk-i' xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' width='" + size
                + "' height='" + size + "' fill='none' stroke='currentColor' stroke-width='1.9' "
                + "stroke-linecap='round' stroke-linejoin='round' aria-hidden='true'>" + paths + "</svg>");
    }

}
