package com.careeros.resume;

import com.careeros.cloud.CloudDatabase;
import java.io.ByteArrayOutputStream;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.flywaydb.core.Flyway;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Manual, signed-in operator check. Never run by the automated test suites. */
public final class CloudProbe {
    private CloudProbe() {}

    public static void main(String[] args) {
        int stage=10;
        try {
            var env=new StandardEnvironment();
            env.setActiveProfiles("prod","vector","cloud");
            System.setProperty("spring.flyway.default-schema","careeros");
            String ref=env.getRequiredProperty("SUPABASE_PROJECT_REF");
            if (!"authorized-m12".equals(System.getenv("CAREEROS_PROBE"))) throw new IllegalStateException();
            stage=11;
            try (var source=new CloudDatabase().cloudDataSource(env)) {
                var sql=JdbcClient.create(source);
                stage=12;
                if (!sql.sql("""
                    select current_user='careeros' and current_schema()='careeros' and not rolsuper
                         and not rolcreatedb and not rolcreaterole and not rolbypassrls
                         and not has_schema_privilege('anon','careeros','USAGE')
                         and not has_schema_privilege('authenticated','careeros','USAGE')
                         and vector_dims('[1,2]'::vector)=2
                      from pg_roles where rolname=current_user
                    """).query(Boolean.class).single()) throw new IllegalStateException();
                stage=13;
                var flyway=Flyway.configure().dataSource(source).defaultSchema("careeros").schemas("careeros")
                    .createSchemas(false).cleanDisabled(true)
                    .locations("classpath:db/migration","classpath:db/vector","classpath:db/cloud").load();
                flyway.migrate();
                flyway.validate();
                if (flyway.info().applied().length!=10 || flyway.info().pending().length!=0)
                    throw new IllegalStateException();
            }
            stage=19;
            System.clearProperty("spring.flyway.default-schema");
            try (var app=org.springframework.boot.SpringApplication.run(com.careeros.CareerOsApplication.class,
                    "--spring.profiles.active=prod,vector,cloud","--server.address=127.0.0.1","--server.port=0")) {
                stage=20;
                if (!app.getBean(PrivateFiles.class).remote() || app.getBean(Flyway.class).info().pending().length!=0)
                    throw new IllegalStateException();
                var origin="http://127.0.0.1:"+app.getEnvironment().getRequiredProperty("local.server.port");
                var local=HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
                    .followRedirects(HttpClient.Redirect.NEVER).build();
                for (var path:List.of("/actuator/health","/api/v1/resumes","/v3/api-docs")) {
                    var request=HttpRequest.newBuilder(URI.create(origin+path)).timeout(Duration.ofSeconds(15)).GET().build();
                    int expected=path.equals("/actuator/health") ? 200 : 401;
                    if (local.send(request,HttpResponse.BodyHandlers.discarding()).statusCode()!=expected)
                        throw new IllegalStateException();
                }
            }
            stage=14;
            var store=new SupabaseObjects(ref,env.getRequiredProperty("SUPABASE_SECRET_KEY"));
            store.checkBucket();
            var id=UUID.randomUUID();
            byte[] pdf;
            try (var doc=new PDDocument(); var buffer=new ByteArrayOutputStream()) {
                doc.addPage(new PDPage());
                doc.save(buffer);
                pdf=buffer.toByteArray();
            }
            stage=15;
            store.write(id,pdf);
            try {
                stage=16;
                if (!Arrays.equals(pdf,store.read(id))) throw new IllegalStateException();
                stage=17;
                var client=HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
                    .followRedirects(HttpClient.Redirect.NEVER).build();
                var uri=URI.create("https://"+ref+".supabase.co/storage/v1/object/public/careeros-resumes/"+id+".pdf");
                int result=client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12)).GET().build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode();
                if (!Set.of(400,401,403,404).contains(result)) throw new IllegalStateException();
            } finally {
                if (!store.remove(id)) System.exit(18);
            }
        } catch (Exception ignored) {
            System.exit(stage);
        }
    }
}
