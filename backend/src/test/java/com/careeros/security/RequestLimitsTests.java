package com.careeros.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.assertj.core.api.Assertions.assertThat;

class RequestLimitsTests {
    private final RequestLimits limits = new RequestLimits();

    private int send(String client,int length) throws Exception {
        var request = new MockHttpServletRequest("POST","/api/v1/auth/login");
        request.setServletPath(request.getRequestURI());
        request.setRemoteAddr(client);
        request.setContent(new byte[length]);
        var response = new MockHttpServletResponse();
        limits.doFilter(request,response,new MockFilterChain());
        return response.getStatus();
    }

    @Test void limitsPasswordAttemptsByClientAndRejectsOversizeRequests() throws Exception {
        for (int i=0;i<20;i++) assertThat(send("one",100)).isEqualTo(200);
        assertThat(send("one",100)).isEqualTo(429);
        assertThat(send("two",100)).isEqualTo(200);
        assertThat(send("two",220001)).isEqualTo(413);
    }
}
