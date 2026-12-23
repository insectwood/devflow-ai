package com.insectwood.devflow.auth;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.common.TextRules;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Sign-up and password verification (REQ-001, DES-FLW-006). */
@Service
public class AuthService {

    private static final Pattern LOGIN_ID = Pattern.compile("[a-z0-9._-]{4,30}");
    private static final int PASSWORD_MAX_BYTES = 72; // BCrypt limit
    private static final int DISPLAY_NAME_MAX = 50;
    private static final String LOGIN_ID_CONSTRAINT = "users_login_id_key";

    private final UserRepository users;
    private final AuthProperties properties;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    /** Compared against when the login ID is unknown, to reduce the response time difference. */
    private final String dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());

    AuthService(UserRepository users, AuthProperties properties) {
        this.users = users;
        this.properties = properties;
    }

    public User signUp(String loginId, String password, String displayName) {
        String name = displayName == null ? "" : displayName.strip();
        List<String> invalid = new ArrayList<>();
        if (loginId == null || !LOGIN_ID.matcher(loginId).matches()) {
            invalid.add("login_id");
        }
        if (password == null || TextRules.length(password) < properties.passwordMinLength() || tooLong(password)
                || TextRules.hasNul(password)) {
            invalid.add("password");
        }
        if (name.isEmpty() || TextRules.length(name) > DISPLAY_NAME_MAX || TextRules.hasNul(name)) {
            invalid.add("display_name");
        }
        if (!invalid.isEmpty()) {
            throw new InvalidSignupException(invalid);
        }
        if (users.existsByLoginId(loginId)) {
            throw new LoginIdTakenException();
        }
        try {
            return users.saveAndFlush(new User(loginId, passwordEncoder.encode(password), name));
        } catch (DataIntegrityViolationException e) {
            // A concurrent sign-up can pass the check above; the UNIQUE constraint decides.
            if (e.getCause() instanceof ConstraintViolationException violation
                    && LOGIN_ID_CONSTRAINT.equals(violation.getConstraintName())) {
                throw new LoginIdTakenException();
            }
            throw e;
        }
    }

    public User authenticate(String loginId, String password) {
        List<InvalidFieldsException.Violation> invalid = new ArrayList<>();
        if (TextRules.hasNul(loginId)) {
            invalid.add(InvalidFieldsException.field("login_id"));
        }
        if (TextRules.hasNul(password)) {
            invalid.add(InvalidFieldsException.field("password"));
        }
        if (!invalid.isEmpty()) {
            throw new InvalidFieldsException(invalid);
        }
        Optional<User> user = users.findByLoginId(loginId);
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        // No stored password can exceed the BCrypt limit, so longer input never matches.
        boolean matches = !tooLong(password) && passwordEncoder.matches(password, hash);
        if (user.isEmpty() || !matches) {
            throw new LoginFailedException();
        }
        return user.get();
    }

    public Optional<User> findById(UUID id) {
        return users.findById(id);
    }

    public Optional<User> findByLoginId(String loginId) {
        return users.findByLoginId(loginId);
    }

    public List<User> findAllByIds(Collection<UUID> ids) {
        return users.findAllById(ids);
    }

    private static boolean tooLong(String password) {
        return password.getBytes(UTF_8).length > PASSWORD_MAX_BYTES;
    }
}
