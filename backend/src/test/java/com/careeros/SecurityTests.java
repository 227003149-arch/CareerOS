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
        mvc.perform(post("/actuator/health")).andExpect(status().isForbidden());
    }
}
