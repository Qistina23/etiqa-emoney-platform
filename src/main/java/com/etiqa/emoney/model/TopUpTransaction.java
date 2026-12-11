package com.etiqa.emoney.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class TopUpTransaction {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy, HH:mm", Locale.ENGLISH);

    private final String ref;
    private final BigDecimal amount;
    private final String cardLabel;
    private final LocalDateTime createdAt;
    private final String status;

    public TopUpTransaction(String ref, BigDecimal amount, String cardLabel, LocalDateTime createdAt, String status) {
        this.ref = ref;
        this.amount = amount;
        this.cardLabel = cardLabel;
        this.createdAt = createdAt;
        this.status = status;
    }

    public String getRef() { return ref; }
    public BigDecimal getAmount() { return amount; }
    public String getCardLabel() { return cardLabel; }
    public String getStatus() { return status; }
    public String getDate() { return createdAt.format(FMT); }
}
