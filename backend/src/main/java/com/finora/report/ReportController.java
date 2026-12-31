package com.finora.report;

import com.finora.common.security.AuthenticatedUser;
import com.finora.transaction.TransactionType;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;

@RestController
@RequestMapping("/api/v1")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard/summary")
    public ReportDtos.DashboardSummaryResponse dashboardSummary(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "6") int months
    ) {
        return reportService.getDashboardSummary(currentUser.id(), months);
    }

    @GetMapping("/dashboard/expenses")
    public ReportDtos.DashboardExpenseSummaryResponse dashboardExpenses(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "MONTH") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate
    ) {
        return reportService.getDashboardExpenses(currentUser.id(), period, referenceDate);
    }

    @GetMapping("/reports/monthly")
    public ReportDtos.MonthlyReportResponse monthlyReport(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(defaultValue = "true") boolean comparePrevious
    ) {
        YearMonth now = YearMonth.now();
        return reportService.getMonthlyReport(
                currentUser.id(),
                year != null ? year : now.getYear(),
                month != null ? month : now.getMonthValue(),
                comparePrevious
        );
    }

    @GetMapping("/reports/income")
    public ReportDtos.CategoryReportResponse incomeReport(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return reportService.getCategoryReport(currentUser.id(), TransactionType.INCOME, fromDate, toDate);
    }

    @GetMapping("/reports/expenses")
    public ReportDtos.CategoryReportResponse expenseReport(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return reportService.getCategoryReport(currentUser.id(), TransactionType.EXPENSE, fromDate, toDate);
    }

    @GetMapping("/reports/cash-flow")
    public ReportDtos.CashFlowReportResponse cashFlowReport(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return reportService.getCashFlowReport(currentUser.id(), fromDate, toDate);
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportReport(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "CASH_FLOW") String type,
            @RequestParam(defaultValue = "CSV") String format,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        String filenameBase = "finora-" + type.toLowerCase() + "-" + fromDate + "-to-" + toDate;
        if ("PDF".equalsIgnoreCase(format)) {
            byte[] pdf = reportService.exportPdf(currentUser.id(), type, fromDate, toDate);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filenameBase + ".pdf").build().toString())
                    .body(pdf);
        }
        byte[] csv = reportService.exportCsv(currentUser.id(), type, fromDate, toDate);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filenameBase + ".csv").build().toString())
                .body(csv);
    }
}
