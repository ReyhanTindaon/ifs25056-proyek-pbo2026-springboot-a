package org.delcom.ifs25056springboot.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Memberi cache panjang (1 tahun) pada aset statis berversi pada nama berkasnya, mis. {@code kapsulkunci.v2.css}.
 * Header tidak bisa ditimpa oleh servlet lain; saat isi berkas berubah, naikkan angka versi pada namanya.
 */
public class StaticCacheFilter extends OncePerRequestFilter {
    static final String CACHE_CONTROL = "Cache-Control";
    static final String LONG_CACHE = "public, max-age=31536000, immutable";

    /** Hanya stylesheet berversi (kapsulkunci.vN.css) dan ikon yang mendapat cache panjang. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !(path.matches("/kapsulkunci\\.v\\d+\\.css") || path.startsWith("/icons/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(CACHE_CONTROL, LONG_CACHE);
        chain.doFilter(request, new HttpServletResponseWrapper(response) {
            @Override
            public void setHeader(String name, String value) {
                super.setHeader(name, isCacheControl(name) ? LONG_CACHE : value);
            }

            @Override
            public void addHeader(String name, String value) {
                if (isCacheControl(name)) {
                    super.setHeader(name, LONG_CACHE);
                } else {
                    super.addHeader(name, value);
                }
            }
        });
    }

    private static boolean isCacheControl(String name) {
        return CACHE_CONTROL.equalsIgnoreCase(name);
    }
}
