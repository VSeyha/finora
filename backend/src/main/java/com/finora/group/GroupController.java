package com.finora.group;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups")
public class GroupController {

    private final GroupService groupService;
    private final GroupExpenseService expenseService;
    private final GroupSettlementService settlementService;

    public GroupController(
            GroupService groupService,
            GroupExpenseService expenseService,
            GroupSettlementService settlementService
    ) {
        this.groupService = groupService;
        this.expenseService = expenseService;
        this.settlementService = settlementService;
    }

    // --- Group Lifecycle & Personal Integration Summary ---

    @GetMapping
    public List<GroupDtos.GroupListItem> listGroups(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return groupService.listMyGroups(user.id(), includeArchived);
    }

    @GetMapping("/me/summary")
    public GroupDtos.PersonalGroupSummaryResponse getMyPersonalSummary(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return groupService.getMyPersonalSummary(user.id());
    }

    @PostMapping
    public ResponseEntity<GroupDtos.GroupDetailResponse> createGroup(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody GroupDtos.CreateGroupRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupService.createGroup(user.id(), request));
    }

    @GetMapping("/{groupId}")
    public GroupDtos.GroupDetailResponse getGroup(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId
    ) {
        return groupService.getGroupDetail(user.id(), groupId);
    }

    @PatchMapping("/{groupId}")
    public GroupDtos.GroupDetailResponse updateGroup(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @Valid @RequestBody GroupDtos.UpdateGroupRequest request
    ) {
        return groupService.updateGroup(user.id(), groupId, request);
    }

    @PostMapping("/{groupId}/archive")
    public GroupDtos.GroupDetailResponse archiveGroup(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId
    ) {
        return groupService.archiveGroup(user.id(), groupId);
    }

    @PostMapping("/{groupId}/unarchive")
    public GroupDtos.GroupDetailResponse unarchiveGroup(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId
    ) {
        return groupService.unarchiveGroup(user.id(), groupId);
    }

    @PostMapping("/{groupId}/share-link")
    public GroupDtos.GroupDetailResponse enableOrRotateShareLink(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId
    ) {
        return groupService.enableOrRotateShareLink(user.id(), groupId);
    }

    @DeleteMapping("/{groupId}/share-link")
    public GroupDtos.GroupDetailResponse disableShareLink(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId
    ) {
        return groupService.disableShareLink(user.id(), groupId);
    }

    // --- Registered Members, Invitations & Guests ---

    @PostMapping("/{groupId}/invitations")
    public ResponseEntity<GroupDtos.InvitationResponse> inviteMember(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @Valid @RequestBody GroupDtos.InviteMemberRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupService.inviteMember(user.id(), groupId, request));
    }

    @GetMapping("/invitations/me")
    public List<GroupDtos.InvitationResponse> listMyInvitations(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return groupService.listMyPendingInvitations(user.id());
    }

    @PostMapping("/invitations/{invitationId}/accept")
    public GroupDtos.GroupDetailResponse acceptInvitation(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID invitationId
    ) {
        return groupService.acceptInvitation(user.id(), invitationId);
    }

    @PostMapping("/invitations/{invitationId}/reject")
    public ResponseEntity<Void> rejectInvitation(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID invitationId
    ) {
        groupService.rejectInvitation(user.id(), invitationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{groupId}/invitations/{invitationId}/cancel")
    public ResponseEntity<Void> cancelInvitation(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID invitationId
    ) {
        groupService.cancelInvitation(user.id(), groupId, invitationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{groupId}/guests")
    public ResponseEntity<GroupDtos.MemberResponse> addGuest(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @Valid @RequestBody GroupDtos.AddGuestRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groupService.addGuest(user.id(), groupId, request));
    }

    @GetMapping("/claimable-guests")
    public List<GroupDtos.ClaimableGuestResponse> listClaimableGuests(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return groupService.listClaimableGuests(user.id());
    }

    @PostMapping("/{groupId}/members/{memberId}/claim")
    public GroupDtos.GroupDetailResponse claimGuest(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID memberId
    ) {
        return groupService.claimGuestMembership(user.id(), groupId, memberId);
    }

    @PatchMapping("/{groupId}/members/{memberId}/role")
    public GroupDtos.MemberResponse updateMemberRole(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID memberId,
            @Valid @RequestBody GroupDtos.UpdateMemberRoleRequest request
    ) {
        return groupService.updateMemberRole(user.id(), groupId, memberId, request.role());
    }

    @DeleteMapping("/{groupId}/members/{memberId}")
    public ResponseEntity<Void> removeMember(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID memberId
    ) {
        groupService.removeMember(user.id(), groupId, memberId);
        return ResponseEntity.noContent().build();
    }

    // --- Shared Expenses ---

    @PostMapping("/{groupId}/expenses")
    public ResponseEntity<GroupDtos.GroupDetailResponse> createExpense(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @Valid @RequestBody GroupDtos.CreateExpenseRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(expenseService.createExpense(user.id(), groupId, request));
    }

    @PutMapping("/{groupId}/expenses/{expenseId}")
    public GroupDtos.GroupDetailResponse updateExpense(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID expenseId,
            @Valid @RequestBody GroupDtos.CreateExpenseRequest request
    ) {
        return expenseService.updateExpense(user.id(), groupId, expenseId, request);
    }

    @PostMapping("/{groupId}/expenses/{expenseId}/cancel")
    public GroupDtos.GroupDetailResponse cancelExpense(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID expenseId,
            @RequestBody(required = false) GroupDtos.CancelReasonRequest body
    ) {
        return expenseService.cancelExpense(user.id(), groupId, expenseId, body != null ? body.reason() : null);
    }

    // --- Manual Settlements ---

    @PostMapping("/{groupId}/settlements")
    public ResponseEntity<GroupDtos.GroupDetailResponse> recordSettlement(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @Valid @RequestBody GroupDtos.CreateSettlementRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(settlementService.recordSettlement(user.id(), groupId, request));
    }

    @PostMapping("/{groupId}/settlements/{settlementId}/confirm")
    public GroupDtos.GroupDetailResponse confirmSettlement(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID settlementId
    ) {
        return settlementService.confirmSettlement(user.id(), groupId, settlementId);
    }

    @PostMapping("/{groupId}/settlements/{settlementId}/reject")
    public GroupDtos.GroupDetailResponse rejectSettlement(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID settlementId,
            @RequestBody(required = false) GroupDtos.CancelReasonRequest body
    ) {
        return settlementService.rejectSettlement(user.id(), groupId, settlementId, body != null ? body.reason() : null);
    }

    @PostMapping("/{groupId}/settlements/{settlementId}/cancel")
    public GroupDtos.GroupDetailResponse cancelSettlement(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @PathVariable UUID settlementId,
            @RequestBody(required = false) GroupDtos.CancelReasonRequest body
    ) {
        return settlementService.cancelSettlement(user.id(), groupId, settlementId, body != null ? body.reason() : null);
    }
}
