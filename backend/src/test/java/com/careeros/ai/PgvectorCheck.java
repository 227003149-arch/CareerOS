package com.careeros.ai;

import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.*;

@AutoConfigureMockMvc
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.profiles.active=local,vector","careeros.ai.per-minute=12",
    "careeros.resume-directory=target/vector-test-files","careeros.outbox=target/vector-test-outbox"})
class PgvectorCheck {
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
        DockerImageName.parse("pgvector/pgvector:0.8.2-pg18").asCompatibleSubstituteFor("postgres"))
        .withPassword(UUID.randomUUID().toString());

    private static ChatFixture fixture;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry settings) throws java.io.IOException {
        if ("true".equals(System.getenv("CAREEROS_CI_FIXTURE"))) {
            fixture = new ChatFixture();
            settings.add("CAREEROS_LOCAL_KEY", () -> fixture.key);
        }
        POSTGRES.start();
        var dataSource=new org.springframework.jdbc.datasource.DriverManagerDataSource(
            POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword());
        var nativeConfig=org.flywaydb.core.Flyway.configure().dataSource(dataSource).locations("classpath:db/migration");
        nativeConfig.target("8").load().migrate();
        JdbcTemplate legacy=new JdbcTemplate(dataSource);
        var member=legacy.queryForObject("""
            insert into users(email,password_hash,status) values ('upgrade@example.invalid','fixture','ACTIVE') returning id
            """,UUID.class);
        legacy.update("""
            insert into job_listings(user_id,provider_id,company,title,location,experience,remote,url,description,expires_at)
            values (?,null,'Example','Import','','',false,'https://example.invalid/sample','Synthetic',null),
                   (null,97,'Example','Feed','','',true,'https://example.invalid/archive','Synthetic',now())
            """,member);
        legacy.update("insert into saved_jobs(user_id,job_id) select ?,id from job_listings",member);
        org.flywaydb.core.Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate();
        settings.add("spring.datasource.url",POSTGRES::getJdbcUrl);
        settings.add("spring.datasource.username",POSTGRES::getUsername);
        settings.add("spring.datasource.password",POSTGRES::getPassword);
    }

    @AfterAll static void stop() {
        if (fixture != null) fixture.close();
        POSTGRES.stop();
    }

    @Autowired JdbcTemplate db;

    @Test void cloudRoleMigratesAndHandlesPrivateStorage() throws Exception {
        com.careeros.resume.CloudSchemaScenario.verify();
    }

    @Test void existingBookmarksRetainCorrectOwnershipAfterUpgrade() {
        assertThat(db.queryForList("""
            select s.shared from saved_jobs s join users u on u.id=s.user_id
            join job_listings j on j.id=s.job_id and j.audience=s.audience
            where u.email='upgrade@example.invalid' order by s.shared
            """,Boolean.class)).containsExactly(false,true);
    }

    @Test void vectorCanBeEnabledAfterNativeCoachingMigration() {
        assertThat(db.queryForList("select version from flyway_schema_history where success and version in ('6','7','8','9') order by installed_rank",
            String.class)).containsExactly("7","8","9","6");
    }

    @org.springframework.boot.test.web.server.LocalServerPort int port;

    @Test void localSearchInBrowser() throws Exception {
        var app=java.nio.file.Path.of("../frontend").toAbsolutePath().normalize();
        var target=java.nio.file.Path.of("target").toAbsolutePath();
        var builder=new ProcessBuilder("node","node_modules/@playwright/test/cli.js","test","workspace.spec.js",
            "--grep","candidate","--output",target.resolve("vector-playwright").toString())
            .directory(app.toFile()).redirectErrorStream(true)
            .redirectOutput(target.resolve("vector-browser.log").toFile());
        builder.environment().put("API_TARGET","http://127.0.0.1:"+port);
        builder.environment().put("CAREEROS_OUTBOX",target.resolve("vector-test-outbox").toString());
        if (builder.environment().remove("CAREEROS_LOCAL_KEY")!=null || fixture!=null) builder.environment().put("CAREEROS_MODEL_TEST","true");
        builder.environment().put("CAREEROS_VECTOR_TEST","true");
        builder.environment().put("CAREEROS_SCREENSHOTS",target.resolve("vector-playwright").toString());
        var browser=builder.start();
        try {
            assertThat(browser.waitFor(600,TimeUnit.SECONDS)).isTrue();
            assertThat(browser.exitValue()).as("See target/vector-browser.log").isZero();
            if (fixture!=null) assertThat(fixture.calls.get()).as("CI model requests").isGreaterThanOrEqualTo(6);
        } finally {
            if (browser.isAlive()) browser.destroyForcibly();
        }
    }

    @Autowired AiPolicy policy;
    @Autowired MockMvc mvc;
    @Autowired tools.jackson.databind.ObjectMapper json;

    UUID user() {
        return db.queryForObject("insert into users(email,password_hash,status) values (?,'fixture','ACTIVE') returning id",
            UUID.class,UUID.randomUUID()+"@example.invalid");
    }

    int count(String table, UUID user) {
        return db.queryForObject("select count(*) from "+table+" where user_id=?",Integer.class,user);
    }

    String call(UUID user, AbstractMockHttpServletRequestBuilder<?> request, int code) throws Exception {
        // Exercise the real cookie repository. The mock CSRF helper changes shared filter state.
        var csrfResponse=mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk())
            .andReturn().getResponse();
        var token=json.readTree(csrfResponse.getContentAsString()).get("token").asString();
        return mvc.perform(request.cookie(csrfResponse.getCookie("XSRF-TOKEN")).header("X-XSRF-TOKEN",token)
            .with(jwt().jwt(j->j.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_USER"))))
            .andExpect(status().is(code)).andReturn().getResponse().getContentAsString();
    }

    private String upload(UUID user) throws Exception {
        var bytes=new java.io.ByteArrayOutputStream();
        try (var doc=new org.apache.pdfbox.pdmodel.PDDocument()) {
            var page=new org.apache.pdfbox.pdmodel.PDPage();
            doc.addPage(page);
            try (var text=new org.apache.pdfbox.pdmodel.PDPageContentStream(doc,page)) {
                text.beginText();
                text.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                    org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA),12);
                text.newLineAtOffset(30,760);
                for (int i=0;i<32;i++) {
                    text.showText(i==0?"First passage only.":i<20?"Agile collaboration and product design experience."
                        :"Java PostgreSQL engineer sample@example.invalid");
                    text.newLineAtOffset(0,-18);
                }
                text.endText();
            }
            doc.save(bytes);
        }
        var result=call(user,multipart("/api/v1/resumes").file(new org.springframework.mock.web.MockMultipartFile(
            "file","sample.pdf","application/pdf",bytes.toByteArray())).param("name","Sample"),201);
        return json.readTree(result).get("id").asString();
    }

    @Test void privateIndexRoundTripAndRevocation() throws Exception {
        var alice=user();
        var bob=user();
        var id=upload(alice);
        String base="/api/v1/ai/resumes/"+id;
        var search=post(base+"/search").contentType("application/json").content("{\"query\":\"Java PostgreSQL\"}");
        call(alice,post(base+"/index"),403);
        policy.consent(alice,true);
        policy.consent(bob,true);
        call(bob,post(base+"/index"),404);
        call(alice,search,404);
        assertThat(call(alice,post(base+"/index"),200)).contains("\"chunks\":2");
        call(alice,post(base+"/index"),200);
        assertThat(count("document_embeddings",alice)).isEqualTo(2);
        var hits=json.readTree(call(alice,search,200));
        assertThat(hits.size()).isOne();
        assertThat(hits.at("/0/ordinal").asInt()).isEqualTo(1);
        assertThat(hits.at("/0/similarity").asDouble()).isPositive();
        assertThat(hits.at("/0/excerpt").asString()).contains("Java PostgreSQL").doesNotContain("@","First passage only");
        assertThat(call(alice,post(base+"/search").contentType("application/json").content("{\"query\":\"dentistry\"}"),200))
            .isEqualTo("[]");
        call(bob,post(base+"/search").contentType("application/json").content("{\"query\":\"Java\"}"),404);
        call(bob,delete(base+"/index"),404);
        assertThat(count("document_embeddings",alice)).isEqualTo(2);
        assertThat(policy.settings(bob).requestsToday()).isZero();
        assertThat(policy.settings(alice).requestsToday()).isEqualTo(4);
        call(alice,delete(base+"/index"),204);
        assertThat(count("document_embeddings",alice)).isZero();
        call(alice,post(base+"/index"),200);
        var old=policy.grant(alice);
        policy.consent(alice,false);
        assertThat(count("document_embeddings",alice)).isZero();
        policy.consent(alice,true);
        assertThatThrownBy(()->policy.reserve(alice,old,"SEARCH",1)).isInstanceOf(ResponseStatusException.class);
        call(alice,post(base+"/index"),200);
        call(alice,delete("/api/v1/resumes/"+id),204);
        assertThat(count("document_embeddings",alice)).isZero();
        assertThat(count("ai_usage",alice)).isEqualTo(6);
        db.update("delete from users where id=?",alice);
        assertThat(count("ai_consent",alice)+count("ai_usage",alice)).isZero();
    }

    @Test void concurrentReservationsAndUtcRollover() throws Exception {
        UUID user=user();
        policy.consent(user,true);
        var grant=policy.grant(user);
        try (var executor=Executors.newFixedThreadPool(6)) {
            var jobs=new ArrayList<Future<Integer>>();
            for (int i=0;i<18;i++) jobs.add(executor.submit(()->{
                try { policy.reserve(user,grant,"SEARCH",1); return 1; }
                catch (ResponseStatusException e) { assertThat(e.getStatusCode().value()).isEqualTo(429); return 0; }
            }));
            int admitted=0;
            for (var future:jobs) admitted+=future.get(20,TimeUnit.SECONDS);
            assertThat(admitted).isEqualTo(12);
        }
        db.update("update ai_usage set started_at=now()-interval '2 days' where user_id=?",user);
        assertThat(policy.settings(user).requestsToday()).isZero();
        policy.reserve(user,grant,"INDEX",32768);
        policy.reserve(user,grant,"INDEX",32768);
        assertThatThrownBy(()->policy.reserve(user,grant,"SEARCH",1)).hasMessageContaining("Daily AI limit");
        assertThat(policy.settings(user).reservedTokens()).isEqualTo(65536);
    }

    @Autowired CoachService coach;

    @Test void chatRefreshesWorkspaceEvidenceAndIsolatesUsers() {
        UUID a=user(),b=user();
        policy.consent(a,true);
        policy.consent(b,true);
        db.update("insert into skills(user_id,name,category,proficiency,progress) values (?, 'Kotlin','Lang','BEGINNER',10)",a);
        db.update("insert into skills(user_id,name,category,proficiency,progress) values (?, 'PrivateFramework','Lang','BEGINNER',20)",b);
        var first=coach.chat(a,new CoachController.Message("What are my skills?",null,null,0));
        assertThat(first.body().at("/turns/0/citations/0/excerpt").asString()).contains("Kotlin");
        assertThat(first.body().toString()).doesNotContain("PrivateFramework");
        assertThatThrownBy(()->coach.chat(b,new CoachController.Message("What are my skills?",null,first.id(),0)))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        db.update("update skills set name='Java' where user_id=?",a);
        var next=coach.chat(a,new CoachController.Message("What about those?",null,first.id(),0));
        assertThat(next.body().at("/turns/1/citations").toString()).contains("Java").doesNotContain("Kotlin");
        db.update("delete from skills where user_id=?",a);
        var end=coach.chat(a,new CoachController.Message("What are my skills?",null,first.id(),1));
        assertThat(end.body().at("/turns/2/citations").size()).isZero();
        assertThat(end.body().at("/turns/2/answer").asString()).contains("no matching evidence");
        policy.consent(a,false);
        assertThat(count("coaching_records",a)).isZero();
        var oldThread=new CoachController.Message("What are my skills?",null,first.id(),2);
        var usage=count("ai_usage",a);
        assertThatThrownBy(()->coach.chat(a,oldThread))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        policy.consent(a,true);
        assertThatThrownBy(()->coach.chat(a,oldThread))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        assertThat(count("ai_usage",a)).isEqualTo(usage);
        assertThat(count("coaching_records",a)).isZero();
    }

    @Test void dailyCountCannotBeResetByRegrantingConsent() {
        UUID owner=user();
        policy.consent(owner,true);
        db.update("""
            insert into ai_usage(user_id,operation,reserved_tokens,outcome)
            select ?, 'SEARCH', 1, 'FAILED' from generate_series(1,20)
            """,owner);
        policy.consent(owner,false);
        policy.consent(owner,true);
        var grant=policy.grant(owner);
        assertThatThrownBy(()->policy.reserve(owner,grant,"SEARCH",1)).hasMessageContaining("Daily AI limit");
        assertThat(count("ai_usage",owner)).isEqualTo(20);
    }

    @Test void migrated() {
        assertThat(db.queryForObject("select extversion from pg_extension where extname='vector'",String.class))
            .isEqualTo("0.8.2");
        assertThat(db.queryForObject("select count(*) from flyway_schema_history where success and version='6'",Integer.class)).isOne();
    }
}
