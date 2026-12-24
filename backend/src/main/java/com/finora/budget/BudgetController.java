package com.finora.budget;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public List<BudgetDtos.BudgetResponse> listBudgets(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return budgetService.listBudgets(currentUser.id(), includeArchived);
    }

    @PostMapping
    public ResponseEntity<BudgetDtos.BudgetResponse> createBudget(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody BudgetDtos.CreateBudgetRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(budgetService.createBudget(currentUser.id(), request));
    }

    @GetMapping("/{id}")
    public BudgetDtos.BudgetResponse getBudget(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return budgetService.getBudget(currentUser.id(), id);
    }

    @PatchMapping("/{id}")
    public BudgetDtos.BudgetResponse updateBudget(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody BudgetDtos.UpdateBudgetRequest request
    ) {
        return budgetService.updateBudget(currentUser.id(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> archiveBudget(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        budgetService.archiveBudget(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
