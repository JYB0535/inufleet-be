package com.codehows.taelimbe.user.controller;

import com.codehows.taelimbe.user.dto.UserCreateRequest;
import com.codehows.taelimbe.user.dto.UserResponse;
import com.codehows.taelimbe.user.dto.UserUpdateRequest;
import com.codehows.taelimbe.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping
    public ResponseEntity<UserResponse> signup(@RequestBody @Valid UserCreateRequest request) {
        UserResponse response = userService.createUserAndReturn(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/check-login")
    public ResponseEntity<?> checkLoginId(@RequestParam("loginId") String loginId) {
        boolean exists = userService.isLoginIdTaken(loginId);
        return ResponseEntity.ok().body(Map.of("exists", exists));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long userId,
            @RequestBody @Valid UserUpdateRequest request) {
        UserResponse response = userService.updateUser(userId, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long userId) {
        userService.deleteUser(userId);
        return ResponseEntity.noContent().build();
    }
}
