package com.finora.tools;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tools")
public class LoanCalculatorController {

    private final LoanCalculatorService loanCalculatorService;

    public LoanCalculatorController(LoanCalculatorService loanCalculatorService) {
        this.loanCalculatorService = loanCalculatorService;
    }

    @PostMapping("/loan-calculator")
    public LoanCalculatorService.LoanCalculationResponse calculate(
            @Valid @RequestBody LoanCalculatorService.LoanCalculationRequest request
    ) {
        return loanCalculatorService.calculate(request);
    }

    @PostMapping("/loan-affordability")
    public LoanCalculatorService.LoanAffordabilityResponse assessAffordability(
            @Valid @RequestBody LoanCalculatorService.LoanAffordabilityRequest request
    ) {
        return loanCalculatorService.assessAffordability(request);
    }
}
