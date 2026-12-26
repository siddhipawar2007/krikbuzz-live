package com.krikbuzz.controller;

import com.krikbuzz.dto.Requests;
import com.krikbuzz.dto.Responses;
import com.krikbuzz.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public Responses.Auth signup(@Valid @RequestBody Requests.Signup body) { return auth.signup(body); }

    @PostMapping("/login")
    public Responses.Auth login(@Valid @RequestBody Requests.Login body) { return auth.login(body); }
}
