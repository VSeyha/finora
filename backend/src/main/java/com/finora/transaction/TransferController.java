package com.finora.transaction;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final TransactionService transactionService;

    public TransferController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    public ResponseEntity<TransactionDtos.TransferResponse> createTransfer(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody TransactionDtos.CreateTransferRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.createTransfer(currentUser.id(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransfer(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        transactionService.deleteTransfer(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
