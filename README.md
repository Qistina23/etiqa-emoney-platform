# Etiqa eMoney Platform

A secure, mobile-responsive web application prototype built for the UTM SCSE 3203 Special Topics group project. This platform simulates a digital eMoney wallet for Etiqa, allowing policyholders to view their dashboard, track payouts, top-up funds, and manage their wallets securely.

## 🚀 Tech Stack
* **Backend:** Java 21, Spring Boot 4.2.0 (Spring MVC)
* **Frontend:** Thymeleaf, Bootstrap 5, Bootstrap Icons
* **Database:** SQLite (via Spring Data JPA / Hibernate)
* **Security:** Spring MVC Interceptors, `HttpSession` (2FA & Route Protection)
* **Agile Tooling:** Jira (Sprint Tracking), GitHub (Feature Branch Workflow)

## 📌 Project Modules & Features

### 1. Dashboard Management Module
* **UC005 View Dashboard:** Displays real-time balances, pending payouts, and recent transactions fetched directly from the database.
* **Transaction Filtering:** A dedicated "Payout Details/History" page allows users to filter transactions by type (Withdraw, Reinvest, Donate, Top-up).
* **Live Balance Sync:** Wallet balances dynamically update across all modules (Dashboard, Top-up, Withdrawals) using a unified database.

### 2. User Authentication & Security Module
* **UC003 Login Prototype:** Clean, Etiqa-gold themed login interface.
* **UC004 2-Factor Authentication (2FA):** Generates a dynamic 6-digit OTP upon successful login. Users must verify the OTP to access the application.
* **MC001 Bypass Login Mitigation:** A custom Spring `HandlerInterceptor` prevents direct URL manipulation. Users cannot access `/dashboard`, `/topup`, or `/payout-details` without passing 2FA.
* **Brute-Force Protection:** Accounts are temporarily locked after 3 consecutive failed login attempts.

### 3. Wallet & Top-Up Modules
* **Card Management & Top-Up:** Allows users to add funds to their eMoney wallet.
* **Payout Tracking:** Visual timeline and status tracking for Etiqa payouts (Pending, Completed, Blocked).
* **Withdraw & Reinvest:** Simulated banking flows for withdrawing funds or reinvesting into Etiqa products.

---

## 🛠️ How to Run the Project Locally

### Prerequisites
* **Java Development Kit (JDK) 21** or higher.
* **Maven** (usually bundled with IDEs like IntelliJ or VS Code).
* No external database installation is required (uses SQLite).
