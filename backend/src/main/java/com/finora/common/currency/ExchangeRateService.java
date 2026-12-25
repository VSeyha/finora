package com.finora.common.currency;

import com.finora.common.error.FinoraException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ExchangeRateService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRateService.class);
    private static final String OPEN_ER_API_URL = "https://open.er-api.com/v6/latest/USD";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    // Baseline fallback USD rates so offline/dev environments always resolve USD/KHR
    private static final Map<String, BigDecimal> FALLBACK_USD_RATES = Map.of(
            "USD", BigDecimal.ONE,
            "KHR", new BigDecimal("4050.00000000")
    );

    private final ExchangeRateRepository exchangeRateRepository;
    private final CurrencyRepository currencyRepository;
    private final RestClient restClient;
    private final ConcurrentHashMap<String, CachedEntry<RateQuote>> rateCache = new ConcurrentHashMap<>();
    private volatile CachedEntry<Set<String>> activeCurrenciesCache;

    private record CachedEntry<T>(T value, Instant expiresAt) {
        boolean isValid() {
            return Instant.now().isBefore(expiresAt);
        }
    }

    public ExchangeRateService(
            ExchangeRateRepository exchangeRateRepository,
            CurrencyRepository currencyRepository
    ) {
        this.exchangeRateRepository = exchangeRateRepository;
        this.currencyRepository = currencyRepository;
        this.restClient = RestClient.create();
    }

    public record RateQuote(
            String fromCurrency,
            String toCurrency,
            BigDecimal rate,
            LocalDate rateDate,
            String source
    ) {}

    @Transactional(readOnly = true)
    public RateQuote getRate(String fromCode, String toCode, LocalDate date) {
        String from = fromCode.trim().toUpperCase();
        String to = toCode.trim().toUpperCase();
        LocalDate effectiveDate = date != null ? date : LocalDate.now();

        String cacheKey = from + ":" + to + ":" + effectiveDate;
        CachedEntry<RateQuote> cached = rateCache.get(cacheKey);
        if (cached != null && cached.isValid()) {
            return cached.value();
        }

        validateActiveCurrency(from);
        if (!from.equals(to)) {
            validateActiveCurrency(to);
        }

        RateQuote quote = resolveRateQuote(from, to, effectiveDate);
        rateCache.put(cacheKey, new CachedEntry<>(quote, Instant.now().plus(CACHE_TTL)));
        return quote;
    }

    private void validateActiveCurrency(String code) {
        CachedEntry<Set<String>> cached = activeCurrenciesCache;
        if (cached != null && cached.isValid()) {
            if (!cached.value().contains(code)) {
                throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + code);
            }
            return;
        }
        Set<String> active = currencyRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(c -> c.getCode().trim().toUpperCase())
                .collect(Collectors.toUnmodifiableSet());
        if (!active.isEmpty()) {
            activeCurrenciesCache = new CachedEntry<>(active, Instant.now().plus(CACHE_TTL));
            if (!active.contains(code)) {
                throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + code);
            }
            return;
        }
        // Fallback for tests that only stub existsByCodeAndActiveTrue
        if (!currencyRepository.existsByCodeAndActiveTrue(code)) {
            throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + code);
        }
    }

    private RateQuote resolveRateQuote(String from, String to, LocalDate effectiveDate) {
        if (from.equals(to)) {
            return new RateQuote(from, to, BigDecimal.ONE.setScale(MoneyMath.RATE_SCALE, MoneyMath.ROUNDING), effectiveDate, "IDENTITY");
        }

        // 1. Direct DB lookup
        Optional<ExchangeRate> direct = exchangeRateRepository
                .findFirstByFromCurrencyAndToCurrencyAndRateDateLessThanEqualOrderByRateDateDesc(from, to, effectiveDate);
        if (direct.isPresent()) {
            ExchangeRate r = direct.get();
            return new RateQuote(from, to, r.getRate(), r.getRateDate(), r.getSource());
        }

        // 2. Inverse DB lookup
        Optional<ExchangeRate> inverse = exchangeRateRepository
                .findFirstByFromCurrencyAndToCurrencyAndRateDateLessThanEqualOrderByRateDateDesc(to, from, effectiveDate);
        if (inverse.isPresent()) {
            ExchangeRate r = inverse.get();
            BigDecimal invRate = BigDecimal.ONE.divide(r.getRate(), MoneyMath.RATE_SCALE, RoundingMode.HALF_UP);
            return new RateQuote(from, to, invRate, r.getRateDate(), r.getSource());
        }

        // 3. Triangulate via USD (DB first, fallback baseline if DB empty)
        BigDecimal fromPerUsd = usdRateFor(from, effectiveDate);
        BigDecimal toPerUsd = usdRateFor(to, effectiveDate);
        BigDecimal crossRate = toPerUsd.divide(fromPerUsd, MoneyMath.RATE_SCALE, RoundingMode.HALF_UP);
        return new RateQuote(from, to, crossRate, effectiveDate, "TRIANGULATED");
    }

    private BigDecimal usdRateFor(String currency, LocalDate date) {
        if ("USD".equals(currency)) return BigDecimal.ONE;
        return exchangeRateRepository
                .findFirstByFromCurrencyAndToCurrencyAndRateDateLessThanEqualOrderByRateDateDesc("USD", currency, date)
                .map(ExchangeRate::getRate)
                .orElseGet(() -> FALLBACK_USD_RATES.getOrDefault(currency, BigDecimal.ONE));
    }

    /**
     * Daily FX rate sync from free open.er-api.com (no API key required; syncs active currencies: USD, KHR).
     */
    @Scheduled(cron = "0 0 1 * * *", zone = "UTC")
    @Transactional
    public void syncDailyRates() {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = restClient.get()
                    .uri(OPEN_ER_API_URL)
                    .retrieve()
                    .body(Map.class);
            if (body == null || !(body.get("rates") instanceof Map<?, ?> ratesMap)) {
                return;
            }
            LocalDate today = LocalDate.now();
            for (Currency c : currencyRepository.findByActiveTrueOrderByCodeAsc()) {
                String code = c.getCode().trim();
                if ("USD".equals(code)) continue;
                Object raw = ratesMap.get(code);
                if (raw instanceof Number num) {
                    BigDecimal rate = BigDecimal.valueOf(num.doubleValue()).setScale(MoneyMath.RATE_SCALE, MoneyMath.ROUNDING);
                    if (rate.signum() > 0) {
                        ExchangeRate entity = exchangeRateRepository
                                .findByFromCurrencyAndToCurrencyAndRateDateAndSource("USD", code, today, "SYSTEM")
                                .orElseGet(ExchangeRate::new);
                        entity.setFromCurrency("USD");
                        entity.setToCurrency(code);
                        entity.setRateDate(today);
                        entity.setSource("SYSTEM");
                        entity.setRate(rate);
                        exchangeRateRepository.save(entity);
                    }
                }
            }
            rateCache.clear();
            activeCurrenciesCache = null;
            log.info("Synced daily FX rates for active currencies on {}", today);
        } catch (Exception ex) {
            log.warn("Daily FX sync skipped/failed (fallback rates remain active): {}", ex.getMessage());
        }
    }
}
