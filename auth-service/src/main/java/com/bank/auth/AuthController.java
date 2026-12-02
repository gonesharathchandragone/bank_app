package com.bank.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
public class AuthController {

    public record Credentials(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Size(min = 6, max = 100) String password) {}

    public record RegisterResponse(Long id, String username) {}

    public record LoginResponse(String token, Long userId, String username) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody Credentials c) {
        if (users.existsByUsername(c.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
        }
        User saved = users.save(new User(c.username(), encoder.encode(c.password())));
        return new RegisterResponse(saved.getId(), saved.getUsername());
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody Credentials c) {
        User user = users.findByUsername(c.username())
                .filter(u -> encoder.matches(c.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        return new LoginResponse(jwt.generate(user), user.getId(), user.getUsername());
    }
}
