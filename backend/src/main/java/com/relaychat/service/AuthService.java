package com.relaychat.service;

import com.relaychat.dto.UserDTO;
import com.relaychat.entity.User;
import com.relaychat.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
        this.dummyHash = passwords.encode("relaychat-unused-check");
    }

    public UserDTO register(String rawUsername, String rawName, String password) {
        String username = normalize(rawUsername);
        String name = rawName == null ? "" : rawName.strip();
        if (!username.matches("[a-z0-9_]{3,24}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 3–24 letters, digits or underscores for the username.");
        }
        if (name.isBlank() || name.length() > 40 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a display name of 1–40 characters.");
        }
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use at least 8 characters and no more than 72 UTF-8 bytes.");
        }
        try {
            return UserDTO.from(users.saveAndFlush(new User(username, name, passwords.encode(password))));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This username is taken.");
        }
    }

    public UserDTO login(String username, String password) {
        var user = users.findByUsername(normalize(username));
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(password, user.map(User::getPasswordHash).orElse(dummyHash))
                || user.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Username or password is incorrect.");
        }
        return UserDTO.from(user.orElseThrow());
    }

    public UserDTO find(long id) {
        return users.findById(id).map(UserDTO::from)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in again."));
    }

    private String normalize(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }
}
