package com.deepshield;

import com.deepshield.entity.Role;
import com.deepshield.entity.User;
import com.deepshield.repository.RoleRepository;
import com.deepshield.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableCaching
@EnableScheduling
@Slf4j
public class DeepShieldApplication {
    private static final String DEMO_ADMIN_PASSWORD = "Admin@123";

    public static void main(String[] args) {
        SpringApplication.run(DeepShieldApplication.class, args);
    }

    @Bean
    ApplicationRunner bootstrapAdmin(
            ObjectProvider<UserRepository> usersProvider,
            ObjectProvider<RoleRepository> rolesProvider,
            ObjectProvider<PasswordEncoder> passwordEncoderProvider,
            Environment environment,
            @Value("${app.bootstrap-admin.enabled:true}") boolean enabled,
            @Value("${app.bootstrap-admin.email:admin@deepshield.io}") String email,
            @Value("${app.bootstrap-admin.password:" + DEMO_ADMIN_PASSWORD + "}") String password) {
        if (enabled && (password.isBlank() || DEMO_ADMIN_PASSWORD.equals(password))) {
            if (environment.getActiveProfiles().length > 0) {
                throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must be set to a non-default password.");
            }
            log.warn("BOOTSTRAP_ADMIN_PASSWORD is blank or set to the public demo password.");
        }
        return args -> {
            var users = usersProvider.getIfAvailable();
            var roles = rolesProvider.getIfAvailable();
            var passwordEncoder = passwordEncoderProvider.getIfAvailable();
            if (!enabled || users == null || roles == null || passwordEncoder == null
                    || users.existsByEmailIgnoreCase(email)) {
                return;
            }
            var adminRole = roles.findByName(Role.RoleName.ADMIN)
                    .orElseGet(() -> roles.save(new Role(Role.RoleName.ADMIN)));
            var admin = new User();
            admin.setName("DeepShield Administrator");
            admin.setEmail(email.toLowerCase());
            admin.setPassword(passwordEncoder.encode(password));
            admin.setDesignation("Platform Administrator");
            admin.setOrganization("DeepShield");
            admin.setRole(adminRole);
            users.save(admin);
        };
    }
}
