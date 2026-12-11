package com.etiqa.emoney.wallet;

import com.etiqa.emoney.wallet.model.OperationResult;
import com.etiqa.emoney.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the Wallet & Payout Tracking and Withdrawal & Reinvestment module
 * (UC-005, UC-007, UC-008, UC-009, UC-010, UC-011).
 */
class WalletServiceTests {

    private WalletService wallet;

    @BeforeEach
    void setUp() {
        wallet = new WalletService();
    }

    // ---------- UC-005 ----------

    @Test
    void showsSeedBalanceAndPayouts() {
        assertEquals(new BigDecimal("1250.86"), wallet.getBalance());
        assertEquals(1, wallet.getPayouts("PENDING").size());
        assertEquals(1, wallet.getPayouts("BLOCKED").size());
        assertFalse(wallet.getPayouts("ALL").isEmpty());
    }

    @Test
    void filtersTransactionsByType() {
        assertTrue(wallet.getTransactions("WITHDRAW", null, null).stream()
                .allMatch(t -> t.type().equals("WITHDRAW")));
    }

    // ---------- UC-007 ----------

    @Test
    void rejectsWithdrawalBelowMinimum() {
        assertNotNull(wallet.precheckWithdrawal("MBB", new BigDecimal("5")));
    }

    @Test
    void rejectsWithdrawalAboveBalance() {
        String error = wallet.precheckWithdrawal("MBB", new BigDecimal("2000"));
        assertTrue(error.startsWith("Insufficient balance"));
    }

    @Test
    void rejectsWithdrawalAbovePerTransactionLimit() {
        String error = wallet.precheckWithdrawal("MBB", new BigDecimal("1100"));
        assertTrue(error.startsWith("Transaction limit exceeded"));
    }

    @Test
    void successfulWithdrawalDebitsWallet() {
        OperationResult result = wallet.withdraw("MBB", new BigDecimal("200.00"));
        assertTrue(result.success());
        assertEquals("COMPLETED", result.status());
        assertEquals(new BigDecimal("1050.86"), wallet.getBalance());
    }

    @Test
    void newBankAccountLargeWithdrawalGoesToManualReview() {
        OperationResult result = wallet.withdraw("CIMB", new BigDecimal("600.00"));
        assertEquals("MANUAL_REVIEW", result.status());
        assertEquals(new BigDecimal("1250.86"), wallet.getBalance());
    }

    @Test
    void bankNackDoesNotDebitWallet() {
        OperationResult result = wallet.withdraw("RHB", new BigDecimal("50.00"));
        assertEquals("FAILED", result.status());
        assertEquals(new BigDecimal("1250.86"), wallet.getBalance());
    }

    // ---------- UC-008 / UC-009 ----------

    @Test
    void reinvestIntoEligibleProduct() {
        assertNull(wallet.precheckReinvest("TKF-SAVER", new BigDecimal("300")));
        OperationResult result = wallet.reinvest("TKF-SAVER", new BigDecimal("300.00"));
        assertTrue(result.success());
        assertEquals(new BigDecimal("950.86"), wallet.getBalance());
    }

    @Test
    void reinvestRejectedWhenNotEligible() {
        OperationResult result = wallet.reinvest("SME-BIZ", new BigDecimal("300.00"));
        assertEquals("REJECTED", result.status());
        assertEquals(new BigDecimal("1250.86"), wallet.getBalance());
    }

    @Test
    void reinvestPendingWhenInfoNeeded() {
        OperationResult result = wallet.reinvest("MED-PLUS", new BigDecimal("300.00"));
        assertEquals("PENDING_INFO", result.status());
        assertEquals(new BigDecimal("1250.86"), wallet.getBalance());
    }

    @Test
    void reinvestBelowProductMinimumIsRejected() {
        assertNotNull(wallet.precheckReinvest("ILP-GROWTH", new BigDecimal("20")));
    }
}
