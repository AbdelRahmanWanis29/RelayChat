package com.relaychat.controller;

import com.relaychat.dto.UserDTO;
import com.relaychat.service.AuthService;
import jakarta.servlet.http.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    public record Credentials(String username, String password, String displayName) {}

    private final AuthService auth;
    private final HttpSessionSecurityContextRepository contexts;

    public AuthController(AuthService auth, HttpSessionSecurityContextRepository contexts) {
        this.auth = auth;
        this.contexts = contexts;
    }

    @GetMapping("/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("header", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserDTO register(@RequestBody Credentials credentials, HttpServletRequest request, HttpServletResponse response) {
        return signIn(auth.register(credentials.username(), credentials.displayName(), credentials.password()), request, response);
    }

    @PostMapping("/auth/login")
    UserDTO login(@RequestBody Credentials credentials, HttpServletRequest request, HttpServletResponse response) {
        return signIn(auth.login(credentials.username(), credentials.password()), request, response);
    }

    @GetMapping("/auth/me")
    UserDTO me(Principal principal) {
        return auth.find(Long.parseLong(principal.getName()));
    }

    private UserDTO signIn(UserDTO user, HttpServletRequest request, HttpServletResponse response) {
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(Long.toString(user.id()), null, List.of()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return user;
    }
}
