package com.finora.account;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    List<Account> findByUserIdAndArchivedFalseOrderByCreatedAtAsc(UUID userId);

    List<Account> findByUserIdOrderByArchivedAscCreatedAtAsc(UUID userId);

    Optional<Account> findByIdAndUserId(UUID id, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id AND a.userId = :userId")
    Optional<Account> findByIdAndUserIdForUpdate(UUID id, UUID userId);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM transactions WHERE account_id = :accountId)", nativeQuery = true)
    boolean hasAnyTransactions(UUID accountId);
}
