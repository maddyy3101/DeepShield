package com.deepshield;

import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertNull;

class FlywayMigrationVersionsTest {
    private static final Pattern VERSIONED_SQL = Pattern.compile("V(.+)__.+\\.sql");

    @Test
    void versionedSqlMigrationsHaveUniqueVersions() throws IOException {
        Path migrations = new ClassPathResource("db/migration").getFile().toPath();
        Map<MigrationVersion, String> migrationsByVersion = new HashMap<>();
        try (var files = Files.walk(migrations)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                var match = VERSIONED_SQL.matcher(name);
                if (match.matches()) {
                    var version = MigrationVersion.fromVersion(match.group(1));
                    String previous = migrationsByVersion.putIfAbsent(version, name);
                    assertNull(previous, () -> "Duplicate Flyway version " + version + ": " + previous + " and " + name);
                }
            }
        }
    }
}
