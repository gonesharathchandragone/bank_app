package com.bank.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthControllerTest {
    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;
    @Mock JwtService jwt;
    @InjectMocks AuthController controller;

    private User user(long id) {
        User u = new User("alice", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    @SuppressWarnings("null")
    void registerCreatesUserWithEncodedPassword() {
        when(users.existsByUsername("alice")).thenReturn(false);
        when(encoder.encode("secret1")).thenReturn("hash");
        when(users.save(any(User.class))).thenReturn(user(1L));

        var res = controller.register(new AuthController.Credentials("alice", "secret1"));

        assertEquals(1L, res.id());
        assertEquals("alice", res.username());
        verify(encoder).encode("secret1");
    }

    @Test
    @SuppressWarnings("null")
    void registerRejectsDuplicateUsername() {
        when(users.existsByUsername("alice")).thenReturn(true);

        var ex = assertThrows(ResponseStatusException.class,
                () -> controller.register(new AuthController.Credentials("alice", "secret1")));

        assertEquals(409, ex.getStatusCode().value());
        verify(users, never()).save(any());
    }

    @Test
    void loginReturnsTokenForValidCredentials() {
        User u = user(1L);
        when(users.findByUsername("alice")).thenReturn(Optional.of(u));
        when(encoder.matches("secret1", "hash")).thenReturn(true);
        when(jwt.generate(u)).thenReturn("tok");

        var res = controller.login(new AuthController.Credentials("alice", "secret1"));

        assertEquals("tok", res.token());
        assertEquals(1L, res.userId());
    }

    @Test
    void loginRejectsWrongPassword() {
        when(users.findByUsername("alice")).thenReturn(Optional.of(user(1L)));
        when(encoder.matches("wrong1", "hash")).thenReturn(false);

        var ex = assertThrows(ResponseStatusException.class,
                () -> controller.login(new AuthController.Credentials("alice", "wrong1")));

        assertEquals(401, ex.getStatusCode().value());
        verify(jwt, never()).generate(any());
    }

    @Test
    void loginRejectsUnknownUser() {
        when(users.findByUsername("ghost")).thenReturn(Optional.empty());

        var ex = assertThrows(ResponseStatusException.class,
                () -> controller.login(new AuthController.Credentials("ghost", "secret1")));

        assertEquals(401, ex.getStatusCode().value());
    }
}
