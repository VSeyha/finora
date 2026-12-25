package com.finora.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

    List<Transaction> findByTransferIdAndUserIdAndDeletedAtIsNull(UUID transferId, UUID userId);

    Optional<Transaction> findBySavingsContributionIdAndUserIdAndDeletedAtIsNull(UUID savingsContributionId, UUID userId);

    @Query("""
            SELECT t.categoryId, COALESCE(SUM(t.baseAmount), 0)
            FROM Transaction t
            WHERE t.userId = :userId
              AND t.deletedAt IS NULL
              AND t.type = com.finora.transaction.TransactionType.EXPENSE
              AND t.transactionDate >= :startDate
              AND t.transactionDate <= :endDate
            GROUP BY t.categoryId
            """)
    List<Object[]> sumExpensesByCategoryInPeriod(UUID userId, LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT COALESCE(SUM(t.baseAmount), 0)
            FROM Transaction t
            WHERE t.userId = :userId
              AND t.deletedAt IS NULL
              AND t.type = com.finora.transaction.TransactionType.EXPENSE
              AND t.transactionDate >= :startDate
              AND t.transactionDate <= :endDate
            """)
    BigDecimal sumTotalExpensesInPeriod(UUID userId, LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT t.type, COALESCE(SUM(t.baseAmount), 0)
            FROM Transaction t
            WHERE t.userId = :userId
              AND t.deletedAt IS NULL
              AND t.type IN (com.finora.transaction.TransactionType.INCOME, com.finora.transaction.TransactionType.EXPENSE)
              AND t.transactionDate >= :startDate
              AND t.transactionDate <= :endDate
            GROUP BY t.type
            """)
    List<Object[]> sumIncomeAndExpenseInPeriod(UUID userId, LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT YEAR(t.transactionDate),
                   MONTH(t.transactionDate),
                   t.type,
                   COALESCE(SUM(t.baseAmount), 0)
            FROM Transaction t
            WHERE t.userId = :userId
              AND t.deletedAt IS NULL
              AND t.type IN (com.finora.transaction.TransactionType.INCOME, com.finora.transaction.TransactionType.EXPENSE)
              AND t.transactionDate >= :startDate
              AND t.transactionDate <= :endDate
            GROUP BY YEAR(t.transactionDate),
                     MONTH(t.transactionDate),
                     t.type
            """)
    List<Object[]> sumMonthlyIncomeAndExpenseInPeriod(UUID userId, LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT t.categoryId, COALESCE(SUM(t.baseAmount), 0), COUNT(t.id)
            FROM Transaction t
            WHERE t.userId = :userId
              AND t.deletedAt IS NULL
              AND t.type = :type
              AND t.transactionDate >= :startDate
              AND t.transactionDate <= :endDate
            GROUP BY t.categoryId
            ORDER BY COALESCE(SUM(t.baseAmount), 0) DESC
            """)
    List<Object[]> sumByCategoryAndTypeInPeriod(UUID userId, TransactionType type, LocalDate startDate, LocalDate endDate);

    List<Transaction> findByUserIdAndDeletedAtIsNullAndTransactionDateBetweenOrderByTransactionDateAscCreatedAtAsc(
            UUID userId, LocalDate startDate, LocalDate endDate
    );

    List<Transaction> findByUserIdAndDeletedAtIsNullOrderByTransactionDateDescCreatedAtDesc(UUID userId);
}
