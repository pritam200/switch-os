package com.switchos.support;

import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

public final class Browser {

    private final MockMvc mvc;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    public Browser(MockMvc mvc) {
        this.mvc = mvc;
    }

    public MockHttpServletResponse get(String path) throws Exception {
        return send(MockMvcRequestBuilders.request(HttpMethod.GET, path), false);
    }

    public MockHttpServletResponse postJson(String path, String body) throws Exception {
        return send(MockMvcRequestBuilders.request(HttpMethod.POST, path).contentType(MediaType.APPLICATION_JSON).content(body), true);
    }

    public MockHttpServletResponse postJsonWithoutCsrf(String path, String body) throws Exception {
        return send(MockMvcRequestBuilders.request(HttpMethod.POST, path).contentType(MediaType.APPLICATION_JSON).content(body), false);
    }

    public MockHttpServletResponse putJson(String path, String body) throws Exception {
        return send(MockMvcRequestBuilders.request(HttpMethod.PUT, path).contentType(MediaType.APPLICATION_JSON).content(body), true);
    }

    public MockHttpServletResponse deleteJson(String path, String body) throws Exception {
        return send(MockMvcRequestBuilders.request(HttpMethod.DELETE, path).contentType(MediaType.APPLICATION_JSON).content(body), true);
    }

    public MockHttpServletResponse delete(String path) throws Exception {
        return send(MockMvcRequestBuilders.request(HttpMethod.DELETE, path), true);
    }

    public MockHttpServletResponse post(String path) throws Exception {
        return send(MockMvcRequestBuilders.request(HttpMethod.POST, path), true);
    }

    public boolean hasCookie(String name) {
        return cookies.containsKey(name);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request, boolean withCsrf) throws Exception {
        if (!cookies.isEmpty()) {
            request.cookie(cookies.entrySet().stream().map(e -> new Cookie(e.getKey(), e.getValue())).toArray(Cookie[]::new));
        }
        if (withCsrf && cookies.containsKey("XSRF-TOKEN")) {
            request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        }
        MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
        for (String header : response.getHeaders("Set-Cookie")) {
            String pair = header.split(";", 2)[0];
            int eq = pair.indexOf('=');
            String name = pair.substring(0, eq).trim();
            String value = pair.substring(eq + 1).trim();
            if (value.isEmpty() || header.toLowerCase().contains("max-age=0")) {
                cookies.remove(name);
            } else {
                cookies.put(name, value);
            }
        }
        for (Cookie cookie : response.getCookies()) {
            if (cookie.getMaxAge() == 0) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie.getValue());
            }
        }
        return response;
    }
}
