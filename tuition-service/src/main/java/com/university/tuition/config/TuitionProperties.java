package com.university.tuition.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.tuition")
public class TuitionProperties {

    private long pricePerCredit = 500_000L;
    private String currency = "VND";

    public long getPricePerCredit() {
        return pricePerCredit;
    }

    public void setPricePerCredit(long pricePerCredit) {
        if (pricePerCredit <= 0) {
            throw new IllegalArgumentException("pricePerCredit must be positive");
        }
        this.pricePerCredit = pricePerCredit;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }
}
