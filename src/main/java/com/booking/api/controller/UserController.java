package com.booking.api.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.booking.api.auth.CurrentUser;
import com.booking.api.handler.NotFoundException;
import com.booking.api.repository.UserRepository;
import com.booking.api.user.Role;
import com.booking.api.user.User;

@RestController 
public class UserController {
    public record UserResponse(Long id, String email, String fullName, Role role) {
        static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
        }
    }

    public record ProviderResponse(Long id, String fullName) {}

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/api/users/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        Long id = CurrentUser.id(jwt);
        return userRepository.findById(id)
            .map(UserResponse::from)
            .orElseThrow(() -> NotFoundException.of("User", id));
    } 

    @GetMapping("/api/providers")
    @Transactional(readOnly = true)
    public List<ProviderResponse> providers() {
        return userRepository.findByRoleOrderByFullName(Role.PROVIDER).stream()
            .map(user -> new ProviderResponse(user.getId(), user.getFullName()))
            .toList();
    }
}
