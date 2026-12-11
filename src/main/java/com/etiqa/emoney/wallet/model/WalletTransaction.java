package com.etiqa.emoney.wallet.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * A movement in the customer's eMoney wallet (UC-005 transaction history).
 *
 * @param ref         reference number shown to the customer
 * @param type        PAYOUT, WITHDRAW, REINVEST or DONATE
 * @param description short human-readable description
 * @param dateTime    when the transaction was created
 * @param amount      signed amount (credit positive, debit negative)
 * @param status      COMPLETED, PENDING, FAILED, BLOCKED, MANUAL_REVIEW, PENDING_INFO
 * @param counterparty bank account / product / source involved
 */
public record WalletTransaction(
        String ref,
        String type,
        String description,
        LocalDateTime dateTime,
        BigDecimal amount,
        String status,
        String counterparty) {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);

    public String formattedDate() {
        return dateTime.format(DATE);
    }

    public String formattedDateTime() {
        return dateTime.format(DATE_TIME);
    }

    public String formattedAmount() {
        return Money.signed(amount);
    }

    public boolean isCredit() {
        return amount.signum() > 0;
    }

    public String typeLabel() {
        return switch (type) {
            case "PAYOUT" -> "Payout Credit";
            case "WITHDRAW" -> "Withdrawal";
            case "REINVEST" -> "Reinvestment";
            case "DONATE" -> "Donation";
            default -> type;
        };
    }

    public String icon() {
        return switch (type) {
            case "PAYOUT" -> "bi-arrow-down-left-circle";
            case "WITHDRAW" -> "bi-credit-card";
            case "REINVEST" -> "bi-currency-dollar";
            case "DONATE" -> "bi-heart";
            default -> "bi-circle";
        };
    }

    public String statusLabel() {
        return StatusStyle.label(status);
    }

    public String statusClass() {
        return StatusStyle.cssClass(status);
    }
}
