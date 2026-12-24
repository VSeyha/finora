package com.finora.account;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public AccountDtos.AccountsOverviewResponse listAccounts(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return accountService.listAccounts(currentUser.id(), includeArchived);
    }

    @PostMapping
    public ResponseEntity<AccountDtos.AccountResponse> createAccount(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody AccountDtos.CreateAccountRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.createAccount(currentUser.id(), request));
    }

    @GetMapping("/{id}")
    public AccountDtos.AccountResponse getAccount(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return accountService.getAccount(currentUser.id(), id);
    }

    @PatchMapping("/{id}")
    public AccountDtos.AccountResponse updateAccount(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody AccountDtos.UpdateAccountRequest request
    ) {
        return accountService.updateAccount(currentUser.id(), id, request);
    }

    @PostMapping("/{id}/archive")
    public AccountDtos.AccountResponse archiveAccount(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return accountService.archiveAccount(currentUser.id(), id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        accountService.deleteAccount(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
