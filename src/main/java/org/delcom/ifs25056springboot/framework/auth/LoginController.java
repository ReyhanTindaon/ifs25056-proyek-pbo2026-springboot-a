package org.delcom.ifs25056springboot.framework.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.framework.view.ThemeScript;
import org.delcom.ifs25056springboot.usecase.AuthUseCase;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URI;
import java.security.MessageDigest;
import java.util.UUID;

@Controller
public class LoginController {
    private static final String CSRF_TOKEN_KEY = "kapsulkunci.loginCsrfToken";
    private static final String CSRF_TOKEN_PLACEHOLDER = "{{csrf}}";
    private static final String ERROR_PLACEHOLDER = "{{error}}";
    private static final String THEME_SCRIPT_PLACEHOLDER = "{{themeScript}}";
    private static final String LOGIN_PAGE = """
            <!doctype html>
            <html lang="id">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <meta name="description" content="Masuk ke KapsulKunci: brankas pesan dan pewarisan aset digital terjadwal.">
              <meta name="color-scheme" content="light dark">
              <link rel="icon" href="/icons/favicon.svg" type="image/svg+xml">
              <title>Masuk | KapsulKunci</title>
              <style>
                :root { color-scheme: light dark; }
                body { margin: 0; font-family: system-ui, sans-serif; background: Canvas; color: CanvasText; }
              </style>
              <link rel="stylesheet" href="/kapsulkunci.v2.css">
              <script>{{themeScript}}</script>
            </head>
            <body class="kk-auth-body">
              <div class="kk-auth-page">
                <aside class="kk-auth-hero">
                  <div class="kk-brand"><span class="kk-brand-badge">🔐</span><span class="kk-brand-name">KapsulKunci</span></div>
                  <h2>Pesanmu, tersimpan untuk waktu yang tepat.</h2>
                  <p>Brankas pesan dan pewarisan aset digital terjadwal.</p>
                  <ul class="kk-feature-list">
                    <li>🔐 Simpan pesan dengan aman</li>
                    <li>🗓️ Atur jadwal pewarisan digital</li>
                    <li>👤 Kelola akun dan akses</li>
                  </ul>
                </aside>
                <main class="kk-auth-main">
                  <div class="kk-auth-theme">
                    <div class="kk-theme-switch" role="group" aria-label="Mode tampilan">
                      <button type="button" class="kk-theme-btn" data-mode="light" title="Mode terang" aria-label="Mode terang"><span aria-hidden="true">☀️</span><span class="kk-theme-label">Terang</span></button>
                      <button type="button" class="kk-theme-btn" data-mode="dark" title="Mode gelap" aria-label="Mode gelap"><span aria-hidden="true">🌙</span><span class="kk-theme-label">Gelap</span></button>
                      <button type="button" class="kk-theme-btn" data-mode="system" title="Ikuti perangkat" aria-label="Ikuti perangkat"><span aria-hidden="true">💻</span><span class="kk-theme-label">Perangkat</span></button>
                    </div>
                  </div>
                  <section class="kk-auth-card">
                    <h1>Selamat datang</h1>
                    <p class="intro">Masuk ke KapsulKunci.</p>
                    {{error}}
                    <form method="post" action="/login">
                      <input type="hidden" name="_csrf" value="{{csrf}}">
                      <div class="kk-field">
                        <label for="login-username">Username</label>
                        <input id="login-username" name="username" type="text" autocomplete="username" required>
                      </div>
                      <div class="kk-field">
                        <label for="login-password">Password</label>
                        <div class="kk-password-row">
                          <input id="login-password" name="password" type="password" autocomplete="current-password" required>
                          <button id="toggle-password" class="kk-btn-ghost" type="button" aria-controls="login-password" aria-pressed="false">Tampilkan</button>
                        </div>
                      </div>
                      <button id="login-submit" class="kk-btn" type="submit">Masuk</button>
                    </form>
                    <a class="kk-link" href="/forgot-password">Lupa password?</a>
                    <a class="kk-link" href="/register">Belum punya akun? Daftar</a>
                  </section>
                </main>
              </div>
              <script>
                const password = document.getElementById('login-password');
                const toggle = document.getElementById('toggle-password');
                toggle.addEventListener('click', () => {
                  const visible = password.type === 'text';
                  password.type = visible ? 'password' : 'text';
                  toggle.textContent = visible ? 'Tampilkan' : 'Sembunyikan';
                  toggle.setAttribute('aria-pressed', String(!visible));
                });
                document.querySelectorAll('.kk-theme-btn').forEach((button) => {
                  button.addEventListener('click', () => window.kkTheme && window.kkTheme.set(button.dataset.mode));
                });
                if (window.kkTheme) { window.kkTheme.refresh(); }
              </script>
            </body>
            </html>
            """;

    private static final String LOGIN_ERROR = """
            <p class="error" role="alert">Username atau password salah. Periksa kembali lalu coba lagi.</p>
            """;
    private static final String INVALID_SESSION = """
            <!doctype html>
            <html lang="id">
            <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Sesi berakhir | KapsulKunci</title></head>
            <body><main><h1>Sesi berakhir</h1><p>Muat ulang halaman masuk lalu coba lagi.</p><a href="/login">Kembali ke halaman masuk</a></main></body>
            </html>
            """;

    private final AuthUseCase authUseCase;

    public LoginController(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> showLogin(
            HttpServletRequest request,
            @RequestParam(name = "error", required = false) String error
    ) {
        String csrfToken = UUID.randomUUID().toString();
        request.getSession(true).setAttribute(CSRF_TOKEN_KEY, csrfToken);
        String errorMarkup = "1".equals(error) ? LOGIN_ERROR : "";
        String page = LOGIN_PAGE
                .replace(THEME_SCRIPT_PLACEHOLDER, ThemeScript.SOURCE)
                .replace(CSRF_TOKEN_PLACEHOLDER, csrfToken)
                .replace(ERROR_PLACEHOLDER, errorMarkup);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .cacheControl(CacheControl.noStore())
                .body(page);
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(
            @RequestParam(name = "username", required = false) String username,
            @RequestParam(name = "password", required = false) String password,
            @RequestParam(name = "_csrf", required = false) String submittedToken,
            HttpServletRequest request
    ) {
        HttpSession session = request.getSession(false);
        Object expectedToken = session == null ? null : session.getAttribute(CSRF_TOKEN_KEY);
        if (!(expectedToken instanceof String token) || submittedToken == null
                || !MessageDigest.isEqual(token.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                submittedToken.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .contentType(MediaType.TEXT_HTML)
                    .cacheControl(CacheControl.noStore())
                    .body(INVALID_SESSION);
        }

        session.removeAttribute(CSRF_TOKEN_KEY);
        try {
            User user = authUseCase.login(username, password);
            request.changeSessionId();
            AuthSession.login(session, user);
            return redirect("/");
        } catch (DomainException ex) {
            return redirect("/login?error=1");
        }
    }

    private static ResponseEntity<String> redirect(String location) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .header(HttpHeaders.LOCATION, URI.create(location).toString())
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
