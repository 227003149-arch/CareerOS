package com.careeros.job;

import tools.jackson.databind.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties={"spring.datasource.url=jdbc:postgresql://127.0.0.1:15432/postgres",
    "spring.datasource.username=check_user","spring.profiles.active=local"})
@AutoConfigureMockMvc
class NetworkIT {
    static final String API="/api/v1", JOBS=API+"/jobs", C=API+"/community", POSTS=C+"/posts",
        ADMIN=API+"/admin", ALERTS=API+"/notifications";
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean Jobicy provider;
    UUID a,b,admin;
    UUID user(String role) {
        UUID id=db.queryForObject("insert into users(email,password_hash,status,role) values (?,'fixture','ACTIVE',?) returning id",
            UUID.class,UUID.randomUUID()+"@example.invalid",role);
        db.update("insert into user_profiles(user_id,full_name) values (?,'Private name')",id);
        return id;
    }
    @AfterAll static void browserFixture(@Autowired JdbcTemplate db,
            @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder) {
        var value=System.getenv("CAREEROS_SMOKE_ADMIN");
        if(value==null) return;
        UUID admin=db.queryForObject("""
            insert into users(email,password_hash,status,role) values ('reviewer@example.invalid',?,'ACTIVE','ADMIN') returning id
            """,UUID.class,encoder.encode(value));
        db.update("insert into user_profiles(user_id,full_name) values (?,'Reviewer')",admin);
        db.update("update job_feed set next_request=now(),refreshed_at=null");
    }

    @BeforeEach void setup() { a=user("USER"); b=user("USER"); admin=user("ADMIN"); }

