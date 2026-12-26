package com.finora.group;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class GroupDtos {

    private GroupDtos() {}

    // --- Requests ---

    public record CreateGroupRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 1000) String description,
            @NotBlank @Size(min = 3, max = 3) String currencyCode,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public record UpdateGroupRequest(
            @Size(min = 1, max = 150) String name,
            @Size(max = 1000) String description,
            @Size(min = 3, max = 3) String currencyCode,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public record InviteMemberRequest(
            @NotBlank(message = "Username is required")
            @Size(min = 2, max = 255, message = "Username must be between 2 and 255 characters")
            String email,
            GroupEnums.GroupRole role
    ) {}

    public record AddGuestRequest(
            @NotBlank @Size(max = 150) String displayName,
            @Size(max = 255, message = "Username must be at most 255 characters") String email,
            @Size(max = 50) String phone,
            @Size(max = 500) String notes
    ) {}

    public record UpdateMemberRoleRequest(
            @NotNull GroupEnums.GroupRole role
    ) {}

    public record SplitAllocationRequest(
            @NotNull UUID memberId,
            @DecimalMin(value = "0.0", inclusive = true) BigDecimal amount,
            @DecimalMin(value = "0.0", inclusive = true) @DecimalMax(value = "100.0") BigDecimal percentage
    ) {}

    public record CreateExpenseRequest(
            @NotNull UUID paidByMemberId,
            @NotBlank @Size(max = 255) String description,
            @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
            @NotNull GroupEnums.SplitType splitType,
            @NotNull LocalDate expenseDate,
            @Size(max = 80) String categoryName,
            @Size(max = 1000) String notes,
            @NotEmpty @Valid List<SplitAllocationRequest> splits
    ) {}

    public record CancelReasonRequest(
            @Size(max = 300) String reason
    ) {}

    public record CreateSettlementRequest(
            @NotNull UUID fromMemberId,
            @NotNull UUID toMemberId,
            @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
            @NotNull LocalDate paymentDate,
            GroupEnums.PaymentMethod paymentMethod,
            @Size(max = 100) String referenceNumber,
            @Size(max = 500) String notes
    ) {}

    // --- Responses ---

    public record GroupListItem(
            UUID id,
            String name,
            String description,
            String currencyCode,
            String currencySymbol,
            LocalDate startDate,
            LocalDate endDate,
            GroupEnums.GroupStatus status,
            GroupEnums.GroupRole myRole,
            int activeMemberCount,
            int guestCount,
            int expenseCount,
            String totalExpenses,
            String myNetBalance,
            Instant createdAt
    ) {}

    public record MemberResponse(
            UUID id,
            UUID userId,
            GroupEnums.MemberType memberType,
            String displayName,
            String email,
            String phone,
            String notes,
            GroupEnums.GroupRole role,
            GroupEnums.MemberStatus status,
            Instant joinedAt,
            Instant claimedAt
    ) {}

    public record InvitationResponse(
            UUID id,
            UUID groupId,
            String groupName,
            String groupCurrencyCode,
            String email,
            GroupEnums.GroupRole role,
            GroupEnums.InvitationStatus status,
            Instant expiresAt,
            Instant createdAt
    ) {}

    public record ClaimableGuestResponse(
            UUID memberId,
            UUID groupId,
            String groupName,
            String groupCurrencyCode,
            String displayName,
            String email
    ) {}

    public record ExpenseSplitResponse(
            UUID memberId,
            String memberName,
            GroupEnums.MemberType memberType,
            String shareAmount,
            String percentage
    ) {}

    public record ExpenseResponse(
            UUID id,
            UUID groupId,
            UUID paidByMemberId,
            String paidByName,
            String description,
            String amount,
            String currencyCode,
            String currencySymbol,
            GroupEnums.SplitType splitType,
            LocalDate expenseDate,
            String categoryName,
            String notes,
            GroupEnums.ExpenseStatus status,
            UUID createdBy,
            Instant createdAt,
            List<ExpenseSplitResponse> splits
    ) {}

    public record MemberBalanceResponse(
            UUID memberId,
            UUID userId,
            String displayName,
            GroupEnums.MemberType memberType,
            GroupEnums.GroupRole role,
            GroupEnums.MemberStatus status,
            String totalPaid,
            String totalShare,
            String confirmedSent,
            String confirmedReceived,
            String netBalance
    ) {}

    public record SettlementSuggestionResponse(
            UUID fromMemberId,
            String fromMemberName,
            UUID toMemberId,
            String toMemberName,
            String amount,
            String currencySymbol
    ) {}

    public record SettlementResponse(
            UUID id,
            UUID groupId,
            UUID fromMemberId,
            String fromMemberName,
            UUID toMemberId,
            String toMemberName,
            boolean toMemberIsGuest,
            String amount,
            String currencyCode,
            String currencySymbol,
            LocalDate paymentDate,
            GroupEnums.PaymentMethod paymentMethod,
            String referenceNumber,
            String notes,
            GroupEnums.SettlementStatus status,
            UUID recordedByUserId,
            UUID confirmedByUserId,
            Instant confirmedAt,
            boolean canConfirm,
            boolean canReject,
            boolean canCancel,
            Instant createdAt
    ) {}

    public record GroupDetailResponse(
            UUID id,
            String name,
            String description,
            String currencyCode,
            String currencySymbol,
            LocalDate startDate,
            LocalDate endDate,
            GroupEnums.GroupStatus status,
            GroupEnums.GroupRole myRole,
            UUID myMemberId,
            String shareToken,
            int activeMemberCount,
            int guestCount,
            int expenseCount,
            String totalExpenses,
            String totalOutstandingDebt,
            List<MemberResponse> members,
            List<InvitationResponse> invitations,
            List<MemberBalanceResponse> balances,
            List<SettlementSuggestionResponse> suggestions,
            List<ExpenseResponse> expenses,
            List<SettlementResponse> settlements
    ) {}

    public record PersonalGroupSummaryResponse(
            String baseCurrencyCode,
            String baseCurrencySymbol,
            int activeGroupsCount,
            int pendingInvitationsCount,
            int pendingConfirmationsCount,
            String totalReceivableInBase,
            String totalPayableInBase,
            String netGroupPositionInBase
    ) {}

    // Privacy-safe public read-only view (zero emails, phones, or internal user IDs)
    public record PublicMemberBalance(
            String displayName,
            GroupEnums.MemberType memberType,
            String totalPaid,
            String totalShare,
            String confirmedSent,
            String confirmedReceived,
            String netBalance
    ) {}

    public record PublicSuggestion(
            String fromMemberName,
            String toMemberName,
            String amount,
            String currencySymbol
    ) {}

    public record PublicExpenseSplit(
            String memberName,
            GroupEnums.MemberType memberType,
            String shareAmount,
            String percentage
    ) {}

    public record PublicExpense(
            String description,
            String paidByName,
            String amount,
            String currencySymbol,
            GroupEnums.SplitType splitType,
            LocalDate expenseDate,
            String categoryName,
            String notes,
            GroupEnums.ExpenseStatus status,
            List<PublicExpenseSplit> splits
    ) {}

    public record PublicSettlement(
            String fromMemberName,
            String toMemberName,
            String amount,
            String currencySymbol,
            LocalDate paymentDate,
            GroupEnums.PaymentMethod paymentMethod,
            GroupEnums.SettlementStatus status
    ) {}

    public record PublicGroupShareResponse(
            String name,
            String description,
            String currencyCode,
            String currencySymbol,
            LocalDate startDate,
            LocalDate endDate,
            GroupEnums.GroupStatus status,
            int activeMemberCount,
            int guestCount,
            int expenseCount,
            String totalExpenses,
            String totalOutstandingDebt,
            List<PublicMemberBalance> balances,
            List<PublicSuggestion> suggestions,
            List<PublicExpense> expenses,
            List<PublicSettlement> settlements
    ) {}
}
