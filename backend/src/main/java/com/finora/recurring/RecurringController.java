package com.finora.recurring;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/recurring-rules")
public class RecurringController {

    private final RecurringService recurringService;

    public RecurringController(RecurringService recurringService) {
        this.recurringService = recurringService;
    }

    @GetMapping
    public List<RecurringDtos.RecurringRuleResponse> listRules(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) RecurringRuleStatus status
    ) {
        return recurringService.listRules(currentUser.id(), status);
    }

    @PostMapping
    public ResponseEntity<RecurringDtos.RecurringRuleResponse> createRule(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody RecurringDtos.CreateRecurringRuleRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recurringService.createRule(currentUser.id(), request));
    }

    @PatchMapping("/{id}")
    public RecurringDtos.RecurringRuleResponse updateRule(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody RecurringDtos.UpdateRecurringRuleRequest request
    ) {
        return recurringService.updateRule(currentUser.id(), id, request);
    }

    @PostMapping("/{id}/pause")
    public RecurringDtos.RecurringRuleResponse pauseRule(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return recurringService.pauseRule(currentUser.id(), id);
    }

    @PostMapping("/{id}/resume")
    public RecurringDtos.RecurringRuleResponse resumeRule(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return recurringService.resumeRule(currentUser.id(), id);
    }

    @GetMapping("/{id}/executions")
    public List<RecurringDtos.RecurringExecutionResponse> listExecutions(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return recurringService.listExecutions(currentUser.id(), id);
    }

    @PostMapping("/{id}/run-now")
    public RecurringDtos.RecurringExecutionResponse runNow(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return recurringService.runNow(currentUser.id(), id);
    }

    @PostMapping("/{id}/executions/{executionId}/retry")
    public RecurringDtos.RecurringExecutionResponse retryExecution(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @PathVariable UUID executionId
    ) {
        return recurringService.retryExecution(currentUser.id(), id, executionId);
    }
}
