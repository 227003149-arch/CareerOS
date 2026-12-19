package com.careeros.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;

class ProfileTests {
    @Test void productionRejectsLocalOverridesWithoutReportingTheirValues() {
        var env=new MockEnvironment();
        env.setActiveProfiles("prod");
        SecurityConfig.validateProfiles(env,true,false);
        assertThatIllegalStateException().isThrownBy(()->SecurityConfig.validateProfiles(env,false,false));
        assertThatIllegalStateException().isThrownBy(()->SecurityConfig.validateProfiles(env,true,true));
        for (String key:new String[]{"careeros.outbox","careeros.resume-directory","CAREEROS_LOCAL_KEY","springdoc.swagger-ui.enabled"}) {
            var overridden=new MockEnvironment().withProperty(key,key.startsWith("springdoc")?"true":"SyntheticMarker");
            overridden.setActiveProfiles("prod");
            assertThatIllegalStateException().isThrownBy(()->SecurityConfig.validateProfiles(overridden,true,false))
                .withMessageNotContaining("SyntheticMarker");
        }
        env.setActiveProfiles("prod","local");
        assertThatIllegalStateException().isThrownBy(()->SecurityConfig.validateProfiles(env,true,false));
    }
}
