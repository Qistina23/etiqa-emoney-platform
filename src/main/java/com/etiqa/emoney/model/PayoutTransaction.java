package com.etiqa.emoney.model;

import jakarta.persistence.*;

@Entity
@Table(name = "payout_transactions")
public class PayoutTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String username; 
    private String type; 
    private String txDate;
    private String txRef;
    private String amount;

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTxDate() { return txDate; }
    public void setTxDate(String txDate) { this.txDate = txDate; }
    public String getTxRef() { return txRef; }
    public void setTxRef(String txRef) { this.txRef = txRef; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
}