package com.finora.transaction;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.finora.common.config.FlexibleLocalDateTimeDeserializer;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class TransactionDtos {

    private TransactionDtos() {}

    public record CreateTransactionRequest(
            @NotNull(message = "Transaction type is required")
            TransactionType type,

            @NotNull(message = "Account is required")
            UUID accountId,

            @NotNull(message = "Category is required")
            UUID categoryId,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.0001", message = "Amount must be greater than zero")
            BigDecimal amount,

            @NotNull(message = "Transaction date and time is required")
            @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
            LocalDateTime transactionDate,

            @Size(max = 500, message = "Description cannot exceed 500 characters")
            String description,

            @DecimalMin(value = "0.00000001", message = "Exchange rate must be greater than zero")
            BigDecimal exchangeRateToBase
    ) {}

    public record UpdateTransactionRequest(
            UUID accountId,
            UUID categoryId,

            @DecimalMin(value = "0.0001", message = "Amount must be greater than zero")
            BigDecimal amount,

            @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
            LocalDateTime transactionDate,

            @Size(max = 500, message = "Description cannot exceed 500 characters")
            String description
    ) {}

    public record CreateTransferRequest(
            @NotNull(message = "Source account is required")
            UUID sourceAccountId,

            @NotNull(message = "Destination account is required")
            UUID destinationAccountId,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.0001", message = "Amount must be greater than zero")
            BigDecimal amount,

            @DecimalMin(value = "0.00000001", message = "Exchange rate must be greater than zero")
            BigDecimal exchangeRate,

            @NotNull(message = "Transfer date and time is required")
            @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
            LocalDateTime transferDate,

            @Size(max = 500, message = "Description cannot exceed 500 characters")
            String description
    ) {}

    public record TransactionResponse(
            UUID id,
            TransactionType type,
            UUID accountId,
            String accountName,
            UUID categoryId,
            String categoryName,
            String categoryColor,
            UUID transferId,
            String amount,
            String currencyCode,
            String currencySymbol,
            String baseAmount,
            String baseCurrencyCode,
            String exchangeRateToBase,
            LocalDateTime transactionDate,
            String description,
            Instant createdAt
    ) {}

    public record TransferResponse(
            UUID id,
            UUID sourceAccountId,
            String sourceAccountName,
            UUID destinationAccountId,
            String destinationAccountName,
            String sourceAmount,
            String sourceCurrencyCode,
            String destinationAmount,
            String destinationCurrencyCode,
            String exchangeRate,
            LocalDateTime transferDate,
            String description,
            Instant createdAt
    ) {}

    public record PageResponse<T>(
            List<T> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record TransactionFilter(
            LocalDate fromDate,
            LocalDate toDate,
            UUID accountId,
            UUID categoryId,
            TransactionType type,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String q
    ) {}
}
