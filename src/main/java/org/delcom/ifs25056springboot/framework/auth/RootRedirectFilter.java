package org.delcom.ifs25056springboot.framework.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Pengguna yang belum login dialihkan di sisi server (HTTP 302) dari "/" ke "/login",
 * sehingga browser tidak perlu memuat bundle Vaadin hanya untuk redirect lewat JavaScript.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RootRedirectFilter extends OncePerRequestFilter {
    private static final String LOGIN_PATH = "/login";

    private final IUserRepository userRepository;

    public RootRedirectFilter(IUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"GET".equals(request.getMethod())
                || !"/".equals(request.getRequestURI())
                || request.getParameter("v-r") != null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (AuthSession.currentUser(request.getSession(false), userRepository).isPresent()) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Location", LOGIN_PATH);
    }
}