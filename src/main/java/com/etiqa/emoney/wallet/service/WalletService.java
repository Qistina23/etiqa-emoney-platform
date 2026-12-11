package com.etiqa.emoney.wallet.service;

import com.etiqa.emoney.wallet.model.BankAccount;
import com.etiqa.emoney.wallet.model.Money;
import com.etiqa.emoney.wallet.model.OperationResult;
import com.etiqa.emoney.wallet.model.Payout;
import com.etiqa.emoney.wallet.model.ReinvestProduct;
import com.etiqa.emoney.wallet.model.WalletTransaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * In-memory wallet service for the Phase 1 demo.
 *
 * Covers:
 *  - UC-005 View Wallet & Payout Status (balance, payouts, filtered history)
 *  - UC-007 Withdraw Funds to Bank (balance check, screening, limits, bank ACK/NACK)
 *  - UC-008 Reinvest Funds (balance check, eligibility, screening, debit)
 *  - UC-009 Validate Reinvestment Eligibility (product eligibility outcome)
 *  - UC-010 / UC-011 simplified fraud screening and transaction limits
 *  - UC-014 every action is written to the audit log
 *
 * All mutating methods are synchronized so concurrent requests cannot
 * double-debit the wallet (SRS 2.4 d, DC-007).
 *
 * The bean is named explicitly so it can live next to the Top Up module's
 * com.etiqa.emoney.service.WalletService without a bean-name conflict.
 */
@Service("payoutWalletService")
public class WalletService {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    // ---- Limit policy (UC-011) ----
    public static final BigDecimal MIN_WITHDRAWAL = new BigDecimal("10.00");
    public static final BigDecimal WITHDRAW_PER_TX_LIMIT = new BigDecimal("1000.00");
    public static final BigDecimal DAILY_OUTFLOW_LIMIT = new BigDecimal("1500.00");
    private static final BigDecimal NEAR_LIMIT_RATIO = new BigDecimal("0.80");

    // ---- Fraud rules (UC-010, MUC-002, MUC-003) ----
    private static final BigDecimal NEW_ACCOUNT_REVIEW_THRESHOLD = new BigDecimal("500.00");
    private static final int MAX_OUTFLOWS_PER_10_MIN = 5;

    private BigDecimal balance = new BigDecimal("1250.86");
    private final List<WalletTransaction> transactions = new ArrayList<>();
    private final List<Payout> payouts = new ArrayList<>();
    private final List<BankAccount> bankAccounts = new ArrayList<>();
    private final List<ReinvestProduct> products = new ArrayList<>();

    public WalletService() {
        seed();
    }

    // =====================================================================
    // UC-005  View Wallet & Payout Status
    // =====================================================================

    public synchronized BigDecimal getBalance() {
        return balance;
    }

    public String getFormattedBalance() {
        return Money.format(getBalance());
    }

