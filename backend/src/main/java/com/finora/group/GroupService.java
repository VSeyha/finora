package com.finora.group;

import com.finora.auth.AuthService;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class GroupService {

    private final ExpenseGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupInvitationRepository invitationRepository;
    private final GroupExpenseRepository expenseRepository;
    private final GroupExpenseSplitRepository splitRepository;
    private final GroupSettlementRepository settlementRepository;
    private final CurrencyRepository currencyRepository;
    private final UserRepository userRepository;
    private final ExchangeRateService exchangeRateService;

    public GroupService(
            ExpenseGroupRepository groupRepository,
            GroupMemberRepository memberRepository,
            GroupInvitationRepository invitationRepository,
            GroupExpenseRepository expenseRepository,
            GroupExpenseSplitRepository splitRepository,
            GroupSettlementRepository settlementRepository,
            CurrencyRepository currencyRepository,
            UserRepository userRepository,
            ExchangeRateService exchangeRateService
    ) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.invitationRepository = invitationRepository;
        this.expenseRepository = expenseRepository;
        this.splitRepository = splitRepository;
        this.settlementRepository = settlementRepository;
        this.currencyRepository = currencyRepository;
        this.userRepository = userRepository;
        this.exchangeRateService = exchangeRateService;
    }

    @Transactional
    public GroupDtos.GroupDetailResponse createGroup(UUID userId, GroupDtos.CreateGroupRequest req) {
        User ownerUser = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        String code = req.currencyCode().trim().toUpperCase();
        if (!currencyRepository.existsByCodeAndActiveTrue(code)) {
            throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + code);
        }
        validateDates(req.startDate(), req.endDate());

        ExpenseGroup group = new ExpenseGroup();
        group.setName(req.name().trim());
        group.setDescription(req.description() != null && !req.description().isBlank() ? req.description().trim() : null);
        group.setCurrencyCode(code);
        group.setStartDate(req.startDate());
        group.setEndDate(req.endDate());
        group.setCreatedBy(userId);
        group.setStatus(GroupEnums.GroupStatus.ACTIVE);
        group = groupRepository.save(group);

        // FR-GRP-01: Creator automatically becomes OWNER
        GroupMember ownerMember = new GroupMember();
        ownerMember.setGroupId(group.getId());
        ownerMember.setUserId(userId);
        ownerMember.setMemberType(GroupEnums.MemberType.REGISTERED);
        ownerMember.setDisplayName(ownerUser.getFullName());
        ownerMember.setEmail(ownerUser.getEmail());
        ownerMember.setRole(GroupEnums.GroupRole.OWNER);
        ownerMember.setStatus(GroupEnums.MemberStatus.ACTIVE);
        ownerMember.setJoinedAt(Instant.now());
        memberRepository.save(ownerMember);

        return getGroupDetail(userId, group.getId());
    }

    @Transactional
    public GroupDtos.GroupDetailResponse updateGroup(UUID userId, UUID groupId, GroupDtos.UpdateGroupRequest req) {
        GroupMember actor = requireActiveMember(userId, groupId);
        requireOwnerOrAdmin(actor);

        ExpenseGroup group = requireGroup(groupId);
        if (req.name() != null && !req.name().isBlank()) {
            group.setName(req.name().trim());
        }
        if (req.description() != null) {
            group.setDescription(req.description().isBlank() ? null : req.description().trim());
        }
        LocalDate nextStart = req.startDate() != null ? req.startDate() : group.getStartDate();
        LocalDate nextEnd = req.endDate() != null ? req.endDate() : group.getEndDate();
        validateDates(nextStart, nextEnd);
        group.setStartDate(nextStart);
        group.setEndDate(nextEnd);

        if (req.currencyCode() != null && !req.currencyCode().isBlank()) {
            String nextCode = req.currencyCode().trim().toUpperCase();
            if (!nextCode.equals(group.getCurrencyCode())) {
                if (expenseRepository.existsByGroupId(groupId)) {
                    throw FinoraException.conflict("group-currency-locked", "Group currency cannot be changed after expenses exist.");
                }
                if (!currencyRepository.existsByCodeAndActiveTrue(nextCode)) {
                    throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + nextCode);
                }
                group.setCurrencyCode(nextCode);
            }
        }
        groupRepository.save(group);
        return getGroupDetail(userId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse archiveGroup(UUID userId, UUID groupId) {
        GroupMember actor = requireActiveMember(userId, groupId);
        if (actor.getRole() != GroupEnums.GroupRole.OWNER) {
            throw FinoraException.forbidden("owner-required", "Only the group owner can archive a group.");
        }
        ExpenseGroup group = requireGroup(groupId);
        if (group.getStatus() != GroupEnums.GroupStatus.ARCHIVED) {
            group.setStatus(GroupEnums.GroupStatus.ARCHIVED);
            group.setArchivedAt(Instant.now());
            groupRepository.save(group);
        }
        return getGroupDetail(userId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse unarchiveGroup(UUID userId, UUID groupId) {
        GroupMember actor = requireActiveMember(userId, groupId);
        if (actor.getRole() != GroupEnums.GroupRole.OWNER) {
            throw FinoraException.forbidden("owner-required", "Only the group owner can reopen an archived group.");
        }
        ExpenseGroup group = requireGroup(groupId);
        if (group.getStatus() == GroupEnums.GroupStatus.ARCHIVED) {
            group.setStatus(GroupEnums.GroupStatus.ACTIVE);
            group.setArchivedAt(null);
            groupRepository.save(group);
        }
        return getGroupDetail(userId, groupId);
    }

    @Transactional(readOnly = true)
    public List<GroupDtos.GroupListItem> listMyGroups(UUID userId, boolean includeArchived) {
        List<GroupMember> myMemberships = memberRepository.findByUserIdAndStatus(userId, GroupEnums.MemberStatus.ACTIVE);
        if (myMemberships.isEmpty()) {
            return List.of();
        }

        Map<UUID, GroupMember> membershipByGroup = myMemberships.stream()
                .collect(Collectors.toMap(GroupMember::getGroupId, Function.identity(), (a, b) -> a));

        List<ExpenseGroup> groups = groupRepository.findByIdInOrderByCreatedAtDesc(membershipByGroup.keySet()).stream()
                .filter(g -> includeArchived || g.getStatus() != GroupEnums.GroupStatus.ARCHIVED)
                .toList();
        if (groups.isEmpty()) {
            return List.of();
        }
        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        Map<UUID, GroupFinancialSnapshot> snapshots = computeSnapshotsInBatch(groups, currencies);

        List<GroupDtos.GroupListItem> items = new ArrayList<>(groups.size());
        for (ExpenseGroup g : groups) {
            GroupMember me = membershipByGroup.get(g.getId());
            Currency currency = currencies.get(g.getCurrencyCode());
            int digits = currency != null ? currency.getMinorUnitDigits() : 2;
            String symbol = currency != null ? currency.getSymbol() : g.getCurrencyCode();

            GroupFinancialSnapshot snap = snapshots.get(g.getId());
            BigDecimal myNet = snap.netByMemberId().getOrDefault(me.getId(), BigDecimal.ZERO);

            items.add(new GroupDtos.GroupListItem(
                    g.getId(),
                    g.getName(),
                    g.getDescription(),
                    g.getCurrencyCode(),
                    symbol,
                    g.getStartDate(),
                    g.getEndDate(),
                    g.getStatus(),
                    me.getRole(),
                    snap.activeRegisteredCount(),
                    snap.activeGuestCount(),
                    snap.postedExpenseCount(),
                    MoneyMath.formatAmount(snap.totalExpenses(), digits),
                    MoneyMath.formatAmount(myNet, digits),
                    g.getCreatedAt()
            ));
        }
        return items;
    }

    @Transactional(readOnly = true)
    public GroupDtos.PersonalGroupSummaryResponse getMyPersonalSummary(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        String baseCode = user.getBaseCurrencyCode();
        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        Currency baseCurrency = currencies.get(baseCode);
        int baseDigits = baseCurrency != null ? baseCurrency.getMinorUnitDigits() : 2;
        String baseSymbol = baseCurrency != null ? baseCurrency.getSymbol() : "$";

        List<GroupMember> myMemberships = memberRepository.findByUserIdAndStatus(userId, GroupEnums.MemberStatus.ACTIVE);
        Map<UUID, GroupMember> membershipByGroup = myMemberships.stream()
                .collect(Collectors.toMap(GroupMember::getGroupId, Function.identity(), (a, b) -> a));

        List<ExpenseGroup> groups = membershipByGroup.isEmpty()
                ? List.of()
                : groupRepository.findByIdInOrderByCreatedAtDesc(membershipByGroup.keySet());
        Map<UUID, GroupFinancialSnapshot> snapshots = computeSnapshotsInBatch(groups, currencies);

        BigDecimal totalReceivable = BigDecimal.ZERO;
        BigDecimal totalPayable = BigDecimal.ZERO;
        int activeGroups = 0;
        int pendingConfirmations = 0;
        LocalDate today = LocalDate.now();
        Map<String, BigDecimal> rateCache = new HashMap<>();

        for (ExpenseGroup g : groups) {
            if (g.getStatus() == GroupEnums.GroupStatus.ACTIVE) {
                activeGroups++;
            }
            GroupMember me = membershipByGroup.get(g.getId());
            GroupFinancialSnapshot snap = snapshots.get(g.getId());
            BigDecimal myNet = snap.netByMemberId().getOrDefault(me.getId(), BigDecimal.ZERO);
            BigDecimal rate = rateCache.computeIfAbsent(
                    g.getCurrencyCode(),
                    code -> exchangeRateService.getRate(code, baseCode, today).rate()
            );
            BigDecimal netInBase = MoneyMath.convert(myNet, rate, baseDigits);

            if (netInBase.compareTo(BigDecimal.ZERO) > 0) {
                totalReceivable = totalReceivable.add(netInBase);
            } else if (netInBase.compareTo(BigDecimal.ZERO) < 0) {
                totalPayable = totalPayable.add(netInBase.abs());
            }

            for (GroupSettlement s : snap.settlements()) {
                if (s.getStatus() == GroupEnums.SettlementStatus.PENDING_CONFIRMATION
                        && s.getToMemberId().equals(me.getId())) {
                    pendingConfirmations++;
                }
            }
        }

        int pendingInvites = (int) invitationRepository
                .findByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(user.getEmail(), GroupEnums.InvitationStatus.PENDING)
                .stream()
                .filter(GroupInvitation::isPendingAndUnexpired)
                .count();

        BigDecimal netPosition = totalReceivable.subtract(totalPayable);
        return new GroupDtos.PersonalGroupSummaryResponse(
                baseCode,
                baseSymbol,
                activeGroups,
                pendingInvites,
                pendingConfirmations,
                MoneyMath.formatAmount(totalReceivable, baseDigits),
                MoneyMath.formatAmount(totalPayable, baseDigits),
                MoneyMath.formatAmount(netPosition, baseDigits)
        );
    }

    @Transactional(readOnly = true)
    public GroupDtos.GroupDetailResponse getGroupDetail(UUID userId, UUID groupId) {
        GroupMember actor = requireActiveMember(userId, groupId);
        ExpenseGroup group = requireGroup(groupId);

        Currency currency = currencyRepository.findById(group.getCurrencyCode()).orElse(null);
        int digits = currency != null ? currency.getMinorUnitDigits() : 2;
        String symbol = currency != null ? currency.getSymbol() : group.getCurrencyCode();

        GroupFinancialSnapshot snap = computeSnapshot(group, digits, symbol);
        Map<UUID, GroupMember> memberMap = snap.members().stream()
                .collect(Collectors.toMap(GroupMember::getId, Function.identity()));

        List<GroupDtos.MemberResponse> memberDtos = snap.members().stream()
                .map(m -> new GroupDtos.MemberResponse(
                        m.getId(), m.getUserId(), m.getMemberType(), m.getDisplayName(),
                        m.getEmail(), m.getPhone(), m.getNotes(), m.getRole(), m.getStatus(),
                        m.getJoinedAt(), m.getClaimedAt()
                ))
                .toList();

        List<GroupDtos.InvitationResponse> invitationDtos = invitationRepository
                .findByGroupIdOrderByCreatedAtDesc(groupId).stream()
                .filter(inv -> inv.getStatus() == GroupEnums.InvitationStatus.PENDING)
                .map(inv -> new GroupDtos.InvitationResponse(
                        inv.getId(), group.getId(), group.getName(), group.getCurrencyCode(),
                        inv.getEmail(), inv.getRole(), inv.getStatus(), inv.getExpiresAt(), inv.getCreatedAt()
                ))
                .toList();

        Map<UUID, List<GroupExpenseSplit>> splitsByExpense = snap.allSplits().stream()
                .collect(Collectors.groupingBy(GroupExpenseSplit::getExpenseId));

        List<GroupDtos.ExpenseResponse> expenseDtos = snap.expenses().stream()
                .map(e -> {
                    GroupMember payer = memberMap.get(e.getPaidByMemberId());
                    List<GroupDtos.ExpenseSplitResponse> splitDtos = splitsByExpense
                            .getOrDefault(e.getId(), List.of()).stream()
                            .map(sp -> {
                                GroupMember pm = memberMap.get(sp.getMemberId());
                                return new GroupDtos.ExpenseSplitResponse(
                                        sp.getMemberId(),
                                        pm != null ? pm.getDisplayName() : "Member",
                                        pm != null ? pm.getMemberType() : GroupEnums.MemberType.REGISTERED,
                                        MoneyMath.formatAmount(sp.getShareAmount(), digits),
                                        sp.getPercentage() != null ? sp.getPercentage().stripTrailingZeros().toPlainString() : null
                                );
                            })
                            .toList();
                    return new GroupDtos.ExpenseResponse(
                            e.getId(), e.getGroupId(), e.getPaidByMemberId(),
                            payer != null ? payer.getDisplayName() : "Member",
                            e.getDescription(), MoneyMath.formatAmount(e.getAmount(), digits),
                            e.getCurrencyCode(), symbol, e.getSplitType(), e.getExpenseDate(),
                            e.getCategoryName(), e.getNotes(), e.getStatus(), e.getCreatedBy(),
                            e.getCreatedAt(), splitDtos
                    );
                })
                .toList();

        boolean actorIsAdmin = actor.getRole() == GroupEnums.GroupRole.OWNER || actor.getRole() == GroupEnums.GroupRole.ADMIN;
        List<GroupDtos.SettlementResponse> settlementDtos = snap.settlements().stream()
                .map(s -> {
                    GroupMember fromM = memberMap.get(s.getFromMemberId());
                    GroupMember toM = memberMap.get(s.getToMemberId());
                    boolean toIsGuest = toM != null && toM.getMemberType() == GroupEnums.MemberType.GUEST;
                    boolean isPending = s.getStatus() == GroupEnums.SettlementStatus.PENDING_CONFIRMATION;
                    boolean isReceiver = toM != null && userId.equals(toM.getUserId());
                    boolean canResolve = isPending && (isReceiver || (toIsGuest && actorIsAdmin));
                    boolean canCancel = isPending && (userId.equals(s.getRecordedByUserId()) || actorIsAdmin);

                    return new GroupDtos.SettlementResponse(
                            s.getId(), s.getGroupId(), s.getFromMemberId(),
                            fromM != null ? fromM.getDisplayName() : "Member",
                            s.getToMemberId(),
                            toM != null ? toM.getDisplayName() : "Member",
                            toIsGuest,
                            MoneyMath.formatAmount(s.getAmount(), digits),
                            s.getCurrencyCode(), symbol, s.getPaymentDate(), s.getPaymentMethod(),
                            s.getReferenceNumber(), s.getNotes(), s.getStatus(),
                            s.getRecordedByUserId(), s.getConfirmedByUserId(), s.getConfirmedAt(),
                            canResolve, canResolve, canCancel, s.getCreatedAt()
                    );
                })
                .toList();

        return new GroupDtos.GroupDetailResponse(
                group.getId(), group.getName(), group.getDescription(),
                group.getCurrencyCode(), symbol, group.getStartDate(), group.getEndDate(),
                group.getStatus(), actor.getRole(), actor.getId(), group.getShareToken(),
                snap.activeRegisteredCount(), snap.activeGuestCount(), snap.postedExpenseCount(),
                MoneyMath.formatAmount(snap.totalExpenses(), digits),
                MoneyMath.formatAmount(snap.totalOutstandingDebt(), digits),
                memberDtos, invitationDtos, snap.balanceDtos(), snap.suggestionDtos(),
                expenseDtos, settlementDtos
        );
    }

    // --- Member, Guest & Invitation Management ---

    @Transactional
    public GroupDtos.InvitationResponse inviteMember(UUID actorUserId, UUID groupId, GroupDtos.InviteMemberRequest req) {
        GroupMember actor = requireActiveMember(actorUserId, groupId);
        requireOwnerOrAdmin(actor);
        ExpenseGroup group = requireActiveGroup(groupId);

        String email = req.email().trim().toLowerCase();
        if (email.length() < 2 || email.length() > 255) {
            throw FinoraException.badRequest("invalid-username", "Username must be between 2 and 255 characters.");
        }
        GroupEnums.GroupRole inviteRole = req.role() == GroupEnums.GroupRole.ADMIN
                ? GroupEnums.GroupRole.ADMIN
                : GroupEnums.GroupRole.MEMBER;

        Optional<User> existingUser = userRepository.findByEmailIgnoreCase(email);
        if (existingUser.isPresent()) {
            boolean alreadyMember = memberRepository
                    .findByGroupIdAndUserIdAndStatusNot(groupId, existingUser.get().getId(), GroupEnums.MemberStatus.REMOVED)
                    .isPresent();
            if (alreadyMember) {
                throw FinoraException.conflict("already-group-member", "This user is already a member of the group.");
            }
        }
        if (invitationRepository.existsByGroupIdAndEmailIgnoreCaseAndStatus(groupId, email, GroupEnums.InvitationStatus.PENDING)) {
            throw FinoraException.conflict("invitation-already-pending", "An invitation is already pending for this username.");
        }

        GroupInvitation inv = new GroupInvitation();
        inv.setGroupId(groupId);
        inv.setEmail(email);
        inv.setInvitedUserId(existingUser.map(User::getId).orElse(null));
        inv.setInvitedByUserId(actorUserId);
        inv.setRole(inviteRole);
        inv.setTokenHash(AuthService.sha256Hex(AuthService.generateOpaqueToken()));
        inv.setStatus(GroupEnums.InvitationStatus.PENDING);
        inv.setExpiresAt(Instant.now().plus(Duration.ofDays(7)));
        inv = invitationRepository.save(inv);

        return new GroupDtos.InvitationResponse(
                inv.getId(), group.getId(), group.getName(), group.getCurrencyCode(),
                inv.getEmail(), inv.getRole(), inv.getStatus(), inv.getExpiresAt(), inv.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<GroupDtos.InvitationResponse> listMyPendingInvitations(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        List<GroupInvitation> pending = invitationRepository
                .findByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(user.getEmail(), GroupEnums.InvitationStatus.PENDING);
        if (pending.isEmpty()) return List.of();

        Set<UUID> groupIds = pending.stream().map(GroupInvitation::getGroupId).collect(Collectors.toSet());
        Map<UUID, ExpenseGroup> groupMap = groupRepository.findAllById(groupIds).stream()
                .collect(Collectors.toMap(ExpenseGroup::getId, Function.identity()));

        return pending.stream()
                .filter(GroupInvitation::isPendingAndUnexpired)
                .map(inv -> {
                    ExpenseGroup g = groupMap.get(inv.getGroupId());
                    return new GroupDtos.InvitationResponse(
                            inv.getId(), inv.getGroupId(),
                            g != null ? g.getName() : "Group",
                            g != null ? g.getCurrencyCode() : "USD",
                            inv.getEmail(), inv.getRole(), inv.getStatus(), inv.getExpiresAt(), inv.getCreatedAt()
                    );
                })
                .toList();
    }

    @Transactional
    public GroupDtos.GroupDetailResponse acceptInvitation(UUID userId, UUID invitationId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        GroupInvitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> FinoraException.notFound("invitation-not-found", "Group invitation not found."));

        if (!inv.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw FinoraException.forbidden("invitation-mismatch", "This invitation belongs to a different username.");
        }
        if (!inv.isPendingAndUnexpired()) {
            throw FinoraException.conflict("invitation-unavailable", "This invitation is no longer valid.");
        }

        if (memberRepository.findByGroupIdAndUserIdAndStatusNot(inv.getGroupId(), userId, GroupEnums.MemberStatus.REMOVED).isEmpty()) {
            GroupMember member = new GroupMember();
            member.setGroupId(inv.getGroupId());
            member.setUserId(userId);
            member.setMemberType(GroupEnums.MemberType.REGISTERED);
            member.setDisplayName(user.getFullName());
            member.setEmail(user.getEmail());
            member.setRole(inv.getRole());
            member.setStatus(GroupEnums.MemberStatus.ACTIVE);
            member.setInvitedByUserId(inv.getInvitedByUserId());
            member.setJoinedAt(Instant.now());
            memberRepository.save(member);
        }

        inv.setInvitedUserId(userId);
        inv.setStatus(GroupEnums.InvitationStatus.ACCEPTED);
        inv.setAcceptedAt(Instant.now());
        invitationRepository.save(inv);

        return getGroupDetail(userId, inv.getGroupId());
    }

    @Transactional
    public void rejectInvitation(UUID userId, UUID invitationId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        GroupInvitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> FinoraException.notFound("invitation-not-found", "Group invitation not found."));
        if (!inv.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw FinoraException.forbidden("invitation-mismatch", "This invitation belongs to a different username.");
        }
        if (inv.getStatus() == GroupEnums.InvitationStatus.PENDING) {
            inv.setStatus(GroupEnums.InvitationStatus.REJECTED);
            invitationRepository.save(inv);
        }
    }

    @Transactional
    public void cancelInvitation(UUID actorUserId, UUID groupId, UUID invitationId) {
        GroupMember actor = requireActiveMember(actorUserId, groupId);
        requireOwnerOrAdmin(actor);
        GroupInvitation inv = invitationRepository.findByIdAndGroupId(invitationId, groupId)
                .orElseThrow(() -> FinoraException.notFound("invitation-not-found", "Group invitation not found."));
        if (inv.getStatus() == GroupEnums.InvitationStatus.PENDING) {
            inv.setStatus(GroupEnums.InvitationStatus.CANCELLED);
            invitationRepository.save(inv);
        }
    }

    @Transactional
    public GroupDtos.MemberResponse addGuest(UUID actorUserId, UUID groupId, GroupDtos.AddGuestRequest req) {
        GroupMember actor = requireActiveMember(actorUserId, groupId);
        requireOwnerOrAdmin(actor);
        requireActiveGroup(groupId);

        String email = req.email() != null && !req.email().isBlank() ? req.email().trim().toLowerCase() : null;
        if (email != null && (email.length() < 2 || email.length() > 255)) {
            throw FinoraException.badRequest("invalid-username", "Username must be between 2 and 255 characters.");
        }
        if (email != null && memberRepository.existsByGroupIdAndEmailIgnoreCaseAndMemberTypeAndStatusNot(
                groupId, email, GroupEnums.MemberType.GUEST, GroupEnums.MemberStatus.REMOVED)) {
            throw FinoraException.conflict("guest-email-exists", "An active guest with this username already exists in the group.");
        }

        GroupMember guest = new GroupMember();
        guest.setGroupId(groupId);
        guest.setUserId(null);
        guest.setMemberType(GroupEnums.MemberType.GUEST);
        guest.setDisplayName(req.displayName().trim());
        guest.setEmail(email);
        guest.setPhone(req.phone() != null && !req.phone().isBlank() ? req.phone().trim() : null);
        guest.setNotes(req.notes() != null && !req.notes().isBlank() ? req.notes().trim() : null);
        guest.setRole(GroupEnums.GroupRole.MEMBER);
        guest.setStatus(GroupEnums.MemberStatus.ACTIVE);
        guest.setInvitedByUserId(actorUserId);
        guest.setJoinedAt(Instant.now());
        guest = memberRepository.save(guest);

        return new GroupDtos.MemberResponse(
                guest.getId(), guest.getUserId(), guest.getMemberType(), guest.getDisplayName(),
                guest.getEmail(), guest.getPhone(), guest.getNotes(), guest.getRole(), guest.getStatus(),
                guest.getJoinedAt(), guest.getClaimedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<GroupDtos.ClaimableGuestResponse> listClaimableGuests(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        List<GroupMember> guests = memberRepository.findByMemberTypeAndEmailIgnoreCaseAndStatus(
                GroupEnums.MemberType.GUEST, user.getEmail(), GroupEnums.MemberStatus.ACTIVE
        );
        if (guests.isEmpty()) return List.of();

        Set<UUID> groupIds = guests.stream().map(GroupMember::getGroupId).collect(Collectors.toSet());
        Map<UUID, ExpenseGroup> groupMap = groupRepository.findAllById(groupIds).stream()
                .collect(Collectors.toMap(ExpenseGroup::getId, Function.identity()));

        List<GroupDtos.ClaimableGuestResponse> result = new ArrayList<>();
        for (GroupMember guest : guests) {
            boolean alreadyMember = memberRepository
                    .findByGroupIdAndUserIdAndStatusNot(guest.getGroupId(), userId, GroupEnums.MemberStatus.REMOVED)
                    .isPresent();
            if (alreadyMember) continue;
            ExpenseGroup g = groupMap.get(guest.getGroupId());
            if (g != null) {
                result.add(new GroupDtos.ClaimableGuestResponse(
                        guest.getId(), g.getId(), g.getName(), g.getCurrencyCode(),
                        guest.getDisplayName(), guest.getEmail()
                ));
            }
        }
        return result;
    }

    /**
     * FR-GRP-13: Guest registers a Finora account and claims their guest membership,
     * preserving the exact same memberId so all expense & settlement history stays linked.
     */
    @Transactional
    public GroupDtos.GroupDetailResponse claimGuestMembership(UUID userId, UUID groupId, UUID guestMemberId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        GroupMember guest = memberRepository.findByIdAndGroupId(guestMemberId, groupId)
                .orElseThrow(() -> FinoraException.notFound("member-not-found", "Guest record not found in this group."));

        if (guest.getMemberType() != GroupEnums.MemberType.GUEST || guest.getStatus() != GroupEnums.MemberStatus.ACTIVE) {
            throw FinoraException.conflict("guest-not-claimable", "This membership is not an active guest record.");
        }
        if (guest.getEmail() == null || !guest.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw FinoraException.forbidden("guest-email-mismatch", "Your Finora username does not match this guest record.");
        }
        if (memberRepository.findByGroupIdAndUserIdAndStatusNot(groupId, userId, GroupEnums.MemberStatus.REMOVED).isPresent()) {
            throw FinoraException.conflict("already-group-member", "Your account is already an active member of this group.");
        }

        guest.setUserId(userId);
        guest.setMemberType(GroupEnums.MemberType.REGISTERED);
        guest.setDisplayName(user.getFullName());
        guest.setClaimedAt(Instant.now());
        memberRepository.save(guest);

        return getGroupDetail(userId, groupId);
    }

    @Transactional
    public GroupDtos.MemberResponse updateMemberRole(UUID actorUserId, UUID groupId, UUID memberId, GroupEnums.GroupRole newRole) {
        GroupMember actor = requireActiveMember(actorUserId, groupId);
        if (actor.getRole() != GroupEnums.GroupRole.OWNER) {
            throw FinoraException.forbidden("owner-required", "Only the group owner can change member roles.");
        }
        if (newRole == GroupEnums.GroupRole.OWNER) {
            throw FinoraException.badRequest("invalid-role", "Ownership transfer is not supported in v1.");
        }
        GroupMember target = memberRepository.findByIdAndGroupId(memberId, groupId)
                .orElseThrow(() -> FinoraException.notFound("member-not-found", "Group member not found."));
        if (target.getRole() == GroupEnums.GroupRole.OWNER) {
            throw FinoraException.conflict("cannot-demote-owner", "Cannot change the group owner's role.");
        }
        if (target.getMemberType() == GroupEnums.MemberType.GUEST) {
            throw FinoraException.badRequest("guest-role-fixed", "Guests cannot be promoted to group administrators.");
        }
        target.setRole(newRole);
        target = memberRepository.save(target);
        return new GroupDtos.MemberResponse(
                target.getId(), target.getUserId(), target.getMemberType(), target.getDisplayName(),
                target.getEmail(), target.getPhone(), target.getNotes(), target.getRole(), target.getStatus(),
                target.getJoinedAt(), target.getClaimedAt()
        );
    }

    @Transactional
    public void removeMember(UUID actorUserId, UUID groupId, UUID memberId) {
        GroupMember actor = requireActiveMember(actorUserId, groupId);
        requireOwnerOrAdmin(actor);
        GroupMember target = memberRepository.findByIdAndGroupId(memberId, groupId)
                .orElseThrow(() -> FinoraException.notFound("member-not-found", "Group member not found."));
        if (target.getRole() == GroupEnums.GroupRole.OWNER) {
            throw FinoraException.conflict("cannot-remove-owner", "The group owner cannot be removed.");
        }
        if (actor.getRole() == GroupEnums.GroupRole.ADMIN && target.getRole() == GroupEnums.GroupRole.ADMIN) {
            throw FinoraException.forbidden("owner-required", "Only the group owner can remove another admin.");
        }

        // Preserve financial history: always soft-remove when any activity exists (or soft-remove consistently)
        boolean hasActivity = expenseRepository.existsByGroupIdAndPaidByMemberId(groupId, memberId)
                || splitRepository.existsByGroupIdAndMemberId(groupId, memberId)
                || settlementRepository.existsByGroupIdAndFromMemberIdOrGroupIdAndToMemberId(groupId, memberId, groupId, memberId);

        if (hasActivity) {
            target.setStatus(GroupEnums.MemberStatus.REMOVED);
            memberRepository.save(target);
        } else {
            memberRepository.delete(target);
        }
    }

    // --- Read-Only Guest Shareable View Links ---

    @Transactional
    public GroupDtos.GroupDetailResponse enableOrRotateShareLink(UUID actorUserId, UUID groupId) {
        GroupMember actor = requireActiveMember(actorUserId, groupId);
        requireOwnerOrAdmin(actor);
        ExpenseGroup group = requireGroup(groupId);
        group.setShareToken(AuthService.generateOpaqueToken());
        group.setShareEnabledAt(Instant.now());
        groupRepository.save(group);
        return getGroupDetail(actorUserId, groupId);
    }

    @Transactional
    public GroupDtos.GroupDetailResponse disableShareLink(UUID actorUserId, UUID groupId) {
        GroupMember actor = requireActiveMember(actorUserId, groupId);
        requireOwnerOrAdmin(actor);
        ExpenseGroup group = requireGroup(groupId);
        group.setShareToken(null);
        group.setShareEnabledAt(null);
        groupRepository.save(group);
        return getGroupDetail(actorUserId, groupId);
    }

    @Transactional(readOnly = true)
    public GroupDtos.PublicGroupShareResponse getPublicSharedGroup(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw FinoraException.notFound("share-link-not-found", "This shared group link is invalid or disabled.");
        }
        ExpenseGroup group = groupRepository.findByShareToken(rawToken.trim())
                .orElseThrow(() -> FinoraException.notFound("share-link-not-found", "This shared group link is invalid or disabled."));

        Currency currency = currencyRepository.findById(group.getCurrencyCode()).orElse(null);
        int digits = currency != null ? currency.getMinorUnitDigits() : 2;
        String symbol = currency != null ? currency.getSymbol() : group.getCurrencyCode();

        GroupFinancialSnapshot snap = computeSnapshot(group, digits, symbol);
        Map<UUID, GroupMember> memberMap = snap.members().stream()
                .collect(Collectors.toMap(GroupMember::getId, Function.identity()));
        Map<UUID, List<GroupExpenseSplit>> splitsByExpense = snap.allSplits().stream()
                .collect(Collectors.groupingBy(GroupExpenseSplit::getExpenseId));

        List<GroupDtos.PublicMemberBalance> publicBalances = snap.balanceDtos().stream()
                .map(b -> new GroupDtos.PublicMemberBalance(
                        b.displayName(), b.memberType(), b.totalPaid(), b.totalShare(),
                        b.confirmedSent(), b.confirmedReceived(), b.netBalance()
                ))
                .toList();

        List<GroupDtos.PublicSuggestion> publicSuggestions = snap.suggestionDtos().stream()
                .map(s -> new GroupDtos.PublicSuggestion(
                        s.fromMemberName(), s.toMemberName(), s.amount(), s.currencySymbol()
                ))
                .toList();

        List<GroupDtos.PublicExpense> publicExpenses = snap.expenses().stream()
                .map(e -> {
                    GroupMember payer = memberMap.get(e.getPaidByMemberId());
                    List<GroupDtos.PublicExpenseSplit> spDtos = splitsByExpense.getOrDefault(e.getId(), List.of()).stream()
                            .map(sp -> {
                                GroupMember pm = memberMap.get(sp.getMemberId());
                                return new GroupDtos.PublicExpenseSplit(
                                        pm != null ? pm.getDisplayName() : "Member",
                                        pm != null ? pm.getMemberType() : GroupEnums.MemberType.REGISTERED,
                                        MoneyMath.formatAmount(sp.getShareAmount(), digits),
                                        sp.getPercentage() != null ? sp.getPercentage().stripTrailingZeros().toPlainString() : null
                                );
                            })
                            .toList();
                    return new GroupDtos.PublicExpense(
                            e.getDescription(),
                            payer != null ? payer.getDisplayName() : "Member",
                            MoneyMath.formatAmount(e.getAmount(), digits),
                            symbol,
                            e.getSplitType(),
                            e.getExpenseDate(),
                            e.getCategoryName(),
                            e.getNotes(),
                            e.getStatus(),
                            spDtos
                    );
                })
                .toList();

        List<GroupDtos.PublicSettlement> publicSettlements = snap.settlements().stream()
                .map(s -> {
                    GroupMember fromM = memberMap.get(s.getFromMemberId());
                    GroupMember toM = memberMap.get(s.getToMemberId());
                    return new GroupDtos.PublicSettlement(
                            fromM != null ? fromM.getDisplayName() : "Member",
                            toM != null ? toM.getDisplayName() : "Member",
                            MoneyMath.formatAmount(s.getAmount(), digits),
                            symbol,
                            s.getPaymentDate(),
                            s.getPaymentMethod(),
                            s.getStatus()
                    );
                })
                .toList();

        return new GroupDtos.PublicGroupShareResponse(
                group.getName(),
                group.getDescription(),
                group.getCurrencyCode(),
                symbol,
                group.getStartDate(),
                group.getEndDate(),
                group.getStatus(),
                snap.activeRegisteredCount(),
                snap.activeGuestCount(),
                snap.postedExpenseCount(),
                MoneyMath.formatAmount(snap.totalExpenses(), digits),
                MoneyMath.formatAmount(snap.totalOutstandingDebt(), digits),
                publicBalances,
                publicSuggestions,
                publicExpenses,
                publicSettlements
        );
    }

    // --- Shared Helpers & Snapshot Engine ---

    GroupMember requireActiveMember(UUID userId, UUID groupId) {
        return memberRepository.findByGroupIdAndUserIdAndStatusNot(groupId, userId, GroupEnums.MemberStatus.REMOVED)
                .filter(m -> m.getStatus() == GroupEnums.MemberStatus.ACTIVE)
                .orElseThrow(() -> FinoraException.forbidden("not-group-member", "You are not an active member of this group."));
    }

    void requireOwnerOrAdmin(GroupMember member) {
        if (member.getRole() != GroupEnums.GroupRole.OWNER && member.getRole() != GroupEnums.GroupRole.ADMIN) {
            throw FinoraException.forbidden("admin-required", "Group owner or admin permission is required.");
        }
    }

    ExpenseGroup requireGroup(UUID groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> FinoraException.notFound("group-not-found", "Expense group not found."));
    }

    ExpenseGroup requireActiveGroup(UUID groupId) {
        ExpenseGroup group = requireGroup(groupId);
        if (group.getStatus() != GroupEnums.GroupStatus.ACTIVE) {
            throw FinoraException.conflict("group-archived", "Archived groups cannot accept new financial activity.");
        }
        return group;
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw FinoraException.badRequest("invalid-date-range", "End date cannot be earlier than start date.");
        }
    }

    record GroupFinancialSnapshot(
            List<GroupMember> members,
            List<GroupExpense> expenses,
            List<GroupExpenseSplit> allSplits,
            List<GroupSettlement> settlements,
            int activeRegisteredCount,
            int activeGuestCount,
            int postedExpenseCount,
            BigDecimal totalExpenses,
            BigDecimal totalOutstandingDebt,
            Map<UUID, BigDecimal> netByMemberId,
            List<GroupDtos.MemberBalanceResponse> balanceDtos,
            List<GroupDtos.SettlementSuggestionResponse> suggestionDtos
    ) {}

    private Map<UUID, GroupFinancialSnapshot> computeSnapshotsInBatch(
            List<ExpenseGroup> groups,
            Map<String, Currency> currencies
    ) {
        if (groups.isEmpty()) {
            return Map.of();
        }
        List<UUID> groupIds = groups.stream().map(ExpenseGroup::getId).toList();
        Map<UUID, List<GroupMember>> membersByGroup = memberRepository.findByGroupIdInOrderByCreatedAtAsc(groupIds)
                .stream().collect(Collectors.groupingBy(GroupMember::getGroupId));
        Map<UUID, List<GroupExpense>> expensesByGroup = expenseRepository.findByGroupIdInOrderByExpenseDateDescCreatedAtDesc(groupIds)
                .stream().collect(Collectors.groupingBy(GroupExpense::getGroupId));
        Map<UUID, List<GroupExpenseSplit>> splitsByGroup = splitRepository.findByGroupIdIn(groupIds)
                .stream().collect(Collectors.groupingBy(GroupExpenseSplit::getGroupId));
        Map<UUID, List<GroupSettlement>> settlementsByGroup = settlementRepository.findByGroupIdInOrderByPaymentDateDescCreatedAtDesc(groupIds)
                .stream().collect(Collectors.groupingBy(GroupSettlement::getGroupId));

        Map<UUID, GroupFinancialSnapshot> result = new HashMap<>(groups.size());
        for (ExpenseGroup group : groups) {
            UUID gid = group.getId();
            Currency currency = currencies.get(group.getCurrencyCode());
            int digits = currency != null ? currency.getMinorUnitDigits() : 2;
            String symbol = currency != null ? currency.getSymbol() : group.getCurrencyCode();
            result.put(gid, buildSnapshotFromData(
                    membersByGroup.getOrDefault(gid, List.of()),
                    expensesByGroup.getOrDefault(gid, List.of()),
                    splitsByGroup.getOrDefault(gid, List.of()),
                    settlementsByGroup.getOrDefault(gid, List.of()),
                    digits,
                    symbol
            ));
        }
        return result;
    }

    GroupFinancialSnapshot computeSnapshot(ExpenseGroup group, int digits, String symbol) {
        UUID groupId = group.getId();
        List<GroupMember> members = memberRepository.findByGroupIdOrderByCreatedAtAsc(groupId);
        List<GroupExpense> expenses = expenseRepository.findByGroupIdOrderByExpenseDateDescCreatedAtDesc(groupId);
        List<GroupExpenseSplit> allSplits = splitRepository.findByGroupId(groupId);
        List<GroupSettlement> settlements = settlementRepository.findByGroupIdOrderByPaymentDateDescCreatedAtDesc(groupId);
        return buildSnapshotFromData(members, expenses, allSplits, settlements, digits, symbol);
    }

    private GroupFinancialSnapshot buildSnapshotFromData(
            List<GroupMember> members,
            List<GroupExpense> expenses,
            List<GroupExpenseSplit> allSplits,
            List<GroupSettlement> settlements,
            int digits,
            String symbol
    ) {

        Map<UUID, BigDecimal> paidMap = new HashMap<>();
        Map<UUID, BigDecimal> shareMap = new HashMap<>();
        Map<UUID, BigDecimal> sentMap = new HashMap<>();
        Map<UUID, BigDecimal> receivedMap = new HashMap<>();
        for (GroupMember m : members) {
            paidMap.put(m.getId(), BigDecimal.ZERO);
            shareMap.put(m.getId(), BigDecimal.ZERO);
            sentMap.put(m.getId(), BigDecimal.ZERO);
            receivedMap.put(m.getId(), BigDecimal.ZERO);
        }

        Set<UUID> postedExpenseIds = new HashSet<>();
        BigDecimal totalExpenses = BigDecimal.ZERO;
        for (GroupExpense e : expenses) {
            if (e.getStatus() == GroupEnums.ExpenseStatus.POSTED) {
                postedExpenseIds.add(e.getId());
                totalExpenses = totalExpenses.add(e.getAmount());
                paidMap.merge(e.getPaidByMemberId(), e.getAmount(), BigDecimal::add);
            }
        }

        for (GroupExpenseSplit sp : allSplits) {
            if (postedExpenseIds.contains(sp.getExpenseId())) {
                shareMap.merge(sp.getMemberId(), sp.getShareAmount(), BigDecimal::add);
            }
        }

        // BR-GRP-17: Only CONFIRMED settlements affect balances
        for (GroupSettlement s : settlements) {
            if (s.getStatus() == GroupEnums.SettlementStatus.CONFIRMED) {
                sentMap.merge(s.getFromMemberId(), s.getAmount(), BigDecimal::add);
                receivedMap.merge(s.getToMemberId(), s.getAmount(), BigDecimal::add);
            }
        }

        Map<UUID, BigDecimal> netMap = new HashMap<>();
        List<GroupSplitCalculator.MemberBalanceInput> balanceInputs = new ArrayList<>();
        List<GroupDtos.MemberBalanceResponse> balanceDtos = new ArrayList<>();
        BigDecimal totalOutstandingDebt = BigDecimal.ZERO;

        int activeRegistered = 0;
        int activeGuests = 0;
        Map<UUID, GroupMember> memberMap = new HashMap<>();

        for (GroupMember m : members) {
            memberMap.put(m.getId(), m);
            if (m.getStatus() == GroupEnums.MemberStatus.ACTIVE) {
                if (m.getMemberType() == GroupEnums.MemberType.REGISTERED) activeRegistered++;
                else activeGuests++;
            }

            BigDecimal paid = paidMap.getOrDefault(m.getId(), BigDecimal.ZERO);
            BigDecimal share = shareMap.getOrDefault(m.getId(), BigDecimal.ZERO);
            BigDecimal sent = sentMap.getOrDefault(m.getId(), BigDecimal.ZERO);
            BigDecimal received = receivedMap.getOrDefault(m.getId(), BigDecimal.ZERO);

            // Net Balance = Paid - Share + Confirmed Sent - Confirmed Received (Sum across group == 0)
            BigDecimal net = paid.subtract(share).add(sent).subtract(received);
            netMap.put(m.getId(), net);
            balanceInputs.add(new GroupSplitCalculator.MemberBalanceInput(m.getId(), net));

            if (net.compareTo(BigDecimal.ZERO) > 0) {
                totalOutstandingDebt = totalOutstandingDebt.add(net);
            }

            balanceDtos.add(new GroupDtos.MemberBalanceResponse(
                    m.getId(), m.getUserId(), m.getDisplayName(), m.getMemberType(), m.getRole(), m.getStatus(),
                    MoneyMath.formatAmount(paid, digits),
                    MoneyMath.formatAmount(share, digits),
                    MoneyMath.formatAmount(sent, digits),
                    MoneyMath.formatAmount(received, digits),
                    MoneyMath.formatAmount(net, digits)
            ));
        }

        List<GroupSplitCalculator.SuggestedTransfer> rawSuggestions =
                GroupSplitCalculator.suggestSettlements(balanceInputs, digits);
        List<GroupDtos.SettlementSuggestionResponse> suggestionDtos = rawSuggestions.stream()
                .map(st -> {
                    GroupMember fromM = memberMap.get(st.fromMemberId());
                    GroupMember toM = memberMap.get(st.toMemberId());
                    return new GroupDtos.SettlementSuggestionResponse(
                            st.fromMemberId(), fromM != null ? fromM.getDisplayName() : "Member",
                            st.toMemberId(), toM != null ? toM.getDisplayName() : "Member",
                            MoneyMath.formatAmount(st.amount(), digits), symbol
                    );
                })
                .toList();

        return new GroupFinancialSnapshot(
                members, expenses, allSplits, settlements,
                activeRegistered, activeGuests, postedExpenseIds.size(),
                totalExpenses, totalOutstandingDebt, netMap, balanceDtos, suggestionDtos
        );
    }
}
