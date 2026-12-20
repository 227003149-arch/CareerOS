package com.careeros.resume;

import java.nio.file.*;
import java.util.*;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import static org.assertj.core.api.Assertions.*;

public final class CloudSchemaScenario {
    private CloudSchemaScenario() {}

    public static void verify() throws Exception {
        try (var db=new PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:0.8.2-pg18")
                 .asCompatibleSubstituteFor("postgres")).withPassword(UUID.randomUUID().toString());
             var fixture=new StorageFixture()) {
            db.start();
            String password;
            var admin=new DriverManagerDataSource(db.getJdbcUrl(),db.getUsername(),db.getPassword());
            try (var connection=admin.getConnection(); var statement=connection.createStatement()) {
                connection.setAutoCommit(false);
                var path=Path.of("../scripts/cloud");
                statement.execute(Files.readString(path.resolve("bootstrap.sql")));
                statement.execute(Files.readString(path.resolve("role-password.sql")));
                try (var rs=statement.executeQuery("select current_setting('careeros.bootstrap')")) {
                    if (!rs.next()) throw new IllegalStateException("No role credential");
                    password=rs.getString(1);
                }
                connection.commit();
            }
            var source=new DriverManagerDataSource(db.getJdbcUrl(),"careeros",password);
            var flyway=Flyway.configure().dataSource(source).defaultSchema("careeros").schemas("careeros")
                .createSchemas(false).locations("classpath:db/migration","classpath:db/vector","classpath:db/cloud")
                .load();
            assertThat(flyway.migrate().migrationsExecuted).isEqualTo(10);
            assertThat(flyway.migrate().migrationsExecuted).isZero();
            flyway.validate();
            var sql=JdbcClient.create(source);
            assertThat(sql.sql("""
                select current_schema()='careeros' and not rolsuper and not rolcreatedb and not rolcreaterole
                   and not rolbypassrls and not has_schema_privilege('public','CREATE')
                   and to_regclass('public.users') is null
                   and to_regclass('careeros.document_embeddings') is not null
                   and vector_dims('[1,2]'::vector)=2
                from pg_roles where rolname=current_user
                """).query(Boolean.class).single()).isTrue();

            var transaction=new DataSourceTransactionManager(source);
            var files=new PrivateFiles("",sql,Optional.of(fixture.storage),transaction);
            var id=UUID.randomUUID();
            var tx=new TransactionTemplate(transaction);
            byte[] bytes={1,2,3};
            tx.executeWithoutResult(status->files.write(id,bytes));
            assertThat(files.read(id)).isEqualTo(bytes);
            sql.sql("update cloud_storage_usage set downloads=40").update();
            assertThatThrownBy(()->files.read(id)).hasMessageContaining("429");
            sql.sql("update cloud_storage_usage set usage_day=current_date-2").update();
            assertThat(files.read(id)).isEqualTo(bytes);
            sql.sql("insert into pending_file_deletions(object_id) values (?)").param(id).update();
            fixture.failDelete=true;
            files.cleanUp();
            assertThat(fixture.objects).hasSize(1);
            tx.executeWithoutResult(status->{
                files.write(UUID.randomUUID(),bytes);
                status.setRollbackOnly();
            });
            assertThat(sql.sql("select count(*) from pending_file_deletions").query(Integer.class).single()).isEqualTo(2);
            fixture.failDelete=false;
            files.cleanUp();
            assertThat(fixture.objects).isEmpty();
            assertThat(sql.sql("select count(*) from pending_file_deletions").query(Integer.class).single()).isZero();
        }
    }
}
