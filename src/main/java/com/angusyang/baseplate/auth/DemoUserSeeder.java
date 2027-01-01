package com.angusyang.baseplate.auth;

import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Seeds demo accounts for local evaluation only. See README. */
@Component
public class DemoUserSeeder implements CommandLineRunner {
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public DemoUserSeeder(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seed("admin", "admin123", AppUser.Role.ADMIN);
        seed("user", "user123", AppUser.Role.USER);
    }

    private void seed(String username, String password, AppUser.Role role) {
        if (users.findByUsername(username).isEmpty()) {
            try {
                users.saveAndFlush(new AppUser(username, passwordEncoder.encode(password), role));
            } catch (DataIntegrityViolationException e) {
                // Multi-replica deployment: another pod seeded the same user
                // first and the unique username constraint rejected ours.
                // That is the desired end state, not a startup failure.
            }
        }
    }
}
