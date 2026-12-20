package com.careeros.cloud;

import com.zaxxer.hikari.*;
import java.nio.file.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods=false)
@Profile("cloud")
public class CloudDatabase {
    static IllegalStateException invalid() {
        return new IllegalStateException("Cloud configuration incomplete or unsafe.");
    }

    static HikariConfig configuration(Environment env) {
        if (!env.matchesProfiles("prod & vector & !local") ||
            !"careeros".equals(env.getProperty("spring.flyway.default-schema")) ||
            !env.getProperty("spring.flyway.url","").isBlank() ||
            !env.getProperty("CAREEROS_LOCAL_KEY","").isBlank() ||
            !env.getProperty("careeros.outbox","").isBlank() ||
            !env.getProperty("careeros.resume-directory","").isBlank()) throw invalid();
        String host=env.getProperty("SUPABASE_POOLER_HOST","");
        String ref=env.getProperty("SUPABASE_PROJECT_REF","");
        String password=env.getProperty("DB_PASSWORD","");
        String ca=env.getProperty("SUPABASE_CA_FILE","");
        if (!ref.matches("[a-z]{20}") || !host.matches("aws-[0-9]+-ap-south-1[.]pooler[.]supabase[.]com")
            || password.length()<24 || !env.getProperty("SUPABASE_SECRET_KEY","").matches("sb_secret_[a-zA-Z0-9_-]{20,}"))
            throw invalid();
        var cfg=new HikariConfig();
        cfg.setJdbcUrl("jdbc:postgresql://"+host+":5432/postgres");
        cfg.setUsername("careeros."+ref);
        cfg.setPassword(password);
        cfg.addDataSourceProperty("sslmode","verify-full");
        if (ca.isBlank()) {
            cfg.addDataSourceProperty("sslfactory","org.postgresql.ssl.DefaultJavaSSLFactory");
        } else {
            if (!Path.of(ca).isAbsolute() || !Files.isRegularFile(Path.of(ca))) throw invalid();
            cfg.addDataSourceProperty("sslrootcert",ca);
        }
        cfg.addDataSourceProperty("currentSchema","careeros,extensions");
        cfg.addDataSourceProperty("connectTimeout","10");
        cfg.addDataSourceProperty("socketTimeout","40");
        cfg.setMaximumPoolSize(3);
        cfg.setMinimumIdle(0);
        cfg.setConnectionTimeout(15000);
        cfg.setIdleTimeout(60000);
        cfg.setMaxLifetime(600000);
        return cfg;
    }

    @Bean(destroyMethod="close")
    public HikariDataSource cloudDataSource(Environment env) {
        return new HikariDataSource(configuration(env));
    }
}
