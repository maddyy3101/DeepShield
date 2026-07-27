package com.deepshield.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.deepshield.entity.Role;
import com.deepshield.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class UserRepositoryTest {
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;

    @Test
    void findsUserByEmailIgnoringCase() {
        Role role = roleRepository.save(new Role(Role.RoleName.INVESTIGATOR));
        User user = new User();
        user.setName("Investigator");
        user.setEmail("investigator@example.com");
        user.setPassword("encoded");
        user.setRole(role);
        userRepository.saveAndFlush(user);

        assertThat(userRepository.findByEmailIgnoreCase("INVESTIGATOR@example.com")).isPresent();
    }
}
