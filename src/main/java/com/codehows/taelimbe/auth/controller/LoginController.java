package com.codehows.taelimbe.auth.controller;

import com.codehows.taelimbe.auth.dto.LoginRequest;
import com.codehows.taelimbe.auth.dto.LoginResponse;
import com.codehows.taelimbe.auth.security.UserDetailsAdapter;
import com.codehows.taelimbe.auth.service.JwtService;
import com.codehows.taelimbe.user.constant.Role;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class LoginController {

    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getLoginId(), request.getPassword())
        );

        String roleName = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .findFirst()
                .orElse("USER");

        Role role = Role.valueOf(roleName);

        Long userId = null;
        Long storeId = null;

        Object principal = authentication.getPrincipal();
        if (principal instanceof UserDetailsAdapter adapter) {
            userId = adapter.getUser().getId();
            if (adapter.getUser().getStore() != null) {
                storeId = adapter.getUser().getStore().getStoreId();
            }
        }

        String jwtToken = jwtService.generateToken(
                authentication.getName(), userId, role.name(), storeId
        );

        LoginResponse response = LoginResponse.builder()
                .jwtToken(jwtToken)
                .roleLevel(role.getLevel())
                .storeId(storeId)
                .userId(userId)
                .build();

        return ResponseEntity.ok(response);
    }
}
