package com.etiqa.emoney.model;

/** Saved payment card. Only masked data is kept: full card number and CVV are never stored. */
public class Card {
    private final long id;
    private final String holderName;
    private final String last4;
    private final String brand;
    private final int expiryMonth;
    private final int expiryYear;
    private boolean defaultCard;

    public Card(long id, String holderName, String last4, String brand, int expiryMonth, int expiryYear) {
        this.id = id;
        this.holderName = holderName;
        this.last4 = last4;
        this.brand = brand;
        this.expiryMonth = expiryMonth;
        this.expiryYear = expiryYear;
    }

    public long getId() { return id; }
    public String getHolderName() { return holderName; }
    public String getLast4() { return last4; }
    public String getBrand() { return brand; }
    public int getExpiryMonth() { return expiryMonth; }
    public int getExpiryYear() { return expiryYear; }
    public String getExpiry() { return String.format("%02d/%02d", expiryMonth, expiryYear % 100); }
    public boolean isDefaultCard() { return defaultCard; }
    public void setDefaultCard(boolean defaultCard) { this.defaultCard = defaultCard; }
    public String getLabel() { return brand + " •••• " + last4; }
}
