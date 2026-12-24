package com.finora.account;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AccountDtos {

    private AccountDtos() {}

    public record CreateAccountRequest(
            @NotBlank(message = "Account name is required")
            @Size(min = 1, max = 100, message = "Account name must be between 1 and 100 characters")
            String name,

            @NotNull(message = "Account type is required")
            AccountType type,

            @NotBlank(message = "Currency code is required")
            @Size(min = 3, max = 3, message = "Currency code must be a 3-letter ISO 4217 code")
            String currencyCode,

            @NotNull(message = "Opening balance is required")
            @DecimalMin(value = "0.00", message = "Opening balance must be zero or positive")
            BigDecimal openingBalance,

            Boolean allowOverdraft,

            @DecimalMin(value = "0.00", message = "Credit limit must be zero or positive")
            BigDecimal creditLimit
    ) {}

    public record UpdateAccountRequest(
            @Size(min = 1, max = 100, message = "Account name must be between 1 and 100 characters")
            String name,

            @Size(min = 3, max = 3, message = "Currency code must be a 3-letter ISO 4217 code")
            String currencyCode,

            Boolean allowOverdraft,

            @DecimalMin(value = "0.00", message = "Credit limit must be zero or positive")
            BigDecimal creditLimit
    ) {}

    public record AccountResponse(
            UUID id,
            String name,
            AccountType type,
            boolean liability,
            String currencyCode,
            String currencySymbol,
            String openingBalance,
            String currentBalance,
            String baseCurrencyCode,
            String currentBalanceInBase,
            boolean allowOverdraft,
            String creditLimit,
            boolean archived,
            Instant archivedAt,
            Instant createdAt
    ) {}

    public record AccountsOverviewResponse(
            String baseCurrencyCode,
            String baseCurrencySymbol,
            String totalAssets,
            String totalLiabilities,
            String netWorth,
            List<AccountResponse> accounts
    ) {}
}
