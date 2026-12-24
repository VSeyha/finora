package com.finora.common.currency;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/currencies")
public class CurrencyController {

    private final CurrencyRepository currencyRepository;
    private final ExchangeRateService exchangeRateService;

    public CurrencyController(CurrencyRepository currencyRepository, ExchangeRateService exchangeRateService) {
        this.currencyRepository = currencyRepository;
        this.exchangeRateService = exchangeRateService;
    }

    @GetMapping
    public List<CurrencyResponse> listCurrencies() {
        return currencyRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(c -> new CurrencyResponse(c.getCode().trim(), c.getName(), c.getSymbol(), c.getMinorUnitDigits()))
                .toList();
    }

    @GetMapping("/rates")
    public RateResponse getRate(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        ExchangeRateService.RateQuote quote = exchangeRateService.getRate(from, to, date);
        return new RateResponse(
                quote.fromCurrency(),
                quote.toCurrency(),
                quote.rate().toPlainString(),
                quote.rateDate(),
                quote.source()
        );
    }

    public record CurrencyResponse(String code, String name, String symbol, int minorUnitDigits) {}
    public record RateResponse(String fromCurrency, String toCurrency, String rate, LocalDate rateDate, String source) {}
}
