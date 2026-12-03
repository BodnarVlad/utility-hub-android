package com.example.utilityhub.activities;

import java.math.BigDecimal;
import java.math.RoundingMode;

public enum CurrencyRates {
    USD_EUR("USD → EUR (0,92)", "0.92", "EUR"),
    EUR_USD("EUR → USD (1,09)", "1.09", "USD"),
    USD_UAH("USD → UAH (41,50)", "41.50", "UAH");

    private final String title;
    private final BigDecimal rate;
    private final String currency;

    CurrencyRates(String title, String rate, String currency) {
        this.title = title;
        this.rate = new BigDecimal(rate);
        this.currency = currency;
    }

    public String convert(String input) {
        String amount = input.trim().replace(',', '.');
        if (!amount.matches("(?:[0-9]{1,12}(?:\\.[0-9]{1,4})?|\\.[0-9]{1,4})")) {
            throw new IllegalArgumentException("Введіть невід’ємну суму, наприклад 12,50.");
        }
        BigDecimal result = new BigDecimal(amount).multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return result.toPlainString().replace('.', ',') + " " + currency;
    }

    @Override public String toString() { return title; }
}
