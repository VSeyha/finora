package com.finora.group;

import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class GroupSettlementService {

    private final GroupService groupService;
    private final GroupMemberRepository memberRepository;
    private final GroupSettlementRepository settlementRepository;
    private final GroupSettlementAuditRepository settlementAuditRepository;
    private final CurrencyRepository currencyRepository;

    public GroupSettlementService(
            GroupService groupService,
            GroupMemberRepository memberRepository,
            GroupSettlementRepository settlementRepository,
            GroupSettlementAuditRepository settlementAuditRepository,
            CurrencyRepository currencyRepository
    ) {
        this.groupService = groupService;
        this.memberRepository = memberRepository;
        this.settlementRepository = settlementRepository;
        this.settlementAuditRepository = settlementAuditRepository;
        this.currencyRepository = currencyRepository;
    }

    @Transactional
    public GroupDtos.GroupDetailResponse recordSettlement(
            UUID actorUserId,
            UUID groupId,
            GroupDtos.CreateSettlementRequest req
    ) {
        groupService.requireActiveMember(actorUserId, groupId);
        ExpenseGroup group = groupService.requireActiveGroup(groupId);

        if (req.fromMemberId().equals(req.toMemberId())) {
            throw FinoraException.badRequest("same-settlement-member", "Sender and receiver must be different members.");
        }
        memberRepository.findByIdAndGroupId(req.fromMemberId(), groupId)
                .orElseThrow(() -> FinoraException.badRequest("invalid-sender", "Sender must belong to this group."));
        memberRepository.findByIdAndGroupId(req.toMemberId(), groupId)
                .orElseThrow(() -> FinoraException.badRequest("invalid-receiver", "Receiver must belong to this group."));

        if (req.amount() == null || req.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw FinoraException.badRequest("invalid-settlement-amount", "Settlement amount must be greater than zero.");
        }

        Currency currency = currencyRepository.findById(group.getCurrencyCode()).orElse(null);
        int digits = currency != null ? currency.getMinorUnitDigits() : 2;
        BigDecimal scaledAmount = MoneyMath.scaleForStorage(MoneyMath.scaleForCurrency(req.amount(), digits));

        GroupSettlement settlement = new GroupSettlement();
        settlement.setGroupId(groupId);
        settlement.setFromMemberId(req.fromMemberId());
        settlement.setToMemberId(req.toMemberId());
        settlement.setAmount(scaledAmount);
        settlement.setCurrencyCode(group.getCurrencyCode());
        settlement.setPaymentDate(req.paymentDate());
        settlement.setPaymentMethod(req.paymentMethod() != null ? req.paymentMethod() : GroupEnums.PaymentMethod.CASH);
        settlement.setReferenceNumber(req.referenceNumber() != null && !req.referenceNumber().isBlank() ? req.referenceNumber().trim() : null);
        settlement.setNotes(req.notes() != null && !req.notes().isBlank() ? req.notes().trim() : null);
        settlement.setStatus(GroupEnums.SettlementStatus.PENDING_CONFIRMATION);
        settlement.setRecordedByUserId(actorUserId);
        settlement = settlementRepository.save(settlement);

        recordAudit(settlement.getId(), null, settlement.getStatus().name(), actorUserId, "Recorded repayment");
        return groupService.getGroupDetail(actorUserId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse confirmSettlement(UUID actorUserId, UUID groupId, UUID settlementId) {
        GroupMember actor = groupService.requireActiveMember(actorUserId, groupId);
        GroupSettlement settlement = settlementRepository.findByIdAndGroupId(settlementId, groupId)
                .orElseThrow(() -> FinoraException.notFound("settlement-not-found", "Settlement record not found."));

        // BR-GRP-20: Must not be confirmed twice or from a non-pending status
        if (settlement.getStatus() != GroupEnums.SettlementStatus.PENDING_CONFIRMATION) {
            throw FinoraException.conflict("settlement-not-pending", "Only pending settlements can be confirmed.");
        }

        GroupMember receiver = memberRepository.findByIdAndGroupId(settlement.getToMemberId(), groupId)
                .orElseThrow(() -> FinoraException.notFound("member-not-found", "Receiving member not found."));

        boolean isReceiver = receiver.getUserId() != null && receiver.getUserId().equals(actorUserId);
        boolean isGuestHandledByAdmin = receiver.getMemberType() == GroupEnums.MemberType.GUEST
                && (actor.getRole() == GroupEnums.GroupRole.OWNER || actor.getRole() == GroupEnums.GroupRole.ADMIN);

        if (!isReceiver && !isGuestHandledByAdmin) {
            throw FinoraException.forbidden(
                    "settlement-confirm-forbidden",
                    "Only the receiving member (or a group admin for a guest receiver) can confirm this repayment."
            );
        }

        String previous = settlement.getStatus().name();
        settlement.setStatus(GroupEnums.SettlementStatus.CONFIRMED);
        settlement.setConfirmedByUserId(actorUserId);
        settlement.setConfirmedAt(Instant.now());
        settlementRepository.save(settlement);

        recordAudit(settlementId, previous, GroupEnums.SettlementStatus.CONFIRMED.name(), actorUserId, null);
        return groupService.getGroupDetail(actorUserId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse rejectSettlement(UUID actorUserId, UUID groupId, UUID settlementId, String reason) {
        GroupMember actor = groupService.requireActiveMember(actorUserId, groupId);
        GroupSettlement settlement = settlementRepository.findByIdAndGroupId(settlementId, groupId)
                .orElseThrow(() -> FinoraException.notFound("settlement-not-found", "Settlement record not found."));

        if (settlement.getStatus() != GroupEnums.SettlementStatus.PENDING_CONFIRMATION) {
            throw FinoraException.conflict("settlement-not-pending", "Only pending settlements can be rejected.");
        }

        GroupMember receiver = memberRepository.findByIdAndGroupId(settlement.getToMemberId(), groupId)
                .orElseThrow(() -> FinoraException.notFound("member-not-found", "Receiving member not found."));

        boolean isReceiver = receiver.getUserId() != null && receiver.getUserId().equals(actorUserId);
        boolean isGuestHandledByAdmin = receiver.getMemberType() == GroupEnums.MemberType.GUEST
                && (actor.getRole() == GroupEnums.GroupRole.OWNER || actor.getRole() == GroupEnums.GroupRole.ADMIN);

        if (!isReceiver && !isGuestHandledByAdmin) {
            throw FinoraException.forbidden("settlement-reject-forbidden", "Only the receiving member (or a group admin for a guest) can reject this repayment.");
        }

        String previous = settlement.getStatus().name();
        settlement.setStatus(GroupEnums.SettlementStatus.REJECTED);
        settlementRepository.save(settlement);

        recordAudit(settlementId, previous, GroupEnums.SettlementStatus.REJECTED.name(), actorUserId, reason);
        return groupService.getGroupDetail(actorUserId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse cancelSettlement(UUID actorUserId, UUID groupId, UUID settlementId, String reason) {
        GroupMember actor = groupService.requireActiveMember(actorUserId, groupId);
        GroupSettlement settlement = settlementRepository.findByIdAndGroupId(settlementId, groupId)
                .orElseThrow(() -> FinoraException.notFound("settlement-not-found", "Settlement record not found."));

        if (settlement.getStatus() != GroupEnums.SettlementStatus.PENDING_CONFIRMATION) {
            throw FinoraException.conflict("settlement-not-pending", "Only pending settlements can be cancelled.");
        }

        boolean isAdmin = actor.getRole() == GroupEnums.GroupRole.OWNER || actor.getRole() == GroupEnums.GroupRole.ADMIN;
        if (!isAdmin && !actorUserId.equals(settlement.getRecordedByUserId())) {
            throw FinoraException.forbidden("settlement-cancel-forbidden", "Only the member who recorded this settlement or a group admin can cancel it.");
        }

        String previous = settlement.getStatus().name();
        settlement.setStatus(GroupEnums.SettlementStatus.CANCELLED);
        settlementRepository.save(settlement);

        recordAudit(settlementId, previous, GroupEnums.SettlementStatus.CANCELLED.name(), actorUserId, reason);
        return groupService.getGroupDetail(actorUserId, groupId);
    }

    private void recordAudit(UUID settlementId, String previous, String next, UUID actorUserId, String reason) {
        GroupSettlementAudit audit = new GroupSettlementAudit();
        audit.setSettlementId(settlementId);
        audit.setPreviousStatus(previous);
        audit.setNewStatus(next);
        audit.setActionByUserId(actorUserId);
        audit.setReason(reason);
        settlementAuditRepository.save(audit);
    }
}
