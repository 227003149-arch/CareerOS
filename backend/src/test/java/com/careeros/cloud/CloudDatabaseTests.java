package com.careeros.cloud;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;

class CloudDatabaseTests {
    static MockEnvironment settings() {
        var env=new MockEnvironment();
        env.setActiveProfiles("prod","vector","cloud");
        return env.withProperty("spring.flyway.default-schema","careeros")
            .withProperty("SUPABASE_PROJECT_REF","a".repeat(20))
            .withProperty("SUPABASE_POOLER_HOST","aws-0-ap-south-1.pooler.supabase.com")
            .withProperty("DB_PASSWORD",UUID.randomUUID().toString())
            .withProperty("SUPABASE_SECRET_KEY","sb_secret_"+UUID.randomUUID());
    }

    @Test void pinsSessionPoolAndVerifiesServerIdentity(@TempDir Path dir) throws Exception {
        var env=settings();
        var config=CloudDatabase.configuration(env);
        assertThat(config.getJdbcUrl()).isEqualTo("jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:5432/postgres");
        assertThat(config.getMaximumPoolSize()).isEqualTo(3);
        assertThat(config.getUsername()).startsWith("careeros.");
        assertThat(config.getDataSourceProperties()).containsEntry("sslmode","verify-full")
            .containsEntry("currentSchema","careeros,extensions")
            .containsEntry("sslfactory","org.postgresql.ssl.DefaultJavaSSLFactory");
        var ca=Files.createFile(dir.resolve("root.crt")).toString();
        config=CloudDatabase.configuration(env.withProperty("SUPABASE_CA_FILE",ca));
        assertThat(config.getDataSourceProperties()).containsEntry("sslrootcert",ca).doesNotContainKey("sslfactory");
    }

    @Test void rejectsMixedProfilesAndUntrustedInputsBeforeConnecting() {
        var env=settings();
        env.setActiveProfiles("local","cloud");
        assertThatIllegalStateException().isThrownBy(()->CloudDatabase.configuration(env));
        for (var key:List.of("spring.flyway.default-schema","spring.flyway.url","CAREEROS_LOCAL_KEY",
            "careeros.outbox","careeros.resume-directory","SUPABASE_PROJECT_REF","SUPABASE_POOLER_HOST",
            "DB_PASSWORD","SUPABASE_SECRET_KEY","SUPABASE_CA_FILE")) {
            assertThatIllegalStateException().isThrownBy(()->CloudDatabase.configuration(
                settings().withProperty(key,"private-marker"))).withMessageNotContaining("private-marker");
        }
    }
}
