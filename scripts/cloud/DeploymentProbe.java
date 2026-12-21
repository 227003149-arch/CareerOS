import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.core.env.StandardEnvironment;
import com.careeros.cloud.CloudDatabase;

/** Manual deployment verification only. No public test account or persistent password. */
class DeploymentProbe {
    static void run() throws Exception {
        if (!"approved-m13".equals(System.getenv("CAREEROS_PROBE"))) throw new IllegalStateException();
        var env = new StandardEnvironment();
        env.setActiveProfiles("prod","vector","cloud");
        System.setProperty("spring.flyway.default-schema","careeros");
        UUID id=UUID.randomUUID();
        String address="probe-"+id+"@example.invalid";
        String password=UUID.randomUUID().toString();
        var encoder=new Pbkdf2PasswordEncoder("",16,600000,
            Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
        try (var pool=new CloudDatabase().cloudDataSource(env)) {
            try (var db=pool.getConnection(); var user=db.prepareStatement(
                "insert into users(id,email,password_hash,status) values (?,?,?,'ACTIVE')");
                var profile=db.prepareStatement("insert into user_profiles(user_id,full_name) values (?,'Synthetic Candidate')")) {
                db.setAutoCommit(false);
                user.setObject(1,id);
                user.setString(2,address);
                user.setString(3,encoder.encode(password));
                user.executeUpdate();
                profile.setObject(1,id);
                profile.executeUpdate();
                db.commit();
            }
            Process child=null;
            try {
                var builder=new ProcessBuilder("node","scripts/cloud/journey.mjs");
                var vars=builder.environment();
                vars.keySet().removeIf(k -> !Set.of("PATH","USERPROFILE","LOCALAPPDATA","APPDATA","TEMP","TMP","SYSTEMROOT",
                    "PROGRAMFILES","PROGRAMFILES(X86)","COMSPEC","PATHEXT","SYSTEMDRIVE","WINDIR").contains(k.toUpperCase(Locale.ROOT)));
                builder.redirectError(ProcessBuilder.Redirect.DISCARD).redirectOutput(ProcessBuilder.Redirect.INHERIT);
                child=builder.start();
                try (var input=child.getOutputStream()) {
                    input.write((address+"\n"+password+"\n").getBytes(StandardCharsets.UTF_8));
                }
                if (!child.waitFor(5,TimeUnit.MINUTES) || child.exitValue()!=0) throw new IllegalStateException();
            } finally {
                if (child!=null && child.isAlive()) child.destroyForcibly();
                try (var db=pool.getConnection();
                     var files=db.prepareStatement("select id from resumes where user_id=?");
                     var remove=db.prepareStatement("delete from users where id=? and email=? and role='USER'");
                     var pending=db.prepareStatement("select count(*) from pending_file_deletions where object_id=?")) {
                    var objects=new ArrayList<UUID>();
                    files.setObject(1,id);
                    try (var rows=files.executeQuery()) { while (rows.next()) objects.add(rows.getObject(1,UUID.class)); }
                    remove.setObject(1,id);
                    remove.setString(2,address);
                    if (remove.executeUpdate()!=1) throw new IllegalStateException();
                    for (var object:objects) {
                        pending.setObject(1,object);
                        for (int i=0;;i++) {
                            try (var rows=pending.executeQuery()) {
                                rows.next();
                                if (rows.getLong(1)==0) break;
                            }
                            if (i>=30) throw new IllegalStateException();
                            Thread.sleep(4000);
                        }
                    }
                    System.out.println("Synthetic user removed. PDF cleanup queue drained for this user.");
                }
            }
        }
    }
    public static void main(String[] args) {
        try {run();} catch (Exception ignored) { System.exit(1); }
    }
}
