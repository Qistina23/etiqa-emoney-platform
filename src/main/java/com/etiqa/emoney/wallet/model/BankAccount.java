package com.etiqa.emoney.wallet.model;

/**
 * A bank account linked to the eMoney wallet for withdrawals (UC-007).
 *
 * @param id            internal id
 * @param bankName      bank name
 * @param accountNo     full account number (never rendered directly)
 * @param holderName    account holder
 * @param newlyAdded    true if linked recently (treated as higher risk, MUC-003 M4)
 * @param simulateNack  demo flag: bank returns NACK for this account (UC-007 E.4)
 */
public record BankAccount(
        String id,
        String bankName,
        String accountNo,
        String holderName,
        boolean newlyAdded,
        boolean simulateNack) {

    /** Masked number, e.g. "•••• 4417". */
    public String maskedNo() {
        String digits = accountNo.replaceAll("\\s", "");
        return "•••• " + digits.substring(Math.max(0, digits.length() - 4));
    }
}
