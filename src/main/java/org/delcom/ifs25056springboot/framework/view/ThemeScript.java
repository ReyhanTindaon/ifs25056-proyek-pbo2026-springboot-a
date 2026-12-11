package org.delcom.ifs25056springboot.framework.view;

/**
 * Skrip pengatur mode tampilan (terang, gelap, atau ikuti perangkat). Satu sumber dipakai oleh halaman masuk
 * (disisipkan langsung ke HTML) dan oleh aplikasi Vaadin (lewat executeJs), sehingga pilihan pengguna
 * tersimpan di localStorage dan berlaku di semua halaman.
 *
 * <p>Bawaannya "system": mengikuti pengaturan terang/gelap perangkat, termasuk saat pengaturan itu berubah.
 */
public final class ThemeScript {
    public static final String SOURCE = """
            (function () {
              if (window.kkTheme) { window.kkTheme.refresh(); return; }
              var KEY = 'kapsulkunci-theme';
              var root = document.documentElement;
              var media = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;
              function read() {
                try {
                  var value = window.localStorage.getItem(KEY);
                  return value === 'light' || value === 'dark' ? value : 'system';
                } catch (error) {
                  return 'system';
                }
              }
              function save(mode) {
                try {
                  if (mode === 'system') { window.localStorage.removeItem(KEY); } else { window.localStorage.setItem(KEY, mode); }
                } catch (error) { /* penyimpanan tidak tersedia, abaikan */ }
              }
              function resolve(mode) {
                if (mode === 'system') { return media && media.matches ? 'dark' : 'light'; }
                return mode;
              }
              function apply(mode) {
                var resolved = resolve(mode);
                root.setAttribute('data-kk-mode', mode);
                root.setAttribute('data-kk-theme', resolved);
                if (resolved === 'dark') { root.setAttribute('theme', 'dark'); } else { root.removeAttribute('theme'); }
                root.style.colorScheme = mode === 'system' ? 'light dark' : mode;
                var buttons = document.querySelectorAll('.kk-theme-btn');
                for (var i = 0; i < buttons.length; i++) {
                  buttons[i].setAttribute('aria-pressed', String(buttons[i].getAttribute('data-mode') === mode));
                }
              }
              window.kkTheme = {
                get: read,
                set: function (mode) {
                  if (mode !== 'light' && mode !== 'dark') { mode = 'system'; }
                  save(mode);
                  apply(mode);
                },
                refresh: function () { apply(read()); }
              };
              var onSystemChange = function () { if (read() === 'system') { apply('system'); } };
              if (media) {
                if (media.addEventListener) { media.addEventListener('change', onSystemChange); }
                else if (media.addListener) { media.addListener(onSystemChange); }
              }
              window.addEventListener('storage', function (event) {
                if (event.key === KEY || event.key === null) { apply(read()); }
              });
              apply(read());
            })();
            """;

    /** Mengikat tombol tema di dalam elemen ({@code this}) ke window.kkTheme. */
    public static final String BIND_BUTTONS = """
            var buttons = this.querySelectorAll('button[data-mode]');
            buttons.forEach(function (button) {
              if (button.getAttribute('data-bound')) { return; }
              button.setAttribute('data-bound', '1');
              button.addEventListener('click', function () {
                if (window.kkTheme) { window.kkTheme.set(button.getAttribute('data-mode')); }
              });
            });
            if (window.kkTheme) { window.kkTheme.refresh(); }
            """;

    private ThemeScript() {
    }
}