    public synchronized BigDecimal getPendingPayoutTotal() {
        return payouts.stream()
                .filter(p -> !"COMPLETED".equals(p.status()) && !"BLOCKED".equals(p.status()))
                .map(Payout::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Payouts filtered by status ("ALL" or a status code), newest first. */
    public synchronized List<Payout> getPayouts(String status) {
        return payouts.stream()
                .filter(p -> status == null || status.isBlank() || "ALL".equals(status)
                        || matchesPayoutGroup(p.status(), status))
                .sorted(Comparator.comparing(Payout::createdAt).reversed())
                .toList();
    }

    public synchronized Optional<Payout> findPayout(String ref) {
        return payouts.stream().filter(p -> p.ref().equals(ref)).findFirst();
    }

    /** Transaction history filtered by type and date range (UC-005 A.1), newest first. */
    public synchronized List<WalletTransaction> getTransactions(String type, LocalDate from, LocalDate to) {
        return transactions.stream()
                .filter(t -> type == null || type.isBlank() || "ALL".equals(type) || t.type().equals(type))
                .filter(t -> from == null || !t.dateTime().toLocalDate().isBefore(from))
                .filter(t -> to == null || !t.dateTime().toLocalDate().isAfter(to))
                .sorted(Comparator.comparing(WalletTransaction::dateTime).reversed())
                .toList();
    }

    public synchronized List<WalletTransaction> getRecentTransactions(int limit) {
        return getTransactions(null, null, null).stream().limit(limit).toList();
    }

    public synchronized Optional<WalletTransaction> findTransaction(String ref) {
        return transactions.stream().filter(t -> t.ref().equals(ref)).findFirst();
    }

    // =====================================================================
    // UC-007  Withdraw Funds to Bank
    // =====================================================================

    public List<BankAccount> getBankAccounts() {
        return List.copyOf(bankAccounts);
    }

    public Optional<BankAccount> findBankAccount(String id) {
        return bankAccounts.stream().filter(b -> b.id().equals(id)).findFirst();
    }

    /**
     * Form-level validation before 2FA: amount, balance (E.1) and limits (E.3).
     *
     * @return error message, or null when the request may continue to OTP
     */
    public synchronized String precheckWithdrawal(String bankId, BigDecimal amount) {
        if (findBankAccount(bankId).isEmpty()) {
            return "Please select a linked bank account.";
        }
        if (amount == null || amount.compareTo(MIN_WITHDRAWAL) < 0) {
            return "Minimum withdrawal amount is RM" + Money.format(MIN_WITHDRAWAL) + ".";
        }
        if (amount.scale() > 2) {
            return "Amount can have at most 2 decimal places.";
        }
        if (amount.compareTo(balance) > 0) {
            return "Insufficient balance. Your available balance is RM" + Money.format(balance) + ".";
        }
        return checkLimits(amount);
    }

    /** Near-limit warning (UC-011 A.1), or null. */
    public String nearLimitWarning(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        BigDecimal threshold = WITHDRAW_PER_TX_LIMIT.multiply(NEAR_LIMIT_RATIO);
        BigDecimal remaining = remainingDailyLimit().subtract(amount);
        if (amount.compareTo(threshold) >= 0 || remaining.compareTo(new BigDecimal("200")) < 0) {
            return "You are close to your transaction limit. Remaining daily limit after this: RM"
                    + Money.format(remaining.max(BigDecimal.ZERO)) + ".";
        }
        return null;
    }

    public synchronized BigDecimal remainingDailyLimit() {
        return DAILY_OUTFLOW_LIMIT.subtract(todaysOutflow()).max(BigDecimal.ZERO);
    }

    /**
     * Executes the withdrawal after successful 2FA, following UC-007 normal flow:
     * balance → fraud/AML → limits → bank → debit → notify → audit.
     */
    public synchronized OperationResult withdraw(String bankId, BigDecimal amount) {
        BankAccount bank = findBankAccount(bankId).orElse(null);
        if (bank == null) {
            return new OperationResult(false, "REJECTED", "Withdrawal rejected",
                    "The selected bank account is no longer linked to your wallet.", null);
        }
        String dest = bank.bankName() + " " + bank.maskedNo();

        // E.1 Insufficient balance (re-checked: balance may have changed since the form)
        if (amount.compareTo(balance) > 0) {
            audit("WITHDRAW", "REJECTED insufficient balance amount=" + amount);
            return new OperationResult(false, "REJECTED", "Insufficient balance",
                    "Your available balance is RM" + Money.format(balance) + ".", null);
        }

        // UC-010 Fraud & AML screening
        String fraud = screen("WITHDRAW", amount, bank);
        if ("BLOCKED".equals(fraud)) {
            WalletTransaction tx = record("WITHDRAW", "Withdrawal to " + bank.bankName(), amount.negate(), "BLOCKED", dest);
            audit("WITHDRAW", "BLOCKED by fraud screening ref=" + tx.ref());
            return new OperationResult(false, "BLOCKED", "Withdrawal blocked",
                    "This request was blocked by our security checks because of unusual activity. "
                            + "Our Finance team has been alerted. Your balance was not deducted.", tx);
        }
        if ("MANUAL_REVIEW".equals(fraud)) {
            WalletTransaction tx = record("WITHDRAW", "Withdrawal to " + bank.bankName(), amount.negate(), "MANUAL_REVIEW", dest);
            audit("WITHDRAW", "MANUAL_REVIEW new bank account ref=" + tx.ref());
            return new OperationResult(false, "MANUAL_REVIEW", "Withdrawal under review",
                    "Withdrawals above RM" + Money.format(NEW_ACCOUNT_REVIEW_THRESHOLD)
                            + " to a newly linked bank account need a quick manual review. "
                            + "We will notify you once it is processed. Your balance was not deducted.", tx);
        }

        // UC-011 Transaction limits
        String limitError = checkLimits(amount);
        if (limitError != null) {
            audit("WITHDRAW", "REJECTED limit exceeded amount=" + amount);
            return new OperationResult(false, "REJECTED", "Transaction limit exceeded", limitError, null);
        }

        // Bank system ACK / NACK (E.4)
        if (bank.simulateNack()) {
            WalletTransaction tx = record("WITHDRAW", "Withdrawal to " + bank.bankName(), amount.negate(), "FAILED", dest);
            audit("WITHDRAW", "FAILED bank NACK ref=" + tx.ref());
            return new OperationResult(false, "FAILED", "Bank transfer failed",
                    bank.bankName() + " could not process the transfer. Your wallet balance was not deducted. "
                            + "Please try again later or choose another account.", tx);
        }

        // ACK → debit wallet, mark completed
        balance = balance.subtract(amount);
        WalletTransaction tx = record("WITHDRAW", "Withdrawal to " + bank.bankName(), amount.negate(), "COMPLETED", dest);
        audit("WITHDRAW", "COMPLETED ref=" + tx.ref() + " amount=" + amount + " newBalance=" + balance);
        return new OperationResult(true, "COMPLETED", "Withdrawal successful",
                "RM" + Money.format(amount) + " is on its way to " + dest + ".", tx);
    }

    // =====================================================================
    // UC-008  Reinvest Funds  /  UC-009  Validate Reinvestment Eligibility
    // =====================================================================

    public List<ReinvestProduct> getProducts() {
        return List.copyOf(products);
    }

    public Optional<ReinvestProduct> findProduct(String code) {
        return products.stream().filter(p -> p.code().equals(code)).findFirst();
    }

    /** Form-level validation: product, amount, minimum and balance. */
    public synchronized String precheckReinvest(String productCode, BigDecimal amount) {
        ReinvestProduct product = findProduct(productCode).orElse(null);
        if (product == null) {
            return "Please select an Etiqa product.";
        }
        if (amount == null || amount.signum() <= 0) {
            return "Please enter a valid amount.";
        }
        if (amount.scale() > 2) {
            return "Amount can have at most 2 decimal places.";
        }
        if (amount.compareTo(product.minAmount()) < 0) {
            return "Minimum amount for " + product.name() + " is " + product.formattedMin() + ".";
        }
        if (amount.compareTo(balance) > 0) {
            return "Insufficient balance. Your available balance is RM" + Money.format(balance) + ".";
        }
        return null;
    }

    /** UC-008 normal flow: balance → eligibility (UC-009) → screening (UC-010) → debit → confirm. */
    public synchronized OperationResult reinvest(String productCode, BigDecimal amount) {
        ReinvestProduct product = findProduct(productCode).orElse(null);
        if (product == null) {
            return new OperationResult(false, "REJECTED", "Product not found",
                    "The selected product is no longer available.", null);
        }
        if (amount.compareTo(balance) > 0) {
            audit("REINVEST", "REJECTED insufficient balance amount=" + amount);
            return new OperationResult(false, "REJECTED", "Insufficient balance",
                    "Your available balance is RM" + Money.format(balance) + ".", null);
        }

        // UC-009 eligibility
        if ("NOT_ELIGIBLE".equals(product.eligibility())) {
            audit("REINVEST", "REJECTED not eligible product=" + product.code());
            return new OperationResult(false, "REJECTED", "Not eligible for selected product",
                    product.eligibilityNote(), null);
        }
        if ("PENDING_INFO".equals(product.eligibility())) {
            WalletTransaction tx = record("REINVEST", "Reinvest – " + product.name(), amount.negate(), "PENDING_INFO", product.name());
            audit("REINVEST", "PENDING_INFO product=" + product.code() + " ref=" + tx.ref());
            return new OperationResult(false, "PENDING_INFO", "More information needed",
                    product.eligibilityNote() + " Your balance was not deducted.", tx);
        }

        // UC-010 screening
        String fraud = screen("REINVEST", amount, null);
        if ("BLOCKED".equals(fraud)) {
            WalletTransaction tx = record("REINVEST", "Reinvest – " + product.name(), amount.negate(), "BLOCKED", product.name());
            audit("REINVEST", "BLOCKED by fraud screening ref=" + tx.ref());
            return new OperationResult(false, "BLOCKED", "Reinvestment blocked",
                    "This request was blocked by our security checks because of unusual activity. "
                            + "Our Finance team has been alerted. Your balance was not deducted.", tx);
        }

        balance = balance.subtract(amount);
        WalletTransaction tx = record("REINVEST", "Reinvest – " + product.name(), amount.negate(), "COMPLETED", product.name());
        audit("REINVEST", "COMPLETED ref=" + tx.ref() + " product=" + product.code() + " amount=" + amount);
        return new OperationResult(true, "COMPLETED", "Reinvestment successful",
                "RM" + Money.format(amount) + " has been reinvested into " + product.name() + ".", tx);
    }

    // =====================================================================
    // Internal rules
    // =====================================================================

    private String checkLimits(BigDecimal amount) {
        if (amount.compareTo(WITHDRAW_PER_TX_LIMIT) > 0) {
            return "Transaction limit exceeded. Maximum per withdrawal is RM" + Money.format(WITHDRAW_PER_TX_LIMIT) + ".";
        }
        if (todaysOutflow().add(amount).compareTo(DAILY_OUTFLOW_LIMIT) > 0) {
            return "Transaction limit exceeded. Your remaining daily limit is RM"
                    + Money.format(remainingDailyLimit()) + ".";
        }
        return null;
    }

    /** Simplified fraud/AML rules. Returns PASSED, MANUAL_REVIEW or BLOCKED. */
    private String screen(String type, BigDecimal amount, BankAccount bank) {
        LocalDateTime tenMinutesAgo = LocalDateTime.now().minusMinutes(10);
        long recent = transactions.stream()
                .filter(t -> t.amount().signum() < 0)
                .filter(t -> t.dateTime().isAfter(tenMinutesAgo))
                .count();
        if (recent >= MAX_OUTFLOWS_PER_10_MIN) {
            audit("SCREENING", "BLOCKED rapid submissions type=" + type + " count=" + recent);
            return "BLOCKED"; // MUC-002 transaction splitting / smurfing
        }
        if (bank != null && bank.newlyAdded() && amount.compareTo(NEW_ACCOUNT_REVIEW_THRESHOLD) > 0) {
            audit("SCREENING", "MANUAL_REVIEW new bank account bank=" + bank.id());
            return "MANUAL_REVIEW"; // MUC-003 M4
        }
        audit("SCREENING", "PASSED type=" + type + " amount=" + amount);
        return "PASSED";
    }

    private BigDecimal todaysOutflow() {
        LocalDate today = LocalDate.now();
        return transactions.stream()
                .filter(t -> "COMPLETED".equals(t.status()))
                .filter(t -> "WITHDRAW".equals(t.type()) || "REINVEST".equals(t.type()))
                .filter(t -> t.dateTime().toLocalDate().equals(today))
                .map(t -> t.amount().abs())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private WalletTransaction record(String type, String desc, BigDecimal amount, String status, String counterparty) {
        String ref = String.valueOf(ThreadLocalRandom.current().nextLong(100_000_000L, 999_999_999L));
        WalletTransaction tx = new WalletTransaction(ref, type, desc, LocalDateTime.now(), amount, status, counterparty);
        transactions.add(tx);
        return tx;
    }

    /** UC-014: every critical action leaves an audit trail. */
    public void audit(String action, String detail) {
        AUDIT.info("[customer=ahmad] action={} {}", action, detail);
    }

    private static boolean matchesPayoutGroup(String status, String filter) {
        return switch (filter) {
            case "PENDING" -> List.of("PENDING", "APPROVED", "VALIDATED", "PENDING_ACTIVATION").contains(status);
            default -> status.equals(filter);
        };
    }

    // =====================================================================
    // Demo data (matches the figures shown on dashboard.html)
    // =====================================================================

    private void seed() {
        LocalDateTime now = LocalDateTime.now();

        payouts.add(new Payout("PO-2026-0112", "Claim Settlement", "T-67230360", new BigDecimal("300.00"),
                "VALIDATED", LocalDateTime.of(2026, 1, 12, 10, 15), now.minusHours(3),
                "Validated by Finance. Crediting to your wallet shortly."));
        payouts.add(new Payout("PO-2025-1220", "Surplus Sharing", "T-67230360", new BigDecimal("420.50"),
                "COMPLETED", LocalDateTime.of(2025, 12, 20, 9, 0), LocalDateTime.of(2025, 12, 20, 9, 4),
                "Credited to your eMoney wallet."));
        payouts.add(new Payout("PO-2025-1205", "Cashback Reward", "L-55120987", new BigDecimal("85.00"),
                "COMPLETED", LocalDateTime.of(2025, 12, 5, 14, 30), LocalDateTime.of(2025, 12, 5, 14, 31),
                "Credited to your eMoney wallet."));
        payouts.add(new Payout("PO-2025-1118", "Claim Settlement", "M-88213004", new BigDecimal("1500.00"),
                "BLOCKED", LocalDateTime.of(2025, 11, 18, 16, 2), LocalDateTime.of(2025, 11, 18, 16, 3),
                "Held by compliance screening. Our team will contact you."));
        payouts.add(new Payout("PO-2025-1102", "Claim Settlement", "T-67230360", new BigDecimal("1200.00"),
                "COMPLETED", LocalDateTime.of(2025, 11, 2, 11, 45), LocalDateTime.of(2025, 11, 2, 11, 47),
                "Credited to your eMoney wallet."));

        transactions.add(new WalletTransaction("542976455", "REINVEST", "Reinvest – Takaful-i Saver",
                LocalDateTime.of(2026, 1, 15, 10, 20), new BigDecimal("-300.00"), "COMPLETED", "Takaful-i Saver"));
        transactions.add(new WalletTransaction("873158911", "DONATE", "Donation – Etiqa Cares",
                LocalDateTime.of(2026, 1, 9, 18, 5), new BigDecimal("-180.00"), "COMPLETED", "Etiqa Cares"));
        transactions.add(new WalletTransaction("983574978", "WITHDRAW", "Withdrawal to Maybank",
                LocalDateTime.of(2025, 12, 24, 13, 40), new BigDecimal("-100.00"), "COMPLETED", "Maybank •••• 4417"));
        transactions.add(new WalletTransaction("771204563", "PAYOUT", "Surplus Sharing payout",
                LocalDateTime.of(2025, 12, 20, 9, 4), new BigDecimal("420.50"), "COMPLETED", "PO-2025-1220"));
        transactions.add(new WalletTransaction("524795610", "REINVEST", "Reinvest – Takaful-i Saver",
                LocalDateTime.of(2025, 12, 15, 11, 0), new BigDecimal("-300.00"), "COMPLETED", "Takaful-i Saver"));
        transactions.add(new WalletTransaction("661093287", "PAYOUT", "Cashback Reward payout",
                LocalDateTime.of(2025, 12, 5, 14, 31), new BigDecimal("85.00"), "COMPLETED", "PO-2025-1205"));
        transactions.add(new WalletTransaction("238749012", "DONATE", "Donation – Etiqa Cares",
                LocalDateTime.of(2025, 12, 1, 8, 30), new BigDecimal("-200.00"), "COMPLETED", "Etiqa Cares"));
        transactions.add(new WalletTransaction("390112874", "WITHDRAW", "Withdrawal to RHB Bank",
                LocalDateTime.of(2025, 11, 25, 15, 10), new BigDecimal("-250.00"), "FAILED", "RHB Bank •••• 0932"));
        transactions.add(new WalletTransaction("120985543", "PAYOUT", "Claim Settlement payout",
                LocalDateTime.of(2025, 11, 2, 11, 47), new BigDecimal("1200.00"), "COMPLETED", "PO-2025-1102"));

        bankAccounts.add(new BankAccount("MBB", "Maybank", "1640 2233 4417", "AHMAD ALI", false, false));
        bankAccounts.add(new BankAccount("CIMB", "CIMB Bank", "8009 1122 7781", "AHMAD ALI", true, false));
        bankAccounts.add(new BankAccount("RHB", "RHB Bank", "2140 7788 0932", "AHMAD ALI", false, true));

        products.add(new ReinvestProduct("TKF-SAVER", "Takaful-i Saver", "Family Takaful",
                "Top up your existing savings-linked Takaful plan.", new BigDecimal("50.00"),
                "ELIGIBLE", "You hold an active Takaful-i policy.", "bi-piggy-bank"));
        products.add(new ReinvestProduct("ILP-GROWTH", "Etiqa Invest-Link Growth", "Investment-linked",
                "Grow your funds with an investment-linked plan.", new BigDecimal("100.00"),
                "ELIGIBLE", "Eligible for top-up.", "bi-graph-up-arrow"));
        products.add(new ReinvestProduct("MED-PLUS", "Medical Takaful Plus", "Medical",
                "Boost your medical coverage limit.", new BigDecimal("150.00"),
                "PENDING_INFO", "A Claims Officer needs your latest health declaration before this can proceed.",
                "bi-heart-pulse"));
        products.add(new ReinvestProduct("SME-BIZ", "Etiqa SME Biz Protect", "General Insurance",
                "Protection for registered business owners.", new BigDecimal("200.00"),
                "NOT_ELIGIBLE", "Not eligible for selected product: requires a registered SSM business profile.",
                "bi-briefcase"));
    }
}
