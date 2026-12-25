package com.finora.admin;

import com.finora.auth.AuthService;
import com.finora.auth.UserInvite;
import com.finora.auth.UserInviteRepository;
import com.finora.common.audit.AuditService;
import com.finora.user.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminInviteServiceTest {

    @Mock private UserInviteRepository userInviteRepository;
    @Mock private AuditService auditService;

    private AdminInviteService service;

    @BeforeEach
    void setUp() {
        service = new AdminInviteService(userInviteRepository, auditService);
    }

    @Test
    void createInviteStoresHashedTokenAndReturnsRawToken() {
        UUID adminId = UUID.randomUUID();
        when(userInviteRepository.save(any(UserInvite.class))).thenAnswer(inv -> {
            UserInvite entity = inv.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        var res = service.createInvite(adminId, new AdminUserDtos.CreateInviteRequest(
                "Guest@Finora.app", UserRole.USER, 24, "Family invite"
        ));

        ArgumentCaptor<UserInvite> captor = ArgumentCaptor.forClass(UserInvite.class);
        verify(userInviteRepository).save(captor.capture());

        assertThat(res.inviteToken()).isNotBlank();
        assertThat(captor.getValue().getTokenHash()).isEqualTo(AuthService.sha256Hex(res.inviteToken()));
        assertThat(captor.getValue().getEmail()).isEqualTo("guest@finora.app");
        assertThat(res.invite().status()).isEqualTo("ACTIVE");
        verify(auditService).record(eq(adminId), eq("USER_INVITE"), any(), eq("ADMIN_CREATE_INVITE"), isNull(), anyMap());
    }

    @Test
    void revokeInviteMarksInviteRevoked() {
        UUID adminId = UUID.randomUUID();
        UUID inviteId = UUID.randomUUID();
        UserInvite inv = new UserInvite();
        inv.setId(inviteId);
        inv.setRole(UserRole.USER);
        inv.setExpiresAt(Instant.now().plusSeconds(3600));

        when(userInviteRepository.findById(inviteId)).thenReturn(Optional.of(inv));
        when(userInviteRepository.save(any(UserInvite.class))).thenAnswer(a -> a.getArgument(0));

        var res = service.revokeInvite(adminId, inviteId);

        assertThat(res.status()).isEqualTo("REVOKED");
        assertThat(res.revokedAt()).isNotNull();
        verify(auditService).record(eq(adminId), eq("USER_INVITE"), eq(inviteId), eq("ADMIN_REVOKE_INVITE"), isNull(), anyMap());
    }
}
