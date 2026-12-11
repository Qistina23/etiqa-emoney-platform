package com.etiqa.emoney.wallet.controller;

import com.etiqa.emoney.wallet.model.BankAccount;
import com.etiqa.emoney.wallet.model.Money;
import com.etiqa.emoney.wallet.model.OperationResult;
import com.etiqa.emoney.wallet.model.Payout;
import com.etiqa.emoney.wallet.model.ReinvestProduct;
import com.etiqa.emoney.wallet.service.WalletService;
import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Module: Wallet & Payout Tracking UI + Withdrawal & Reinvestment UI.
 *
 * Routes
 *   GET  /payout-details              UC-005 wallet summary, payout tracking & filtered history
 *   GET  /payout-details/{ref}        UC-005 payout lifecycle timeline (STD002)
 *   GET  /withdraw                    UC-007 withdrawal form
 *   POST /withdraw                    UC-007 pre-checks, then 2FA
 *   GET  /withdraw/verify             UC-006 OTP step for withdrawals (SSA-004)
 *   POST /withdraw/verify             UC-007 execute withdrawal
 *   POST /withdraw/resend             UC-006 A.1 resend OTP
 *   POST /withdraw/cancel             UC-007 A.1 cancel
 *   GET  /reinvest                    UC-008 product list + amount
 *   POST /reinvest                    UC-008 pre-checks, show confirmation
 *   POST /reinvest/confirm            UC-008/009 execute reinvestment
 *   GET  /wallet/result               shared result screen
 */
@Controller
public class WalletController {

    /** Phase 1 demo OTP – replaced by the real OTP/2FA service later. */
    static final String DEMO_OTP = "123456";
    static final int MAX_OTP_ATTEMPTS = 3;

    private static final String S_BANK = "wd.bank";
    private static final String S_AMOUNT = "wd.amount";
    private static final String S_ATTEMPTS = "wd.attempts";
    private static final String S_RESULT = "wallet.result";

    private final WalletService wallet;

    public WalletController(WalletService wallet) {
        this.wallet = wallet;
    }

    // =====================================================================
    // UC-005  Wallet & Payout Tracking
    // =====================================================================

    @GetMapping("/payout-details")
    public String payoutDetails(@RequestParam(value = "tab", defaultValue = "payouts") String tab,
                                @RequestParam(value = "status", defaultValue = "ALL") String status,
                                @RequestParam(value = "type", defaultValue = "ALL") String type,
                                @RequestParam(value = "from", required = false)
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                @RequestParam(value = "to", required = false)
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                Model model) {
        if (from != null && to != null && from.isAfter(to)) {
            model.addAttribute("filterError", "'From' date must be before 'To' date.");
            LocalDate swap = from;
            from = to;
            to = swap;
        }
        addWalletSummary(model);
        model.addAttribute("tab", "history".equals(tab) ? "history" : "payouts");
        model.addAttribute("status", status);
        model.addAttribute("type", type);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("payouts", wallet.getPayouts(status));
        model.addAttribute("transactions", wallet.getTransactions(type, from, to));
        wallet.audit("VIEW_WALLET", "tab=" + tab + " status=" + status + " type=" + type);
        return "payout-details";
    }

    @GetMapping("/payout-details/{ref}")
    public String payoutTrack(@PathVariable("ref") String ref, Model model, RedirectAttributes ra) {
        Payout payout = wallet.findPayout(ref).orElse(null);
        if (payout == null) {
            ra.addFlashAttribute("filterError", "Payout " + ref + " was not found.");
            return "redirect:/payout-details";
        }
        model.addAttribute("payout", payout);
        model.addAttribute("steps", Payout.LIFECYCLE);
        wallet.audit("VIEW_PAYOUT", "ref=" + ref);
        return "payout-track";
    }

    // =====================================================================
    // UC-007  Withdraw Funds to Bank
    // =====================================================================

    @GetMapping("/withdraw")
    public String withdrawForm(Model model) {
        addWalletSummary(model);
        model.addAttribute("banks", wallet.getBankAccounts());
        model.addAttribute("perTxLimit", Money.format(WalletService.WITHDRAW_PER_TX_LIMIT));
        model.addAttribute("dailyRemaining", Money.format(wallet.remainingDailyLimit()));
        model.addAttribute("minAmount", Money.format(WalletService.MIN_WITHDRAWAL));
        return "withdraw";
    }

    @PostMapping("/withdraw")
    public String submitWithdraw(@RequestParam(value = "bankId", required = false) String bankId,
                                 @RequestParam(value = "amount", required = false) String amountText,
                                 HttpSession session, Model model) {
        BigDecimal amount = parseAmount(amountText);
        String error = amount == null ? "Please enter a valid amount." : wallet.precheckWithdrawal(bankId, amount);
        if (error != null) {
            model.addAttribute("error", error);
            model.addAttribute("selectedBank", bankId);
            model.addAttribute("enteredAmount", amountText);
            wallet.audit("WITHDRAW_PRECHECK", "REJECTED " + error);
            return withdrawForm(model);
        }
        session.setAttribute(S_BANK, bankId);
        session.setAttribute(S_AMOUNT, amount);
        session.setAttribute(S_ATTEMPTS, 0);
        wallet.audit("2FA", "OTP challenge issued for withdrawal");
        return "redirect:/withdraw/verify";
    }

