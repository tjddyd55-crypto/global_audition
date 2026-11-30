package com.audition.platform.infra;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the initial password that the V17 seed migration documents in a comment, so tests can prove
 * it no longer works without repeating it in test sources.
 */
public final class SeedMigrationPassword {

    private static final Pattern COMMENT = Pattern.compile("^--\\s*비밀번호:\\s*(\\S+)\\s*$", Pattern.MULTILINE);

    private SeedMigrationPassword() {
    }

    public static String read() {
        try (InputStream in = SeedMigrationPassword.class.getClassLoader()
                .getResourceAsStream(SuperAdminBootstrapRunner.SEED_MIGRATION)) {
            if (in == null) {
                throw new IllegalStateException("seed migration not on classpath");
            }
            Matcher m = COMMENT.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            if (!m.find()) {
                throw new IllegalStateException("seed migration password comment not found");
            }
            return m.group(1);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
