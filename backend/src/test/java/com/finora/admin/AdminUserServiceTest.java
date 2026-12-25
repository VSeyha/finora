package com.finora.admin;

import com.finora.auth.RefreshTokenRepository;
import com.finora.category.DefaultCategorySeeder;
import com.finora.common.audit.AuditService;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import com.finora.user.User;
import com.finora.user.UserRepository;
import com.finora.user.UserRole;
import com.finora.user.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private DefaultCategorySeeder defaultCategorySeeder;
    @Mock private AuditService auditService;
    @Mock private JdbcTemplate jdbcTemplate;

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(
                userRepository, currencyRepository, refreshTokenRepository,
                defaultCategorySeeder, Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8(),
                auditService, jdbcTemplate
        );
    }

    @Test
    void preventsAdminFromDeactivatingSelf() {
        UUID adminId = UUID.randomUUID();
        User admin = new User();
        admin.setId(adminId);
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.updateStatus(adminId, adminId, UserStatus.DEACTIVATED))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void deactivatingStandardUserRevokesTokensAndRecordsAudit() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = new User();
        target.setId(targetId);
        target.setFullName("Demo User");
        target.setEmail("demo@finora.app");
        target.setRole(UserRole.USER);
        target.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.updateStatus(adminId, targetId, UserStatus.DEACTIVATED);

        assertThat(res.status()).isEqualTo(UserStatus.DEACTIVATED);
        assertThat(res.deactivatedAt()).isNotNull();
        verify(refreshTokenRepository).revokeAllByUserId(eq(targetId), any());
        verify(auditService).record(eq(adminId), eq("USER"), eq(targetId), eq("ADMIN_UPDATE_STATUS"), anyMap(), anyMap());
    }

    @Test
    void preventsDemotingLastActiveAdmin() {
        UUID adminId = UUID.randomUUID();
        UUID otherAdminId = UUID.randomUUID();
        User otherAdmin = new User();
        otherAdmin.setId(otherAdminId);
        otherAdmin.setRole(UserRole.ADMIN);
        otherAdmin.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(otherAdminId)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE)).thenReturn(1L);

        assertThatThrownBy(() -> service.updateRole(adminId, otherAdminId, UserRole.USER))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void approveUserActivatesPendingAccountAndAudits() {
        UUID adminId = UUID.randomUUID();
        UUID pendingId = UUID.randomUUID();
        User pending = new User();
        pending.setId(pendingId);
        pending.setFullName("Pending User");
        pending.setEmail("pending@finora.app");
        pending.setRole(UserRole.USER);
        pending.setStatus(UserStatus.PENDING);

        when(userRepository.findById(pendingId)).thenReturn(Optional.of(pending));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.approveUser(adminId, pendingId);

        assertThat(res.status()).isEqualTo(UserStatus.ACTIVE);
        verify(auditService).record(eq(adminId), eq("USER"), eq(pendingId), eq("ADMIN_APPROVE_USER"), anyMap(), anyMap());
    }

    @Test
    void rejectUserDeclinesPendingAccountAndRevokesTokens() {
        UUID adminId = UUID.randomUUID();
        UUID pendingId = UUID.randomUUID();
        User pending = new User();
        pending.setId(pendingId);
        pending.setFullName("Pending User");
        pending.setEmail("pending@finora.app");
        pending.setRole(UserRole.USER);
        pending.setStatus(UserStatus.PENDING);

        when(userRepository.findById(pendingId)).thenReturn(Optional.of(pending));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.rejectUser(adminId, pendingId);

        assertThat(res.status()).isEqualTo(UserStatus.REJECTED);
        verify(refreshTokenRepository).revokeAllByUserId(eq(pendingId), any());
        verify(auditService).record(eq(adminId), eq("USER"), eq(pendingId), eq("ADMIN_REJECT_USER"), anyMap(), anyMap());
    }

    @Test
    void preventsAdminFromDeletingSelf() {
        UUID adminId = UUID.randomUUID();
        User admin = new User();
        admin.setId(adminId);
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.deleteUser(adminId, adminId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void deleteUserCleansOwnedRecordsDeletesUserAndAudits() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = new User();
        target.setId(targetId);
        target.setEmail("remove@finora.app");
        target.setRole(UserRole.USER);
        target.setStatus(UserStatus.PENDING);

        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));

        service.deleteUser(adminId, targetId);

        verify(jdbcTemplate, atLeast(10)).update(anyString(), eq(targetId));
        verify(userRepository).delete(target);
        verify(userRepository).flush();
        verify(auditService).record(eq(adminId), eq("USER"), eq(targetId), eq("ADMIN_DELETE_USER"), anyMap(), isNull());
    }
}
