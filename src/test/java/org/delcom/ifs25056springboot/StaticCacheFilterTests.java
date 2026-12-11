package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.config.StaticCacheFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StaticCacheFilterTests {
    private static final String LONG = "public, max-age=31536000, immutable";

    @Test
    void setsLongCacheAndKeepsServletFromOverridingIt() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain(new jakarta.servlet.http.HttpServlet() {
            @Override
            protected void service(jakarta.servlet.http.HttpServletRequest req,
                                   jakarta.servlet.http.HttpServletResponse res) {
                res.setHeader("Cache-Control", "no-cache");
                res.addHeader("cache-control", "max-age=0");
                res.setHeader("X-Satu", "1");
                res.addHeader("X-Dua", "2");
            }
        });
        new StaticCacheFilter().doFilter(new MockHttpServletRequest("GET", "/kapsulkunci.v2.css"), response, chain);
        assertEquals(LONG, response.getHeader("Cache-Control"));
        assertEquals("1", response.getHeader("X-Satu"));
        assertEquals("2", response.getHeader("X-Dua"));
    }

    @Test
    void onlyVersionedStylesheetAndIconsAreCached() throws Exception {
        for (String path : new String[] {"/kapsulkunci.v2.css", "/kapsulkunci.v12.css", "/icons/favicon.svg"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            new StaticCacheFilter().doFilter(new MockHttpServletRequest("GET", path), response, new MockFilterChain());
            assertEquals(LONG, response.getHeader("Cache-Control"), path);
        }
        for (String path : new String[] {"/", "/login", "/kapsulkunci.css", "/uploads/a.png"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            new StaticCacheFilter().doFilter(new MockHttpServletRequest("GET", path), response, new MockFilterChain());
            assertNull(response.getHeader("Cache-Control"), path);
        }
    }
}
