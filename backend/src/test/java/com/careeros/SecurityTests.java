package com.careeros;

import com.careeros.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = SecurityTests.class, properties = "spring.profiles.active=prod")
@Import(SecurityConfig.class)
class SecurityTests {
    @org.springframework.test.context.bean.override.mockito.MockitoBean com.careeros.security.AccessTokens tokens;
    @Autowired MockMvc mvc;

    @Test
    void blocksNonPublicPathsIncludingDocumentation() throws Exception {
        for (String path : new String[]{"/api/v1/users", "/actuator/env", "/v3/api-docs", "/swagger-ui/index.html"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(content().string(""));
        }
    }

    @Test
    void refusesWritesWithoutCsrfToken() throws Exception {
        for (String path : new String[]{"/actuator/health","/api/v1/auth/refresh","/api/v1/auth/logout","/api/v1/auth/login"})
            mvc.perform(post(path)).andExpect(status().isForbidden());
    }

    @Test
    void rejectsCrossOriginAndAnonymousAccessWithoutPrivateResponseData() throws Exception {
        mvc.perform(get("/api/v1/me/export").header("Origin","https://example.invalid"))
            .andExpect(status().isUnauthorized()).andExpect(content().string(""))
            .andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
            .andExpect(header().string("Cache-Control","no-store"))
            .andExpect(header().string("Referrer-Policy","no-referrer"))
            .andExpect(header().string("Cross-Origin-Resource-Policy","same-origin"))
            .andExpect(header().string("Content-Security-Policy",org.hamcrest.Matchers.containsString("frame-ancestors 'none'")));
        mvc.perform(options("/api/v1/me").header("Origin","https://example.invalid")
            .header("Access-Control-Request-Method","PUT"))
            .andExpect(status().is4xxClientError()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
