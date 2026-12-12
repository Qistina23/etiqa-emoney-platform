package com.etiqa.emoney.wallet;

import com.etiqa.emoney.model.User;
import com.etiqa.emoney.repository.UserRepository;
import com.etiqa.emoney.wallet.model.OperationResult;
import com.etiqa.emoney.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the Wallet & Payout Tracking and Withdrawal & Reinvestment module
 * (UC-005, UC-007, UC-008, UC-009, UC-010, UC-011).
 *
 * The wallet balance now lives in the users table, so the UserRepository is
 * mocked with an in-memory demo user (no database needed for these tests).
 */
class WalletServiceTests {

    private WalletService wallet;
    private User ahmad;

    @BeforeEach
    void setUp() {
        ahmad = new User();
        ahmad.setUsername("ahmad");
        ahmad.setCurrentBalance(1250.86);

        UserRepository userRepo = mock(UserRepository.class);
        when(userRepo.findByUsername("ahmad")).thenReturn(Optional.of(ahmad));

        wallet = new WalletService();
        ReflectionTestUtils.setField(wallet, "userRepo", userRepo);
    }

    @Test
    void successfulWithdrawalIsSavedToUserBalance() {
        wallet.withdraw("MBB", new BigDecimal("200.00"));
        assertEquals(1050.86, ahmad.getCurrentBalance(), 0.001);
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
