package com.deepshield;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class StartupSecurityTest {
    private final WebApplicationContextRunner context = new WebApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(DeepShieldApplication.class)
            .withPropertyValues(
                    "spring.datasource.url=jdbc:h2:mem:startup-security;MODE=PostgreSQL",
                    "spring.datasource.driver-class-name=org.h2.Driver",
                    "spring.datasource.username=sa", "spring.datasource.password=",
                    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.flyway.enabled=false",
                    "app.bootstrap-admin.enabled=true");

    @Test
    void activeProfileRequiresJwtSecret() {
        context.withPropertyValues("spring.profiles.active=local-postgres", "app.jwt.secret=",
                        "app.bootstrap-admin.password=local-test-admin-password")
                .run(app -> assertThat(app.getStartupFailure()).hasRootCauseMessage("JWT_SECRET must be at least 32 bytes."));
    }

    @Test
    void activeProfileRejectsDefaultBootstrapPassword() {
        context.withPropertyValues("spring.profiles.active=local-postgres",
                        "app.jwt.secret=0123456789abcdefghijklmnopqrstuvwxyz",
                        "app.bootstrap-admin.password=Admin@123")
                .run(app -> assertThat(app.getStartupFailure()).hasRootCauseMessage(
                        "BOOTSTRAP_ADMIN_PASSWORD must be set to a non-default password."));
    }

    @Test
    void activeProfileAcceptsConfiguredSecrets() {
        context.withPropertyValues("spring.profiles.active=local-postgres",
                        "app.jwt.secret=0123456789abcdefghijklmnopqrstuv",
                        "app.bootstrap-admin.password=local-test-admin-password")
                .run(app -> assertThat(app).hasNotFailed());
    }

    @Test
    void defaultProfileStartsWithWarnings(CapturedOutput output) {
        context.withPropertyValues("app.jwt.secret=", "app.bootstrap-admin.password=Admin@123")
                .run(app -> {
                    assertThat(app).hasNotFailed();
                    assertThat(output.getOut()).contains("tokens will not survive a restart", "public demo password");
                });
    }
}
