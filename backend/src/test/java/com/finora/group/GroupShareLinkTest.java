package com.finora.group;

import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.common.error.FinoraException;
import com.finora.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupShareLinkTest {

    @Mock private ExpenseGroupRepository groupRepository;
    @Mock private GroupMemberRepository memberRepository;
    @Mock private GroupInvitationRepository invitationRepository;
    @Mock private GroupExpenseRepository expenseRepository;
    @Mock private GroupExpenseSplitRepository splitRepository;
    @Mock private GroupSettlementRepository settlementRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private UserRepository userRepository;
    @Mock private ExchangeRateService exchangeRateService;

    private GroupService groupService;

    @BeforeEach
    void setUp() {
        groupService = new GroupService(
                groupRepository, memberRepository, invitationRepository,
                expenseRepository, splitRepository, settlementRepository,
                currencyRepository, userRepository, exchangeRateService
        );
    }

    @Test
    void regularMemberCannotEnableShareLink() {
        UUID userId = UUID.randomUUID();
        UUID groupId = UUID.randomUUID();
        GroupMember member = new GroupMember();
        member.setUserId(userId);
        member.setRole(GroupEnums.GroupRole.MEMBER);
        member.setStatus(GroupEnums.MemberStatus.ACTIVE);

        when(memberRepository.findByGroupIdAndUserIdAndStatusNot(groupId, userId, GroupEnums.MemberStatus.REMOVED))
                .thenReturn(Optional.of(member));

        assertThatThrownBy(() -> groupService.enableOrRotateShareLink(userId, groupId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void unknownShareTokenReturnsNotFound() {
        when(groupRepository.findByShareToken("invalid-token")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> groupService.getPublicSharedGroup("invalid-token"))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void validShareTokenReturnsPrivacySafeReadOnlySummary() {
        UUID groupId = UUID.randomUUID();
        ExpenseGroup group = new ExpenseGroup();
        group.setId(groupId);
        group.setName("Siem Reap Trip");
        group.setCurrencyCode("USD");
        group.setStatus(GroupEnums.GroupStatus.ACTIVE);
        group.setShareToken("valid-share-token-xyz");

        Currency usd = mock(Currency.class);
        when(usd.getSymbol()).thenReturn("$");
        when(usd.getMinorUnitDigits()).thenReturn((short) 2);

        GroupMember guest = new GroupMember();
        guest.setId(UUID.randomUUID());
        guest.setGroupId(groupId);
        guest.setMemberType(GroupEnums.MemberType.GUEST);
        guest.setDisplayName("Dara");
        guest.setEmail("private-email@example.com");
        guest.setPhone("+85512345678");
        guest.setStatus(GroupEnums.MemberStatus.ACTIVE);

        when(groupRepository.findByShareToken("valid-share-token-xyz")).thenReturn(Optional.of(group));
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(usd));
        when(memberRepository.findByGroupIdOrderByCreatedAtAsc(groupId)).thenReturn(List.of(guest));
        when(expenseRepository.findByGroupIdOrderByExpenseDateDescCreatedAtDesc(groupId)).thenReturn(List.of());
        when(splitRepository.findByGroupId(groupId)).thenReturn(List.of());
        when(settlementRepository.findByGroupIdOrderByPaymentDateDescCreatedAtDesc(groupId)).thenReturn(List.of());

        var pub = groupService.getPublicSharedGroup("valid-share-token-xyz");

        assertThat(pub.name()).isEqualTo("Siem Reap Trip");
        assertThat(pub.guestCount()).isEqualTo(1);
        assertThat(pub.balances()).hasSize(1);
        assertThat(pub.balances().get(0).displayName()).isEqualTo("Dara");
    }

    @Test
    void nonOwnerCannotUnarchiveGroup() {
        UUID userId = UUID.randomUUID();
        UUID groupId = UUID.randomUUID();
        GroupMember admin = new GroupMember();
        admin.setUserId(userId);
        admin.setRole(GroupEnums.GroupRole.ADMIN);
        admin.setStatus(GroupEnums.MemberStatus.ACTIVE);

        when(memberRepository.findByGroupIdAndUserIdAndStatusNot(groupId, userId, GroupEnums.MemberStatus.REMOVED))
                .thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> groupService.unarchiveGroup(userId, groupId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }
}
