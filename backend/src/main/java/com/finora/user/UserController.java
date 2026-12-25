package com.finora.user;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserDtos.UserProfileResponse getProfile(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return userService.getProfile(currentUser.id());
    }

    @PatchMapping("/me")
    public UserDtos.UserProfileResponse updateProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UserDtos.UpdateProfileRequest request
    ) {
        return userService.updateProfile(currentUser.id(), request);
    }

    @PatchMapping("/me/preferences")
    public UserDtos.UserProfileResponse updatePreferences(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UserDtos.UpdatePreferencesRequest request
    ) {
        return userService.updatePreferences(currentUser.id(), request);
    }

    @PostMapping("/me/change-password")
    public ResponseEntity<java.util.Map<String, String>> changePassword(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UserDtos.ChangePasswordRequest request
    ) {
        userService.changePassword(currentUser.id(), request);
        return ResponseEntity.ok(java.util.Map.of("message", "Password updated successfully."));
    }

    @PostMapping("/me/deactivate")
    public ResponseEntity<Void> deactivate(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        userService.deactivateAccount(currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
