package com.nhlstenden.fleetmaster.account.controller;

import com.nhlstenden.fleetmaster.account.dto.AuthResponse;
import com.nhlstenden.fleetmaster.account.dto.LoginRequest;
import com.nhlstenden.fleetmaster.account.dto.RegisterRequest;
import com.nhlstenden.fleetmaster.account.dto.RegistrationResponse;
import com.nhlstenden.fleetmaster.account.service.AccountService;
import jakarta.validation.Valid;
import java.net.URI;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegisterRequest request) {
        RegistrationResponse response = accounts.register(request);
        return ResponseEntity.created(URI.create("/api/v1/companies/" + response.companyId())).body(response);
    }

    @GetMapping("/verify")
    public Map<String, String> verify(@RequestParam String token) {
        accounts.verifyEmail(token);
        return Map.of("message", "Account verified. You can now sign in.");
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return accounts.login(request);
    }

    @GetMapping("/me")
    public AuthResponse.UserProfile me(Principal principal) {
        return accounts.profile(principal.getName());
    }
}
