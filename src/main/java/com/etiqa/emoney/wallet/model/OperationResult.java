package com.etiqa.emoney.wallet.model;

/**
 * Outcome of a withdrawal or reinvestment, rendered by transaction-result.html.
 *
 * @param success     true only when funds were actually moved
 * @param status      COMPLETED, FAILED, BLOCKED, MANUAL_REVIEW, REJECTED, PENDING_INFO
 * @param title       headline for the result screen
 * @param message     explanation for the customer
 * @param transaction the recorded transaction (may be null when rejected before creation)
 */
public record OperationResult(
        boolean success,
        String status,
        String title,
        String message,
        WalletTransaction transaction) {

    public String statusClass() {
        return StatusStyle.cssClass(status);
    }

    public String icon() {
        return switch (status) {
            case "COMPLETED" -> "bi-check-circle-fill";
            case "MANUAL_REVIEW", "PENDING_INFO" -> "bi-hourglass-split";
            default -> "bi-x-circle-fill";
        };
    }
}
