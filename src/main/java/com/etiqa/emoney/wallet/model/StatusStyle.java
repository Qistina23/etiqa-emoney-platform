package com.etiqa.emoney.wallet.model;

/**
 * Maps payout / transaction statuses (STD002, STD003) to labels and badge styles.
 */
public final class StatusStyle {

    private StatusStyle() {
    }

    public static String label(String status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case "COMPLETED" -> "Completed";
            case "PENDING" -> "Pending";
            case "APPROVED" -> "Approved";
            case "VALIDATED" -> "Validated";
            case "PENDING_ACTIVATION" -> "Pending Activation";
            case "BLOCKED" -> "Blocked";
            case "FAILED" -> "Failed";
            case "REJECTED" -> "Rejected";
            case "MANUAL_REVIEW" -> "Under Review";
            case "PENDING_INFO" -> "Pending Information";
            default -> status;
        };
    }

    public static String cssClass(String status) {
        if (status == null) {
            return "status-pending";
        }
        return switch (status) {
            case "COMPLETED" -> "status-completed";
            case "BLOCKED", "FAILED", "REJECTED" -> "status-failed";
            case "MANUAL_REVIEW", "PENDING_INFO", "PENDING_ACTIVATION" -> "status-review";
            default -> "status-pending";
        };
    }
}
