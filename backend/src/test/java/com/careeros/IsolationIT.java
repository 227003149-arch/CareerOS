package com.careeros;

import com.careeros.security.AccessTokens;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties={"spring.datasource.url=jdbc:postgresql://127.0.0.1:15432/postgres",
    "spring.datasource.username=check_user","spring.profiles.active=local"})
@AutoConfigureMockMvc
class IsolationIT {
    @Autowired JdbcTemplate db;
    @Autowired AccessTokens tokens;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    static final String API="/api/v1";
    static final String MARKER="PrivateFixtureOnly";
    record Actor(UUID id,String bearer) {}
    Actor alice,bob,admin;

    Actor actor(String role) {
        var id=db.queryForObject("insert into users(email,password_hash,status,role) values (?,'fixture','ACTIVE',?) returning id",
            UUID.class,UUID.randomUUID()+"@example.invalid",role);
        db.update("insert into user_profiles(user_id,full_name) values (?,'Member')",id);
        var session=UUID.randomUUID();
        db.update("insert into sessions(id,user_id,expires_at) values (?,?,now()+interval '1 day')",session,id);
        return new Actor(id,"Bearer "+tokens.issue(id,session,role));
    }

    @BeforeEach void setup() {
        alice=actor("USER"); bob=actor("USER"); admin=actor("ADMIN");
    }

    JsonNode call(Actor actor,MockHttpServletRequestBuilder request,Object data,int code) throws Exception {
        if (data!=null) request.contentType("application/json").content(json.writeValueAsBytes(data));
        var response=mvc.perform(request.header("Authorization",actor.bearer).with(csrf().asHeader()))
            .andExpect(status().is(code)).andReturn().getResponse();
        assertThat(response.getHeader("Cache-Control")).contains("no-store");
        if (!actor.id.equals(alice.id)) assertThat(response.getContentAsString()).doesNotContain(MARKER);
        return json.readTree(response.getContentAsByteArray());
    }

    UUID insert(String statement) { return db.queryForObject(statement+" returning id",UUID.class,alice.id); }

    @Test void regularAndAdministrativeSessionsShareTheSameOwnershipBoundary() throws Exception {
        var app=insert("insert into job_applications(user_id,company,job_title,status) values (?,'PrivateFixtureOnly','Developer','SAVED')");
        var interview=db.queryForObject("""
            insert into interviews(user_id,application_id,starts_at,time_zone,round,type,status)
            values (?,?,now(),'UTC','PrivateFixtureOnly','Video','SCHEDULED') returning id
            """,UUID.class,alice.id,app);
        var skill=insert("insert into skills(user_id,name,category,proficiency,progress) values (?,'PrivateFixtureOnly','UI','BEGINNER',15)");
        var goal=insert("insert into career_goals(user_id,title,category,priority,progress) values (?,'PrivateFixtureOnly','Design','HIGH',0)");
        var job=insert("""
            insert into job_listings(user_id,company,title,location,experience,remote,url,description)
            values (?,'PrivateFixtureOnly','Role','','',false,'https://example.invalid/member','PrivateFixtureOnly')
            """);
        var notice=insert("""
            insert into notifications(user_id,category,source_id,message,event_key)
            values (?,'ACCOUNT',gen_random_uuid(),'PrivateFixtureOnly','fixture')
            """);
        var grant=db.queryForObject("insert into ai_consent(user_id) values (?) returning grant_id",UUID.class,alice.id);
        var coach=db.queryForObject("""
            insert into coaching_records(user_id,grant_id,kind,title,body) values (?,?,'CHAT','PrivateFixtureOnly','{}') returning id
            """,UUID.class,alice.id,grant);
        var series=insert("insert into resume_series(user_id) values (?)");
        UUID document=UUID.randomUUID();
        db.update("""
            insert into resumes(id,user_id,series_id,version,name,is_default,size_bytes,sha256)
            values (?,?,?,1,'PrivateFixtureOnly',true,10,repeat('a',64))
            """,document,alice.id,series);

        for(var actor:List.of(bob,admin)) {
            for(String path:List.of("applications","interviews","skills","goals","resumes","jobs",
                    "notifications","ai/coach/CHAT","me/export","dashboard","community/people"))
                call(actor,get(API+"/"+path),null,200);
            for(String path:List.of("applications/"+app,"applications/"+app+"/history","interviews/"+interview,
                    "skills/"+skill,"goals/"+goal,"resumes/"+document,"resumes/"+document+"/text","ai/coach/CHAT/"+coach))
                call(actor,get(API+"/"+path),null,404);
            call(actor,post(API+"/resumes/"+document+"/link"),null,404);
            call(actor,delete(API+"/resumes/"+document),null,404);
            call(actor,delete(API+"/ai/coach/CHAT/"+coach),null,404);
            call(actor,put(API+"/jobs/"+job+"/saved"),null,404);
            call(actor,post(API+"/jobs/"+job+"/track"),null,404);
            call(actor,patch(API+"/notifications/"+notice),Map.of("read",true),404);
            call(actor,patch(API+"/applications/"+app+"/status"),Map.of("status","APPLIED"),404);
            call(actor,delete(API+"/interviews/"+interview),null,404);
            call(actor,delete(API+"/skills/"+skill),null,404);
            call(actor,delete(API+"/goals/"+goal),null,404);
        }
        for(String adminPath:List.of("overview","audit","users","reports")) {
            call(admin,get(API+"/admin/"+adminPath),null,200);
            call(bob,get(API+"/admin/"+adminPath),null,403);
        }
        var export=call(alice,get(API+"/me/export"),null,200);
        assertThat(export.toString()).contains(MARKER).doesNotContain("grant_id","event_key","password_hash",
            "sha256","accessToken","audience","refresh_tokens","audit_logs","document_embeddings");
        for (var table:List.of("job_applications","interviews","skills","career_goals","resumes","coaching_records","job_listings","notifications"))
            assertThat(export.at("/workspace/"+table).size()).as(table).isOne();
        assertThat(export.at("/workspace/job_applications/0/status").asText()).isEqualTo("SAVED");
        assertThat(export.at("/workspace/notifications/0/read_at").isNull()).isTrue();
    }

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
    org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping routes;

