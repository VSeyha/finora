package com.finora.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ExpenseGroupRepository extends JpaRepository<ExpenseGroup, UUID> {
    List<ExpenseGroup> findByIdInOrderByCreatedAtDesc(Collection<UUID> ids);
    Optional<ExpenseGroup> findByShareToken(String shareToken);
}

interface GroupMemberRepository extends JpaRepository<GroupMember, UUID> {
    List<GroupMember> findByGroupIdOrderByCreatedAtAsc(UUID groupId);
    List<GroupMember> findByGroupIdInOrderByCreatedAtAsc(Collection<UUID> groupIds);
    List<GroupMember> findByGroupIdAndStatusOrderByCreatedAtAsc(UUID groupId, GroupEnums.MemberStatus status);
    Optional<GroupMember> findByGroupIdAndUserIdAndStatusNot(UUID groupId, UUID userId, GroupEnums.MemberStatus status);
    Optional<GroupMember> findByIdAndGroupId(UUID id, UUID groupId);
    List<GroupMember> findByUserIdAndStatus(UUID userId, GroupEnums.MemberStatus status);
    List<GroupMember> findByMemberTypeAndEmailIgnoreCaseAndStatus(
            GroupEnums.MemberType memberType, String email, GroupEnums.MemberStatus status
    );
    boolean existsByGroupIdAndEmailIgnoreCaseAndMemberTypeAndStatusNot(
            UUID groupId, String email, GroupEnums.MemberType memberType, GroupEnums.MemberStatus status
    );
}

interface GroupInvitationRepository extends JpaRepository<GroupInvitation, UUID> {
    List<GroupInvitation> findByGroupIdOrderByCreatedAtDesc(UUID groupId);
    List<GroupInvitation> findByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(String email, GroupEnums.InvitationStatus status);
    Optional<GroupInvitation> findByIdAndGroupId(UUID id, UUID groupId);
    boolean existsByGroupIdAndEmailIgnoreCaseAndStatus(UUID groupId, String email, GroupEnums.InvitationStatus status);
}

interface GroupExpenseRepository extends JpaRepository<GroupExpense, UUID> {
    List<GroupExpense> findByGroupIdOrderByExpenseDateDescCreatedAtDesc(UUID groupId);
    List<GroupExpense> findByGroupIdInOrderByExpenseDateDescCreatedAtDesc(Collection<UUID> groupIds);
    List<GroupExpense> findByGroupIdAndStatusOrderByExpenseDateDescCreatedAtDesc(UUID groupId, GroupEnums.ExpenseStatus status);
    Optional<GroupExpense> findByIdAndGroupId(UUID id, UUID groupId);
    boolean existsByGroupId(UUID groupId);
    boolean existsByGroupIdAndPaidByMemberId(UUID groupId, UUID paidByMemberId);
}

interface GroupExpenseSplitRepository extends JpaRepository<GroupExpenseSplit, UUID> {
    List<GroupExpenseSplit> findByExpenseIdIn(Collection<UUID> expenseIds);
    List<GroupExpenseSplit> findByExpenseId(UUID expenseId);
    List<GroupExpenseSplit> findByGroupId(UUID groupId);
    List<GroupExpenseSplit> findByGroupIdIn(Collection<UUID> groupIds);
    boolean existsByGroupIdAndMemberId(UUID groupId, UUID memberId);
    void deleteByExpenseId(UUID expenseId);
}

interface GroupSettlementRepository extends JpaRepository<GroupSettlement, UUID> {
    List<GroupSettlement> findByGroupIdOrderByPaymentDateDescCreatedAtDesc(UUID groupId);
    List<GroupSettlement> findByGroupIdInOrderByPaymentDateDescCreatedAtDesc(Collection<UUID> groupIds);
    List<GroupSettlement> findByGroupIdAndStatus(UUID groupId, GroupEnums.SettlementStatus status);
    Optional<GroupSettlement> findByIdAndGroupId(UUID id, UUID groupId);
    boolean existsByGroupIdAndStatus(UUID groupId, GroupEnums.SettlementStatus status);
    boolean existsByGroupIdAndFromMemberIdOrGroupIdAndToMemberId(UUID g1, UUID fromId, UUID g2, UUID toId);
}

interface GroupExpenseAuditRepository extends JpaRepository<GroupExpenseAudit, UUID> {}

interface GroupSettlementAuditRepository extends JpaRepository<GroupSettlementAudit, UUID> {}