    JsonNode call(UUID id,MockHttpServletRequestBuilder req,Object body,int code) throws Exception {
        if (id!=null) req.with(jwt().jwt(j->j.subject(id.toString())).authorities(
            new SimpleGrantedAuthority(id.equals(admin)?"ROLE_ADMIN":"ROLE_USER"))).with(csrf().asHeader());
        if (body!=null) req.contentType("application/json").content(json.writeValueAsBytes(body));
        var response=mvc.perform(req).andExpect(status().is(code)).andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray());
    }
    JsonNode read(UUID id,String path) throws Exception { return call(id,get(path),null,200); }

    @Test void discoveryAndTracking() throws Exception {
        for (String path:List.of(JOBS,POSTS,ADMIN+"/overview")) call(null,get(path),null,401);
        var payload=new HashMap<String,Object>(Map.of("company","Sample","title","Java developer","description","Build APIs in Java",
            "location","Pune","experience","Junior","remote",true,"url","javascript:bad"));
        call(a,post(JOBS),payload,400);
        payload.put("url","https://example.invalid/jobs/testing");
        String path=JOBS+"/"+call(a,post(JOBS),payload,201).path("id").asString();
        call(a,post(JOBS),payload,409);
        call(b,put(path+"/saved"),null,404);
        call(b,delete(path),null,404);
        assertThat(read(b,JOBS).toString()).doesNotContain("example.invalid");
        assertThat(read(a,JOBS+"?view=MATCHES").at("/results/items").size()).isZero();
        db.update("update user_profiles set location='Pune',preferred_roles='Developer',interests='APIs',technical_skills='Java',experience='Junior' where user_id=?",a);
        var matches=read(a,JOBS+"?view=MATCHES&role=java&location=pune&remote=true&experience=junior&q=build");
        assertThat(matches.at("/results/items/0/score").asInt()).isEqualTo(100);
        assertThat(matches.at("/results/items/0/reasons").size()).isEqualTo(5);
        assertThat(read(a,JOBS+"?remote=false").toString()).doesNotContain("example.invalid");
        call(a,post(path+"/explain"),null,403);
        call(a,put(API+"/ai/settings"),Map.of("localConsent",true),200);
        call(a,post(path+"/explain"),null,503);
        var notice=read(a,ALERTS).at("/results/items/0");
        assertThat(notice.path("category").asString()).isEqualTo("RECOMMENDATION");
        call(a,patch(ALERTS+"/"+notice.path("id").asString()),Map.of("read",true),204);
        assertThat(read(a,ALERTS).path("unread").asInt()).isZero();
        call(a,post(path+"/track"),null,400);
        call(a,put(path+"/saved"),null,204);
        call(a,delete(path+"/saved"),null,204);
        call(a,put(path+"/saved"),null,204);
        var app=call(a,post(path+"/track"),null,200);
        assertThat(call(a,post(path+"/track"),null,200)).isEqualTo(app);
        assertThat(read(a,API+"/applications/"+app.path("id").asString()).path("status").asString()).isEqualTo("SAVED");
        assertThat(read(a,ALERTS).at("/results/items").size()).isZero();
        call(a,delete(path+"/saved"),null,400);
        assertThat(read(a,API+"/me/export").at("/workspace/saved_jobs").size()).isOne();
        call(a,delete(path),null,204);
    }

    @Test void sharedFeedIsBoundedAndRetainsUnavailableBookmarks() throws Exception {
        var row=new Jobicy.Vacancy(321,"Example","Assembler","Anywhere","Senior","https://jobicy.com/jobs/fixture","Synthetic",null);
        when(provider.fetch()).thenReturn(List.of(row)).thenReturn(List.of()).thenThrow(new Jobicy.Unavailable(Instant.now().plusSeconds(8000)));
        call(a,post(JOBS+"/feed"),null,200);
        call(b,post(JOBS+"/feed"),null,429);
        verify(provider,times(1)).fetch();
        String path=JOBS+"/"+read(b,JOBS).at("/results/items/0/job/id").asString();
        call(b,put(path+"/saved"),null,204);
        call(a,delete(path),null,404);
        db.update("update job_feed set next_request=now()");
        call(a,post(JOBS+"/feed"),null,200);
        assertThat(read(b,JOBS).at("/results/items").size()).isZero();
        assertThat(read(b,JOBS+"?view=SAVED").at("/results/items/0/job/available").booleanValue()).isFalse();
        call(b,post(path+"/track"),null,400);
        db.update("update job_feed set next_request=now()");
        call(b,post(JOBS+"/feed"),null,503);
        assertThat(db.queryForObject("select next_request>now()+interval '2 hours' from job_feed",Boolean.class)).isTrue();
    }

    @Test void profileConsentCommunityOwnershipAndNotifications() throws Exception {
        var profile=new HashMap<String,Object>(Map.of("alias","Sample member","body","Learning SQL","publish",false));
        call(a,post(C+"/profile"),profile,400);
        profile.put("publish",true);
        var card=call(a,post(C+"/profile"),profile,201).path("id").asString();
        String pub=API+"/public/profiles/"+card;
        assertThat(read(null,pub).toString()).contains("Sample member").doesNotContain("Private","email","example.invalid","userId");
        assertThat(read(b,C+"/people?q=SQL").toString()).contains(card);
        assertThat(read(a,C+"/profile").at("/profile/id").asString()).isEqualTo(card);
        String postId=call(a,post(POSTS),Map.of("body","Practice pointers"),201).path("id").asString();
        call(a,post(POSTS),Map.of("body","practice  pointers"),409);
        String path=POSTS+"/"+postId;
        call(b,put(path+"/like"),null,204);
        call(b,put(path+"/like"),null,204);
        String reply=call(b,post(path+"/comments"),Map.of("body","Example reply"),201).path("id").asString();
        call(a,delete(C+"/"+reply),null,404);
        call(b,delete(C+"/"+postId),null,404);
        assertThat(read(b,POSTS+"?q=pointers").at("/items/0/likes").asInt()).isOne();
        assertThat(read(a,path+"/comments").at("/items/0/body").asString()).isEqualTo("Example reply");
        assertThat(read(a,ALERTS).path("unread").asInt()).isEqualTo(2);
        var prefs=new HashMap<String,Object>(Map.of("timeZone","UTC","interviews",true,"applications",true,"goals",true,
            "learning",true,"accountEvents",true,"recommendations",false,"community",false));
        call(a,put(ALERTS+"/preferences"),prefs,200);
        assertThat(read(a,ALERTS).path("unread").asInt()).isZero();
        call(b,delete(path+"/like"),null,204);
        call(b,delete(C+"/"+reply),null,204);
        call(a,delete(C+"/"+card),null,204);
        call(null,get(pub),null,404);
        assertThat(read(b,POSTS+"?q=pointers").toString()).doesNotContain("Sample member","Private name");
        call(a,delete(C+"/"+postId),null,204);
    }

    @Test void moderationAndRateLimits() throws Exception {
        var id=call(a,post(POSTS),Map.of("body","Synthetic report target"),201).path("id").asString();
        var child=call(b,post(POSTS+"/"+id+"/comments"),Map.of("body","Test child"),201).path("id").asString();
        call(b,post(C+"/"+child+"/reports"),Map.of("reason","OTHER"),201);
        call(b,post(C+"/"+id+"/reports"),Map.of("reason","SPAM"),201);
        call(b,post(C+"/"+id+"/reports"),Map.of("reason","SPAM"),409);
        for(String url:List.of("users","overview","reports","audit")) call(b,get(ADMIN+"/"+url),null,403);
        var reports=read(admin,ADMIN+"/reports").path("items");
        assertThat(reports.toString()).contains("Synthetic report target").doesNotContain("email","fixture","Private name");
        for(var report:reports) {
            String path=ADMIN+"/reports/"+report.path("id").asString();
            var data=Map.of("decision",report.path("kind").asString().equals("POST")?"HIDE":"DISMISS");
            call(a,patch(path),data,403);
            call(admin,patch(path),data,204);
            call(admin,patch(path),data,404);
        }
        assertThat(read(b,POSTS+"?q=target").path("items").size()).isZero();
        call(b,get(POSTS+"/"+id+"/comments"),null,404);
        call(b,post(POSTS+"/"+id+"/comments"),Map.of("body","late"),404);
        assertThat(read(a,POSTS+"?mine=true").toString()).contains(id);
        call(a,delete(C+"/"+id),null,204);
        for(int i=1;i<=11;i++) call(a,post(POSTS),Map.of("body","Example "+i),201);
        call(a,post(POSTS),Map.of("body","Exceeded"),429);
        db.update("delete from users where id=?",a);
        assertThat(read(b,POSTS).toString()).doesNotContain("Example 11");
    }

    @Test void adminHasNarrowAccessAndRevokesSessions() throws Exception {
        String path=ADMIN+"/users/";
        assertThat(read(admin,ADMIN+"/overview").has("databaseTime")).isTrue();
        assertThat(read(admin,path.substring(0,path.length()-1)+"?q=example&status=ACTIVE").toString())
            .doesNotContain("password","fixture","Private name","resume");
        var disable=Map.of("status","DISABLED");
        call(a,patch(path+b),disable,403);
        call(admin,patch(path+admin),disable,409);
        db.update("update users set status='PENDING' where id=?",b);
        call(admin,patch(path+b),Map.of("status","ACTIVE"),409);
        db.update("insert into sessions(id,user_id,expires_at) values(gen_random_uuid(),?,now()+interval '1 day')",a);
        call(admin,patch(path+a),disable,204);
        assertThat(db.queryForObject("select count(*) from sessions where user_id=?",Integer.class,a)).isZero();
        call(admin,patch(path+a),Map.of("status","ACTIVE"),204);
        assertThat(read(admin,ADMIN+"/audit").toString()).contains("DISABLED",a.toString());
    }
}
