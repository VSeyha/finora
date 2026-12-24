package com.finora.file;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {
    List<Receipt> findByTransactionIdAndUserIdOrderByCreatedAtDesc(UUID transactionId, UUID userId);
    Optional<Receipt> findByIdAndTransactionIdAndUserId(UUID id, UUID transactionId, UUID userId);
}
