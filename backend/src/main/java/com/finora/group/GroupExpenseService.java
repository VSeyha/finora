package com.finora.group;

import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class GroupExpenseService {

    private final GroupService groupService;
    private final GroupMemberRepository memberRepository;
    private final GroupExpenseRepository expenseRepository;
    private final GroupExpenseSplitRepository splitRepository;
    private final GroupExpenseAuditRepository expenseAuditRepository;
    private final CurrencyRepository currencyRepository;

    public GroupExpenseService(
            GroupService groupService,
            GroupMemberRepository memberRepository,
            GroupExpenseRepository expenseRepository,
            GroupExpenseSplitRepository splitRepository,
            GroupExpenseAuditRepository expenseAuditRepository,
            CurrencyRepository currencyRepository
    ) {
        this.groupService = groupService;
        this.memberRepository = memberRepository;
        this.expenseRepository = expenseRepository;
        this.splitRepository = splitRepository;
        this.expenseAuditRepository = expenseAuditRepository;
        this.currencyRepository = currencyRepository;
    }

    @Transactional
    public GroupDtos.GroupDetailResponse createExpense(UUID actorUserId, UUID groupId, GroupDtos.CreateExpenseRequest req) {
        groupService.requireActiveMember(actorUserId, groupId);
        ExpenseGroup group = groupService.requireActiveGroup(groupId);

        int digits = currencyDigits(group.getCurrencyCode());
        validatePayerAndParticipants(groupId, req.paidByMemberId(), req.splits());

        List<GroupSplitCalculator.SplitInput> inputs = req.splits().stream()
                .map(s -> new GroupSplitCalculator.SplitInput(s.memberId(), s.amount(), s.percentage()))
                .toList();
        List<GroupSplitCalculator.ComputedSplit> computed =
                GroupSplitCalculator.computeSplits(req.splitType(), req.amount(), digits, inputs);

        BigDecimal scaledAmount = MoneyMath.scaleForStorage(MoneyMath.scaleForCurrency(req.amount(), digits));

        GroupExpense expense = new GroupExpense();
        expense.setGroupId(groupId);
        expense.setPaidByMemberId(req.paidByMemberId());
        expense.setDescription(req.description().trim());
        expense.setAmount(scaledAmount);
        expense.setCurrencyCode(group.getCurrencyCode());
        expense.setSplitType(req.splitType());
        expense.setExpenseDate(req.expenseDate());
        expense.setCategoryName(req.categoryName() != null && !req.categoryName().isBlank() ? req.categoryName().trim() : null);
        expense.setNotes(req.notes() != null && !req.notes().isBlank() ? req.notes().trim() : null);
        expense.setStatus(GroupEnums.ExpenseStatus.POSTED);
        expense.setCreatedBy(actorUserId);
        expense = expenseRepository.save(expense);

        saveSplits(groupId, expense.getId(), computed);
        recordAudit(expense.getId(), "CREATED", null, snapshotExpense(expense, computed), actorUserId, null);

        return groupService.getGroupDetail(actorUserId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse updateExpense(
            UUID actorUserId,
            UUID groupId,
            UUID expenseId,
            GroupDtos.CreateExpenseRequest req
    ) {
        GroupMember actor = groupService.requireActiveMember(actorUserId, groupId);
        ExpenseGroup group = groupService.requireActiveGroup(groupId);

        GroupExpense expense = expenseRepository.findByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> FinoraException.notFound("expense-not-found", "Group expense not found."));
        if (expense.getStatus() == GroupEnums.ExpenseStatus.CANCELLED) {
            throw FinoraException.conflict("expense-cancelled", "Cancelled expenses cannot be edited.");
        }
        enforceExpenseEditPermission(actor, expense, actorUserId);

        int digits = currencyDigits(group.getCurrencyCode());
        validatePayerAndParticipants(groupId, req.paidByMemberId(), req.splits());

        List<GroupSplitCalculator.SplitInput> inputs = req.splits().stream()
                .map(s -> new GroupSplitCalculator.SplitInput(s.memberId(), s.amount(), s.percentage()))
                .toList();
        List<GroupSplitCalculator.ComputedSplit> computed =
                GroupSplitCalculator.computeSplits(req.splitType(), req.amount(), digits, inputs);

        Map<String, Object> before = snapshotExpense(expense, List.of());

        BigDecimal scaledAmount = MoneyMath.scaleForStorage(MoneyMath.scaleForCurrency(req.amount(), digits));
        expense.setPaidByMemberId(req.paidByMemberId());
        expense.setDescription(req.description().trim());
        expense.setAmount(scaledAmount);
        expense.setSplitType(req.splitType());
        expense.setExpenseDate(req.expenseDate());
        expense.setCategoryName(req.categoryName() != null && !req.categoryName().isBlank() ? req.categoryName().trim() : null);
        expense.setNotes(req.notes() != null && !req.notes().isBlank() ? req.notes().trim() : null);
        expense = expenseRepository.save(expense);

        splitRepository.deleteByExpenseId(expenseId);
        splitRepository.flush();
        saveSplits(groupId, expenseId, computed);

        recordAudit(expenseId, "UPDATED", before, snapshotExpense(expense, computed), actorUserId, null);
        return groupService.getGroupDetail(actorUserId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse cancelExpense(UUID actorUserId, UUID groupId, UUID expenseId, String reason) {
        GroupMember actor = groupService.requireActiveMember(actorUserId, groupId);
        groupService.requireActiveGroup(groupId);

        GroupExpense expense = expenseRepository.findByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> FinoraException.notFound("expense-not-found", "Group expense not found."));
        enforceExpenseEditPermission(actor, expense, actorUserId);

        if (expense.getStatus() == GroupEnums.ExpenseStatus.CANCELLED) {
            return groupService.getGroupDetail(actorUserId, groupId);
        }

        Map<String, Object> before = snapshotExpense(expense, List.of());
        expense.setStatus(GroupEnums.ExpenseStatus.CANCELLED);
        expense.setCancelledAt(Instant.now());
        expenseRepository.save(expense);

        recordAudit(expenseId, "CANCELLED", before, Map.of("status", "CANCELLED"), actorUserId, reason);
        return groupService.getGroupDetail(actorUserId, groupId);
    }

    private void enforceExpenseEditPermission(GroupMember actor, GroupExpense expense, UUID actorUserId) {
        boolean isOwnerOrAdmin = actor.getRole() == GroupEnums.GroupRole.OWNER || actor.getRole() == GroupEnums.GroupRole.ADMIN;
        if (!isOwnerOrAdmin && !actorUserId.equals(expense.getCreatedBy())) {
            throw FinoraException.forbidden("expense-edit-forbidden", "Members can only edit or cancel expenses they created.");
        }
    }

    private void validatePayerAndParticipants(UUID groupId, UUID paidByMemberId, List<GroupDtos.SplitAllocationRequest> splits) {
        GroupMember payer = memberRepository.findByIdAndGroupId(paidByMemberId, groupId)
                .filter(m -> m.getStatus() == GroupEnums.MemberStatus.ACTIVE)
                .orElseThrow(() -> FinoraException.badRequest("invalid-payer", "Payer must be an active member or guest of this group."));

        List<GroupMember> activeMembers = memberRepository.findByGroupIdAndStatusOrderByCreatedAtAsc(groupId, GroupEnums.MemberStatus.ACTIVE);
        Set<UUID> activeIds = new HashSet<>();
        for (GroupMember m : activeMembers) {
            activeIds.add(m.getId());
        }
        if (!activeIds.contains(payer.getId())) {
            throw FinoraException.badRequest("invalid-payer", "Payer is not active in this group.");
        }
        for (GroupDtos.SplitAllocationRequest sp : splits) {
            if (!activeIds.contains(sp.memberId())) {
                throw FinoraException.badRequest("invalid-participant", "All participants must be active members or guests of this group.");
            }
        }
    }

    private void saveSplits(UUID groupId, UUID expenseId, List<GroupSplitCalculator.ComputedSplit> computed) {
        List<GroupExpenseSplit> entities = new ArrayList<>(computed.size());
        for (GroupSplitCalculator.ComputedSplit cs : computed) {
            GroupExpenseSplit sp = new GroupExpenseSplit();
            sp.setGroupId(groupId);
            sp.setExpenseId(expenseId);
            sp.setMemberId(cs.memberId());
            sp.setShareAmount(cs.shareAmount());
            sp.setPercentage(cs.percentage());
            entities.add(sp);
        }
        splitRepository.saveAll(entities);
    }

    private void recordAudit(
            UUID expenseId,
            String action,
            Map<String, Object> before,
            Map<String, Object> after,
            UUID actorUserId,
            String reason
    ) {
        GroupExpenseAudit audit = new GroupExpenseAudit();
        audit.setExpenseId(expenseId);
        audit.setAction(action);
        audit.setPreviousData(before);
        audit.setNewData(after);
        audit.setActionByUserId(actorUserId);
        audit.setReason(reason);
        expenseAuditRepository.save(audit);
    }

    private Map<String, Object> snapshotExpense(GroupExpense e, List<GroupSplitCalculator.ComputedSplit> splits) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("description", e.getDescription());
        map.put("amount", e.getAmount().toPlainString());
        map.put("paidByMemberId", e.getPaidByMemberId().toString());
        map.put("splitType", e.getSplitType().name());
        map.put("expenseDate", e.getExpenseDate().toString());
        map.put("status", e.getStatus().name());
        if (!splits.isEmpty()) {
            map.put("splitCount", splits.size());
        }
        return map;
    }

    private int currencyDigits(String currencyCode) {
        Currency c = currencyRepository.findById(currencyCode).orElse(null);
        return c != null ? c.getMinorUnitDigits() : 2;
    }
}