    @GetMapping("/withdraw/verify")
    public String verifyForm(HttpSession session, Model model) {
        String bankId = (String) session.getAttribute(S_BANK);
        BigDecimal amount = (BigDecimal) session.getAttribute(S_AMOUNT);
        if (bankId == null || amount == null) {
            return "redirect:/withdraw";
        }
        BankAccount bank = wallet.findBankAccount(bankId).orElseThrow();
        model.addAttribute("bank", bank);
        model.addAttribute("amount", Money.format(amount));
        model.addAttribute("warning", wallet.nearLimitWarning(amount));
        model.addAttribute("highRisk", bank.newlyAdded());
        Integer attempts = (Integer) session.getAttribute(S_ATTEMPTS);
        model.addAttribute("attemptsLeft", MAX_OTP_ATTEMPTS - (attempts == null ? 0 : attempts));
        return "withdraw-verify";
    }

    @PostMapping("/withdraw/verify")
    public String verifyOtp(@RequestParam("otp") String otp, HttpSession session,
                            Model model, RedirectAttributes ra) {
        String bankId = (String) session.getAttribute(S_BANK);
        BigDecimal amount = (BigDecimal) session.getAttribute(S_AMOUNT);
        if (bankId == null || amount == null) {
            return "redirect:/withdraw";
        }
        if (!DEMO_OTP.equals(otp == null ? "" : otp.trim())) {
            int attempts = ((Integer) session.getAttribute(S_ATTEMPTS)) + 1;
            session.setAttribute(S_ATTEMPTS, attempts);
            wallet.audit("2FA", "FAILED attempt " + attempts);
            if (attempts >= MAX_OTP_ATTEMPTS) {
                clearWithdrawal(session);
                wallet.audit("2FA", "LOCKED after " + attempts + " invalid attempts");
                session.setAttribute(S_RESULT, new OperationResult(false, "BLOCKED", "Too many invalid OTP attempts",
                        "For your security, this withdrawal was cancelled. Please contact Etiqa support if this wasn't you.",
                        null));
                return "redirect:/wallet/result";
            }
            ra.addFlashAttribute("otpError", "Invalid OTP. Please try again.");
            return "redirect:/withdraw/verify";
        }
        wallet.audit("2FA", "PASSED for withdrawal");
        OperationResult result = wallet.withdraw(bankId, amount);
        clearWithdrawal(session);
        session.setAttribute(S_RESULT, result);
        return "redirect:/wallet/result";
    }

    @PostMapping("/withdraw/resend")
    public String resendOtp(HttpSession session, RedirectAttributes ra) {
        if (session.getAttribute(S_AMOUNT) == null) {
            return "redirect:/withdraw";
        }
        wallet.audit("2FA", "OTP resent");
        ra.addFlashAttribute("otpInfo", "A new OTP has been sent to your registered phone number.");
        return "redirect:/withdraw/verify";
    }

    @PostMapping("/withdraw/cancel")
    public String cancelWithdraw(HttpSession session) {
        clearWithdrawal(session);
        wallet.audit("WITHDRAW", "CANCELLED by customer");
        return "redirect:/payout-details?tab=history";
    }

    // =====================================================================
    // UC-008  Reinvest Funds  (+ UC-009 eligibility)
    // =====================================================================

    @GetMapping("/reinvest")
    public String reinvestForm(@RequestParam(value = "product", required = false) String product, Model model) {
        addWalletSummary(model);
        model.addAttribute("products", wallet.getProducts());
        if (product != null && !model.containsAttribute("selectedProduct")) {
            model.addAttribute("selectedProduct", product);
        }
        return "reinvest";
    }

    @PostMapping("/reinvest")
    public String submitReinvest(@RequestParam(value = "productCode", required = false) String productCode,
                                 @RequestParam(value = "amount", required = false) String amountText,
                                 Model model) {
        BigDecimal amount = parseAmount(amountText);
        String error = amount == null ? "Please enter a valid amount." : wallet.precheckReinvest(productCode, amount);
        if (error != null) {
            model.addAttribute("error", error);
            model.addAttribute("selectedProduct", productCode);
            model.addAttribute("enteredAmount", amountText);
            return reinvestForm(null, model);
        }
        ReinvestProduct product = wallet.findProduct(productCode).orElseThrow();
        addWalletSummary(model);
        model.addAttribute("product", product);
        model.addAttribute("amount", amount.toPlainString());
        model.addAttribute("amountFormatted", Money.format(amount));
        model.addAttribute("balanceAfter", Money.format(wallet.getBalance().subtract(amount)));
        return "reinvest-confirm";
    }

    @PostMapping("/reinvest/confirm")
    public String confirmReinvest(@RequestParam("productCode") String productCode,
                                  @RequestParam("amount") String amountText,
                                  HttpSession session) {
        BigDecimal amount = parseAmount(amountText);
        if (amount == null || wallet.precheckReinvest(productCode, amount) != null) {
            return "redirect:/reinvest?product=" + productCode;
        }
        session.setAttribute(S_RESULT, wallet.reinvest(productCode, amount));
        return "redirect:/wallet/result";
    }

    // =====================================================================
    // Shared result screen (PRG pattern prevents double submission)
    // =====================================================================

    @GetMapping("/wallet/result")
    public String result(HttpSession session, Model model) {
        OperationResult result = (OperationResult) session.getAttribute(S_RESULT);
        if (result == null) {
            return "redirect:/payout-details";
        }
        session.removeAttribute(S_RESULT);
        model.addAttribute("result", result);
        model.addAttribute("currentBalance", wallet.getFormattedBalance());
        return "transaction-result";
    }

    // =====================================================================

    private void addWalletSummary(Model model) {
        model.addAttribute("currentBalance", wallet.getFormattedBalance());
        model.addAttribute("pendingPayout", Money.format(wallet.getPendingPayoutTotal()));
        model.addAttribute("customerName", "Ahmad Ali");
    }

    private static void clearWithdrawal(HttpSession session) {
        session.removeAttribute(S_BANK);
        session.removeAttribute(S_AMOUNT);
        session.removeAttribute(S_ATTEMPTS);
    }

    static BigDecimal parseAmount(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(text.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
