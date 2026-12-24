package com.finora.common.currency;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/currencies")
public class CurrencyController {

    private final CurrencyRepository currencyRepository;

    public CurrencyController(CurrencyRepository currencyRepository) {
        this.currencyRepository = currencyRepository;
    }

    @GetMapping
    public List<CurrencyResponse> listCurrencies() {
        return currencyRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(c -> new CurrencyResponse(c.getCode().trim(), c.getName(), c.getSymbol(), c.getMinorUnitDigits()))
                .toList();
    }

    public record CurrencyResponse(String code, String name, String symbol, int minorUnitDigits) {}
}
