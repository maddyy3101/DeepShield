package com.deepshield;

import com.deepshield.entity.Role;
import com.deepshield.entity.User;
import com.deepshield.repository.RoleRepository;
import com.deepshield.repository.UserRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableCaching
@EnableScheduling
public class DeepShieldApplication {
    public static void main(String[] args) {
        SpringApplication.run(DeepShieldApplication.class, args);
    }

    @Bean
    ApplicationRunner bootstrapAdmin(
            ObjectProvider<UserRepository> usersProvider,
            ObjectProvider<RoleRepository> rolesProvider,
            ObjectProvider<PasswordEncoder> passwordEncoderProvider,
            @Value("${app.bootstrap-admin.enabled:true}") boolean enabled,
            @Value("${app.bootstrap-admin.email:admin@deepshield.io}") String email,
            @Value("${app.bootstrap-admin.password:Admin@123}") String password) {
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
