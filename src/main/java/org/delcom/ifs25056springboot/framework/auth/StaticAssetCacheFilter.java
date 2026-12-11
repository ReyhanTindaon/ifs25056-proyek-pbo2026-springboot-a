package org.delcom.ifs25056springboot.framework.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Berkas /VAADIN/build/** bernama hash (berubah tiap build), jadi aman di-cache 1 tahun.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class StaticAssetCacheFilter extends OncePerRequestFilter {
    private static final String CACHE_CONTROL = "Cache-Control";
    private static final String IMMUTABLE = "public, max-age=31536000, immutable";
    private static final String BUILD_PREFIX = "/VAADIN/build/";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"GET".equals(request.getMethod()) || !request.getRequestURI().startsWith(BUILD_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(request, new ImmutableCacheResponse(response));
    }

    private static final class ImmutableCacheResponse extends HttpServletResponseWrapper {
        ImmutableCacheResponse(HttpServletResponse response) {
            super(response);
            response.setHeader(CACHE_CONTROL, IMMUTABLE);
        }

        @Override
        public void setHeader(String name, String value) {
            super.setHeader(name, CACHE_CONTROL.equalsIgnoreCase(name) ? IMMUTABLE : value);
        }

        @Override
        public void addHeader(String name, String value) {
            if (CACHE_CONTROL.equalsIgnoreCase(name)) {
                super.setHeader(name, IMMUTABLE);
            } else {
                super.addHeader(name, value);
            }
        }
    }
}