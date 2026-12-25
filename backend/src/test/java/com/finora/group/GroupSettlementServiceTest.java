package com.finora.group;

import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupSettlementServiceTest {

    @Mock private GroupService groupService;
    @Mock private GroupMemberRepository memberRepository;
    @Mock private GroupSettlementRepository settlementRepository;
    @Mock private GroupSettlementAuditRepository auditRepository;
    @Mock private CurrencyRepository currencyRepository;

    private GroupSettlementService service;

    @BeforeEach
    void setUp() {
        service = new GroupSettlementService(groupService, memberRepository, settlementRepository, auditRepository, currencyRepository);
    }

    @Test
    void blocksDoubleConfirmationOfAlreadyConfirmedSettlement() {
        UUID userId = UUID.randomUUID();
        UUID groupId = UUID.randomUUID();
        UUID settlementId = UUID.randomUUID();

        GroupMember actor = new GroupMember();
        actor.setRole(GroupEnums.GroupRole.OWNER);
        GroupSettlement settlement = new GroupSettlement();
        settlement.setId(settlementId);
        settlement.setGroupId(groupId);
        settlement.setStatus(GroupEnums.SettlementStatus.CONFIRMED);

        when(groupService.requireActiveMember(userId, groupId)).thenReturn(actor);
        when(settlementRepository.findByIdAndGroupId(settlementId, groupId)).thenReturn(Optional.of(settlement));

        assertThatThrownBy(() -> service.confirmSettlement(userId, groupId, settlementId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void allowsOwnerToConfirmSettlementAddressedToGuestMember() {
        UUID ownerUserId = UUID.randomUUID();
        UUID groupId = UUID.randomUUID();
        UUID settlementId = UUID.randomUUID();
        UUID guestMemberId = UUID.randomUUID();

        GroupMember owner = new GroupMember();
        owner.setUserId(ownerUserId);
        owner.setRole(GroupEnums.GroupRole.OWNER);

        GroupMember guest = new GroupMember();
        guest.setId(guestMemberId);
        guest.setMemberType(GroupEnums.MemberType.GUEST);
        guest.setUserId(null);

        GroupSettlement settlement = new GroupSettlement();
        settlement.setId(settlementId);
        settlement.setGroupId(groupId);
        settlement.setToMemberId(guestMemberId);
        settlement.setAmount(new BigDecimal("50.0000"));
        settlement.setStatus(GroupEnums.SettlementStatus.PENDING_CONFIRMATION);

        when(groupService.requireActiveMember(ownerUserId, groupId)).thenReturn(owner);
        when(settlementRepository.findByIdAndGroupId(settlementId, groupId)).thenReturn(Optional.of(settlement));
        when(memberRepository.findByIdAndGroupId(guestMemberId, groupId)).thenReturn(Optional.of(guest));

        service.confirmSettlement(ownerUserId, groupId, settlementId);

        assertThat(settlement.getStatus()).isEqualTo(GroupEnums.SettlementStatus.CONFIRMED);
        assertThat(settlement.getConfirmedByUserId()).isEqualTo(ownerUserId);
        verify(settlementRepository).save(settlement);
        verify(auditRepository).save(any(GroupSettlementAudit.class));
    }

    @Test
    void blocksSenderFromConfirmingSettlementAddressedToAnotherRegisteredMember() {
        UUID senderUserId = UUID.randomUUID();
        UUID receiverUserId = UUID.randomUUID();
        UUID groupId = UUID.randomUUID();
        UUID settlementId = UUID.randomUUID();
        UUID receiverMemberId = UUID.randomUUID();

        GroupMember senderActor = new GroupMember();
        senderActor.setUserId(senderUserId);
        senderActor.setRole(GroupEnums.GroupRole.MEMBER);

        GroupMember receiver = new GroupMember();
        receiver.setId(receiverMemberId);
        receiver.setMemberType(GroupEnums.MemberType.REGISTERED);
        receiver.setUserId(receiverUserId);

        GroupSettlement settlement = new GroupSettlement();
        settlement.setId(settlementId);
        settlement.setGroupId(groupId);
        settlement.setToMemberId(receiverMemberId);
        settlement.setStatus(GroupEnums.SettlementStatus.PENDING_CONFIRMATION);

        when(groupService.requireActiveMember(senderUserId, groupId)).thenReturn(senderActor);
        when(settlementRepository.findByIdAndGroupId(settlementId, groupId)).thenReturn(Optional.of(settlement));
        when(memberRepository.findByIdAndGroupId(receiverMemberId, groupId)).thenReturn(Optional.of(receiver));

        assertThatThrownBy(() -> service.confirmSettlement(senderUserId, groupId, settlementId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }
}
