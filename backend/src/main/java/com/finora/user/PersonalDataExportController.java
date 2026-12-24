package com.finora.user;

import com.finora.account.AccountService;
import com.finora.budget.BudgetService;
import com.finora.category.CategoryService;
import com.finora.common.security.AuthenticatedUser;
import com.finora.recurring.RecurringService;
import com.finora.savings.SavingsService;
import com.finora.transaction.TransactionService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FR-12-001: Export all personal financial data strictly scoped to the authenticated user.
 */
@RestController
@RequestMapping("/api/v1/users/me")
public class PersonalDataExportController {

    private final UserService userService;
    private final AccountService accountService;
    private final CategoryService categoryService;
    private final TransactionService transactionService;
    private final BudgetService budgetService;
    private final SavingsService savingsService;
    private final RecurringService recurringService;

    public PersonalDataExportController(
            UserService userService,
            AccountService accountService,
            CategoryService categoryService,
            TransactionService transactionService,
            BudgetService budgetService,
            SavingsService savingsService,
            RecurringService recurringService
    ) {
        this.userService = userService;
        this.accountService = accountService;
        this.categoryService = categoryService;
        this.transactionService = transactionService;
        this.budgetService = budgetService;
        this.savingsService = savingsService;
        this.recurringService = recurringService;
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> exportPersonalData(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        var uid = currentUser.id();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("exportedAt", Instant.now().toString());
        payload.put("profile", userService.getProfile(uid));
        payload.put("accounts", accountService.listAccounts(uid, true));
        payload.put("categories", categoryService.listCategories(uid, null, true));
        payload.put("transactions", transactionService.listTransactions(uid, null, 0, 100).content());
        payload.put("budgets", budgetService.listBudgets(uid, true));
        payload.put("savingsGoals", savingsService.listGoals(uid));
        payload.put("recurringRules", recurringService.listRules(uid, null));

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("finora-personal-data-export.json").build().toString())
                .body(payload);
    }
}