    @Test void businessRoutesUseResponseBodiesAndValidationNeverEchoesSubmittedMarkup() throws Exception {
        var handlers=routes.getHandlerMethods().values().stream()
            .filter(h->h.getBeanType().getPackageName().startsWith("com.careeros.")).toList();
        assertThat(handlers).isNotEmpty();
        for (var handler:handlers) {
            assertThat(handler.getBeanType().isAnnotationPresent(org.springframework.web.bind.annotation.RestController.class))
                .as(handler.toString()).isTrue();
            assertThat(handler.getMethod().getGenericReturnType().getTypeName())
                .doesNotContain("ModelAndView","SseEmitter","FragmentsRendering","org.springframework.web.servlet.View");
        }
        var response=mvc.perform(post(API+"/auth/login").with(csrf().asHeader()).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("email","<b>PrivateFixtureOnly</b>","password","fixture"))))
            .andExpect(status().isBadRequest()).andReturn();
        assertThat(response.getModelAndView()).isNull();
        assertThat(response.getResponse().getContentType()).startsWith("application/problem+json");
        assertThat(response.getResponse().getContentAsString()).contains("fieldErrors").doesNotContain(MARKER,"<b>");
    }

    @Test void suspensionRevokesRealBearerAndRefreshFamiliesAcrossModules() throws Exception {
        var token=UUID.randomUUID().toString();
        var digest=java.security.MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        db.update("insert into refresh_tokens(digest,session_id) select ?,id from sessions where user_id=?",
            HexFormat.of().formatHex(digest),alice.id);
        call(alice,get(API+"/dashboard"),null,200);
        String path=API+"/admin/users/"+alice.id;
        call(admin,patch(path),Map.of("status","DISABLED"),204);
        for(String endpoint:List.of("me/export","resumes","ai/settings","community/posts","dashboard","notifications"))
            call(alice,get(API+"/"+endpoint),null,401);
        call(admin,patch(path),Map.of("status","ACTIVE"),204);
        call(alice,get(API+"/me"),null,401);
        mvc.perform(post(API+"/auth/refresh").cookie(new jakarta.servlet.http.Cookie("careeros_refresh",token))
            .with(csrf().asHeader())).andExpect(status().isUnauthorized());
    }
}
