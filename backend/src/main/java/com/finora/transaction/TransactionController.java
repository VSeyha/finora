package com.finora.transaction;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping
    public TransactionDtos.PageResponse<TransactionDtos.TransactionResponse> listTransactions(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var filter = new TransactionDtos.TransactionFilter(
                fromDate, toDate, accountId, categoryId, type, minAmount, maxAmount, q
        );
        return transactionService.listTransactions(currentUser.id(), filter, page, size);
    }

    @PostMapping
    public ResponseEntity<TransactionDtos.TransactionResponse> createTransaction(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody TransactionDtos.CreateTransactionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.createTransaction(currentUser.id(), request));
    }

    @GetMapping("/{id}")
    public TransactionDtos.TransactionResponse getTransaction(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return transactionService.getTransaction(currentUser.id(), id);
    }

    @PatchMapping("/{id}")
    public TransactionDtos.TransactionResponse updateTransaction(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody TransactionDtos.UpdateTransactionRequest request
    ) {
        return transactionService.updateTransaction(currentUser.id(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        transactionService.deleteTransaction(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
