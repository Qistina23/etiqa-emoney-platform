package com.etiqa.emoney.wallet.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * An insurance payout tracked by the customer (UC-005, lifecycle per STD002).
 *
 * @param ref       payout reference
 * @param source    Claim, Surplus Sharing, Cashback Reward, ...
 * @param policyNo  related policy number
 * @param amount    payout amount
 * @param status    PENDING, APPROVED, VALIDATED, COMPLETED, BLOCKED, PENDING_ACTIVATION
 * @param createdAt when the payout was created
 * @param updatedAt last status change
 * @param note      optional message for the customer
 */
public record Payout(
        String ref,
        String source,
        String policyNo,
        BigDecimal amount,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String note) {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    /** Ordered lifecycle used for the tracking timeline. */
    public static final List<String> LIFECYCLE = List.of("PENDING", "APPROVED", "VALIDATED", "COMPLETED");

    public String formattedAmount() {
        return "RM" + Money.format(amount);
    }

    public String formattedCreated() {
        return createdAt.format(DATE);
    }

    public String formattedUpdated() {
        return updatedAt.format(DATE);
    }

    public String statusLabel() {
        return StatusStyle.label(status);
    }

    public String statusClass() {
        return StatusStyle.cssClass(status);
    }

    /** Index of the current step in {@link #LIFECYCLE}; blocked payouts stop after validation. */
    public int stepIndex() {
        return switch (status) {
            case "PENDING" -> 0;
            case "APPROVED" -> 1;
            case "VALIDATED", "BLOCKED", "PENDING_ACTIVATION" -> 2;
            case "COMPLETED" -> 3;
            default -> 0;
        };
    }

    public boolean isTerminalProblem() {
        return "BLOCKED".equals(status) || "PENDING_ACTIVATION".equals(status);
    }
}
