package com.finora.savings;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/savings-goals")
public class SavingsController {

    private final SavingsService savingsService;

    public SavingsController(SavingsService savingsService) {
        this.savingsService = savingsService;
    }

    @GetMapping
    public List<SavingsDtos.GoalResponse> listGoals(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return savingsService.listGoals(currentUser.id());
    }

    @PostMapping
    public ResponseEntity<SavingsDtos.GoalResponse> createGoal(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody SavingsDtos.CreateGoalRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsService.createGoal(currentUser.id(), request));
    }

    @GetMapping("/{id}")
    public SavingsDtos.GoalResponse getGoal(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return savingsService.getGoal(currentUser.id(), id);
    }

    @PatchMapping("/{id}")
    public SavingsDtos.GoalResponse updateGoal(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody SavingsDtos.UpdateGoalRequest request
    ) {
        return savingsService.updateGoal(currentUser.id(), id, request);
    }

    @PostMapping("/{id}/contributions")
    public ResponseEntity<SavingsDtos.GoalResponse> addContribution(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody SavingsDtos.AddContributionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsService.addContribution(currentUser.id(), id, request));
    }

    @DeleteMapping("/{id}/contributions/{contributionId}")
    public SavingsDtos.GoalResponse deleteContribution(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @PathVariable UUID contributionId
    ) {
        return savingsService.deleteContribution(currentUser.id(), id, contributionId);
    }
}
