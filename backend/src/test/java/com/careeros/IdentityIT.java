package com.careeros;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties={"spring.datasource.url=jdbc:postgresql://127.0.0.1:15432/postgres",
    "spring.datasource.username=check_user","spring.profiles.active=local"})
@AutoConfigureMockMvc
class IdentityIT {
    static final String AUTH="/api/v1/auth/";
    static final String ME="/api/v1/me";
    final String password=UUID.randomUUID().toString();
    final String email=UUID.randomUUID()+"@example.invalid";
    final Map<String,String> credentials=Map.of("email",email,"password",password);
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    MockHttpServletResponse call(MockHttpServletRequestBuilder request, Object body, int expected) throws Exception {
        if (body!=null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(request.with(csrf().asHeader())).andExpect(status().is(expected)).andReturn().getResponse();
    }

    String token(MockHttpServletResponse r) throws Exception {
        return json.readTree(r.getContentAsString()).get("accessToken").asText();
    }

    String code(String purpose,String address) throws Exception {
        var hash=java.security.MessageDigest.getInstance("SHA-256").digest(address.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return Files.readString(Path.of(System.getenv("CAREEROS_OUTBOX"),purpose+"-"+HexFormat.of().formatHex(hash)+".code"));
    }

    String register() throws Exception {
        call(post(AUTH+"register"),Map.of("email",email,"password",password,"fullName","Sample"),202);
        return code("verify",email);
    }

    MockHttpServletResponse login() throws Exception {
        call(post(AUTH+"verify"),Map.of("code",register()),200);
        return call(post(AUTH+"login"),credentials,200);
    }

    @Test void verificationAndRoles() throws Exception {
        mvc.perform(post(AUTH+"register")).andExpect(status().isForbidden());
        call(post(AUTH+"register"),Map.of("role","ADMIN","fullName","Test","email",email,"password",password),400);
        call(post(AUTH+"register"),Map.of("email","bad","password","short"),400);
        String first=register();
        call(post(AUTH+"login"),credentials,401);
        call(post(AUTH+"resend"),Map.of("email",email),200);
        call(post(AUTH+"verify"),Map.of("code",first),400);
        String second=code("verify",email);
        call(post(AUTH+"verify"),Map.of("code",second),200);
        call(post(AUTH+"verify"),Map.of("code",second),400);
        String bearer="Bearer "+token(call(post(AUTH+"login"),credentials,200));
        call(get("/api/v1/admin/access").header("Authorization",bearer),null,403);
        call(get(ME).header("Authorization",bearer+"x"),null,401);
        db.update("update users set role='ADMIN' where email=?",email);
        call(get(ME).header("Authorization",bearer),null,401);
        String admin="Bearer "+token(call(post(AUTH+"login"),credentials,200));
        call(get("/api/v1/admin/access").header("Authorization",admin),null,200);
    }

    @Test void refreshReplayRevokesSession() throws Exception {
        var signed=login();
        Cookie old=signed.getCookie("careeros_refresh");
        assertThat(old.isHttpOnly()).isTrue();
        assertThat(old.getAttribute("SameSite")).isEqualTo("Strict");
        var rotated=call(post(AUTH+"refresh").cookie(old),null,200);
        Cookie next=rotated.getCookie("careeros_refresh");
        assertThat(next.getValue()).isNotEqualTo(old.getValue());
        call(post(AUTH+"refresh").cookie(old),null,401);
        call(post(AUTH+"refresh").cookie(next),null,401);
        call(get(ME).header("Authorization","Bearer "+token(rotated)),null,401);
    }

    @Test void replacingBrowserSessionAndLogoutInvalidateOldAccess() throws Exception {
        var signed=login();
        var newer=call(post(AUTH+"login").cookie(signed.getCookie("careeros_refresh")),credentials,200);
        call(get(ME).header("Authorization","Bearer "+token(signed)),null,401);
        call(post(AUTH+"logout").cookie(newer.getCookie("careeros_refresh")),null,200);
        call(get(ME).header("Authorization","Bearer "+token(newer)),null,401);
    }

    @Test void recoveryAndExpiry() throws Exception {
        var signed=login();
        var address=Map.of("email",email);
        call(post(AUTH+"forgot"),address,200);
        String expired=code("reset",email);
        db.update("update action_tokens set expires_at=now()-interval '1 day' where user_id=(select id from users where email=?)",email);
        call(post(AUTH+"reset"),Map.of("code",expired,"password",password),400);
        call(post(AUTH+"forgot"),address,200);
        String replacement=UUID.randomUUID().toString();
        var reset=Map.of("code",code("reset",email),"password",replacement);
        call(post(AUTH+"reset"),reset,200);
        call(post(AUTH+"reset"),reset,400);
        call(get(ME).header("Authorization","Bearer "+token(signed)),null,401);
        call(post(AUTH+"login"),credentials,401);
        var current=call(post(AUTH+"login"),Map.of("email",email,"password",replacement),200);
        db.update("update sessions set expires_at=now() where user_id=(select id from users where email=?)",email);
        call(post(AUTH+"refresh").cookie(current.getCookie("careeros_refresh")),null,401);
        call(get(ME).header("Authorization","Bearer "+token(current)),null,401);
    }

    @Test void limitsRepeatedFailuresByNormalizedAddressAndBoundsCodeDelivery() throws Exception {
        var code=register();
        call(post(AUTH+"verify"),Map.of("code",code),200);
        for(int i=0;i<5;i++) {
            var attempt=Map.of("email",i%2==0?email.toUpperCase(Locale.ROOT):email,"password","invalid fixture");
            String source="192.0.2."+(i+1);
            call(post(AUTH+"login").with(r->{r.setRemoteAddr(source);return r;}),attempt,401);
        }
        var blocked=call(post(AUTH+"login"),credentials,429);
        assertThat(blocked.getContentAsString()).doesNotContain(email,password);
        for(int i=0;i<3;i++) call(post(AUTH+"forgot"),Map.of("email",email),200);
        call(post(AUTH+"forgot"),Map.of("email",email),429);
    }

    @Test void profileOwnershipAndAccountChanges() throws Exception {
        String auth="Bearer "+token(login());
        var events=call(get("/api/v1/notifications").header("Authorization",auth),null,200);
        assertThat(events.getContentAsString()).contains("Email verified.");
        var other=db.queryForObject("insert into users(email,password_hash) values (?,?) returning id",
            UUID.class,UUID.randomUUID()+"@example.invalid","fixture");
        db.update("insert into user_profiles values (?,?)",other,"Private");
        call(put(ME).header("Authorization",auth),Map.of("fullName","Wrong","userId",other),400);
        call(put(ME).header("Authorization",auth),Map.of("fullName","Bad","portfolio","javascript:alert(1)"),400);
        call(put(ME).header("Authorization",auth),Map.of("fullName","Bad","picture","invalid"),400);
        var image=new java.awt.image.BufferedImage(2,2,java.awt.image.BufferedImage.TYPE_INT_RGB);
        var bytes=new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image,"png",bytes);
        String png=Base64.getEncoder().encodeToString(bytes.toByteArray());
        call(put(ME).header("Authorization",auth),Map.of("fullName","Owner","location","Pune","picture",png),200);
        assertThat(db.queryForObject("select full_name from user_profiles where user_id=?",String.class,other)).isEqualTo("Private");
        String exported=call(get(ME+"/export").header("Authorization",auth),null,200).getContentAsString();
        assertThat(exported).contains("Owner","Pune").doesNotContain("Private","password","digest");
        call(delete(ME).header("Authorization",auth),Map.of("current","incorrect"),403);
        String updated="new-"+email;
        call(post(ME+"/email").header("Authorization",auth),Map.of("email",updated,"password",password),200);
        call(post(AUTH+"confirm-email"),Map.of("code",code("email",updated)),200);
        call(get(ME).header("Authorization",auth),null,401);
        String next="Bearer "+token(call(post(AUTH+"login"),Map.of("email",updated,"password",password),200));
        String fresh=UUID.randomUUID().toString();
        call(post(ME+"/password").header("Authorization",next),Map.of("current",password,"password",fresh),200);
        call(get(ME).header("Authorization",next),null,401);
        String last="Bearer "+token(call(post(AUTH+"login"),Map.of("email",updated,"password",fresh),200));
        call(delete(ME).header("Authorization",last),Map.of("current",fresh),200);
        call(get(ME).header("Authorization",last),null,401);
        assertThat(db.queryForObject("select count(*) from users where email=?",Integer.class,updated)).isZero();
    }
}
