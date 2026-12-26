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
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final CurrencyRepository currencyRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final DefaultCategorySeeder defaultCategorySeeder;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public AdminUserService(
            UserRepository userRepository,
            CurrencyRepository currencyRepository,
            RefreshTokenRepository refreshTokenRepository,
            DefaultCategorySeeder defaultCategorySeeder,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            JdbcTemplate jdbcTemplate
    ) {
        this.userRepository = userRepository;
        this.currencyRepository = currencyRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.defaultCategorySeeder = defaultCategorySeeder;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public AdminUserDtos.AdminUsersPageResponse listUsers(
            String q,
            UserStatus status,
            UserRole role,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.desc("createdAt")));

        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<User> result = userRepository.findAll(spec, pageable);
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus(UserStatus.ACTIVE);
        long pendingUsers = userRepository.countByStatus(UserStatus.PENDING);
        long deactivatedUsers = userRepository.countByStatus(UserStatus.DEACTIVATED);
        long adminUsers = userRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE);

        return new AdminUserDtos.AdminUsersPageResponse(
                totalUsers,
                activeUsers,
                pendingUsers,
                deactivatedUsers,
                adminUsers,
                result.getContent().stream().map(AdminUserDtos.AdminUserSummary::from).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional
    public AdminUserDtos.AdminUserSummary createUser(UUID adminId, AdminUserDtos.AdminCreateUserRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (normalizedEmail.length() < 2 || normalizedEmail.length() > 255) {
            throw FinoraException.badRequest("invalid-username", "Username must be between 2 and 255 characters.");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw FinoraException.conflict("email-already-exists", "An account with this username already exists.");
        }

        String baseCurrency = (request.baseCurrencyCode() == null || request.baseCurrencyCode().isBlank())
                ? "USD"
                : request.baseCurrencyCode().trim().toUpperCase();
        if (!currencyRepository.existsByCodeAndActiveTrue(baseCurrency)) {
            throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + baseCurrency);
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setStatus(UserStatus.ACTIVE);
        user.setBaseCurrencyCode(baseCurrency);
        user = userRepository.save(user);

        defaultCategorySeeder.seedForUser(user.getId());

        auditService.record(adminId, "USER", user.getId(), "ADMIN_CREATE_USER", null, Map.of(
                "email", user.getEmail(),
                "role", user.getRole().name()
        ));
        return AdminUserDtos.AdminUserSummary.from(user);
    }

    @Transactional
    public AdminUserDtos.AdminUserSummary approveUser(UUID adminId, UUID targetUserId) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        if (target.getStatus() == UserStatus.ACTIVE) {
            return AdminUserDtos.AdminUserSummary.from(target);
        }
        UserStatus previous = target.getStatus();
        target.setStatus(UserStatus.ACTIVE);
        target.setDeactivatedAt(null);
        target = userRepository.save(target);

        auditService.record(adminId, "USER", targetUserId, "ADMIN_APPROVE_USER",
                Map.of("status", previous.name()),
                Map.of("status", UserStatus.ACTIVE.name()));
        return AdminUserDtos.AdminUserSummary.from(target);
    }

    @Transactional
    public AdminUserDtos.AdminUserSummary rejectUser(UUID adminId, UUID targetUserId) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        if (adminId.equals(targetUserId)) {
            throw FinoraException.conflict("cannot-reject-self", "You cannot reject your own admin account.");
        }
        UserStatus previous = target.getStatus();
        target.setStatus(UserStatus.REJECTED);
        target.setDeactivatedAt(Instant.now());
        target = userRepository.save(target);
        refreshTokenRepository.revokeAllByUserId(targetUserId, Instant.now());

        auditService.record(adminId, "USER", targetUserId, "ADMIN_REJECT_USER",
                Map.of("status", previous.name()),
                Map.of("status", UserStatus.REJECTED.name()));
        return AdminUserDtos.AdminUserSummary.from(target);
    }

    @Transactional
    public AdminUserDtos.AdminUserSummary updateStatus(UUID adminId, UUID targetUserId, UserStatus newStatus) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));

        if (adminId.equals(targetUserId) && newStatus == UserStatus.DEACTIVATED) {
            throw FinoraException.conflict("cannot-deactivate-self", "You cannot deactivate your own admin account.");
        }

        if (target.getRole() == UserRole.ADMIN
                && target.getStatus() == UserStatus.ACTIVE
                && newStatus == UserStatus.DEACTIVATED
                && userRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw FinoraException.conflict("last-admin-guard", "Cannot deactivate the last active system administrator.");
        }

        UserStatus previous = target.getStatus();
        target.setStatus(newStatus);
        target.setDeactivatedAt(newStatus == UserStatus.DEACTIVATED ? Instant.now() : null);
        target = userRepository.save(target);

        if (newStatus == UserStatus.DEACTIVATED) {
            refreshTokenRepository.revokeAllByUserId(targetUserId, Instant.now());
        }

        auditService.record(adminId, "USER", targetUserId, "ADMIN_UPDATE_STATUS",
                Map.of("status", previous.name()),
                Map.of("status", newStatus.name()));
        return AdminUserDtos.AdminUserSummary.from(target);
    }

    @Transactional
    public AdminUserDtos.AdminUserSummary updateRole(UUID adminId, UUID targetUserId, UserRole newRole) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));

        if (adminId.equals(targetUserId) && newRole != UserRole.ADMIN) {
            throw FinoraException.conflict("cannot-demote-self", "You cannot remove your own ADMIN role.");
        }

        if (target.getRole() == UserRole.ADMIN
                && newRole != UserRole.ADMIN
                && userRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw FinoraException.conflict("last-admin-guard", "Cannot demote the last active system administrator.");
        }

        UserRole previous = target.getRole();
        target.setRole(newRole);
        target = userRepository.save(target);

        auditService.record(adminId, "USER", targetUserId, "ADMIN_UPDATE_ROLE",
                Map.of("role", previous.name()),
                Map.of("role", newRole.name()));
        return AdminUserDtos.AdminUserSummary.from(target);
    }

    @Transactional
    public void deleteUser(UUID adminId, UUID targetUserId) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));

        if (adminId.equals(targetUserId)) {
            throw FinoraException.conflict("cannot-delete-self", "You cannot delete your own admin account.");
        }

        if (target.getRole() == UserRole.ADMIN
                && target.getStatus() == UserStatus.ACTIVE
                && userRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw FinoraException.conflict("last-admin-guard", "Cannot delete the last active system administrator.");
        }

        String deletedEmail = target.getEmail();
        String deletedRole = target.getRole().name();

        // Remove all user-owned records in strict child-to-parent foreign-key order
        jdbcTemplate.update("DELETE FROM receipts WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM transactions WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM budget_alert_logs WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM budget_categories WHERE budget_id IN (SELECT id FROM budgets WHERE user_id = ?)", targetUserId);
        jdbcTemplate.update("DELETE FROM budgets WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM recurring_executions WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM recurring_rules WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM savings_contributions WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM savings_goals WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM transfers WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM accounts WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM categories WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM notifications WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM notification_preferences WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM refresh_tokens WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM password_reset_tokens WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("UPDATE user_invites SET used_by = NULL WHERE used_by = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM user_invites WHERE created_by = ?", targetUserId);
        // Clean up Group Expense Sharing references cleanly
        jdbcTemplate.update("DELETE FROM fn_group_expense_audits WHERE action_by_user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM fn_group_settlement_audits WHERE action_by_user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM fn_group_invitations WHERE invited_by_user_id = ? OR invited_user_id = ?", targetUserId, targetUserId);
        jdbcTemplate.update("UPDATE fn_group_members SET member_type = 'GUEST', user_id = NULL, status = 'REMOVED' WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("UPDATE fn_group_members SET invited_by_user_id = NULL WHERE invited_by_user_id = ?", targetUserId);
        jdbcTemplate.update("UPDATE fn_group_settlements SET confirmed_by_user_id = NULL WHERE confirmed_by_user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM fn_group_settlements WHERE recorded_by_user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM fn_group_expenses WHERE created_by = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM fn_groups WHERE created_by = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM audit_logs WHERE user_id = ?", targetUserId);
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", targetUserId);

        auditService.record(adminId, "USER", targetUserId, "ADMIN_DELETE_USER",
                Map.of("email", deletedEmail, "role", deletedRole), null);
    }
}
