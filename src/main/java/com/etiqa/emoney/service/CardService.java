package com.etiqa.emoney.service;

import com.etiqa.emoney.model.Card;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Card Management module (in-memory for Phase 1, no database yet). */
@Service
public class CardService {

    private static final Pattern EXPIRY = Pattern.compile("^(0[1-9]|1[0-2])\\s*/\\s*(\\d{2})$");
    private static final Pattern HOLDER = Pattern.compile("^[A-Za-z .'/@-]{2,40}$");

    private final List<Card> cards = new CopyOnWriteArrayList<>();
    private final AtomicLong seq = new AtomicLong(1);

    public CardService() {
        // Demo card so the Top Up page works straight away
        Card demo = new Card(seq.getAndIncrement(), "AHMAD ALI", "1111", "Visa", 12, 2030);
        demo.setDefaultCard(true);
        cards.add(demo);
    }

    public List<Card> findAll() { return List.copyOf(cards); }

    public Optional<Card> findById(long id) {
        return cards.stream().filter(c -> c.getId() == id).findFirst();
    }

    public Optional<Card> findDefault() {
        return cards.stream().filter(Card::isDefaultCard).findFirst();
    }

    /** Returns an error message, or null when the input is valid. */
    public String validate(String holder, String number, String expiry, String cvv) {
        if (holder == null || !HOLDER.matcher(holder.trim()).matches()) return "Enter the cardholder name as printed on the card.";
        String digits = digitsOnly(number);
        if (digits.length() < 13 || digits.length() > 19 || !luhn(digits)) return "Card number is not valid.";
        if (cvv == null || !cvv.matches("\\d{3,4}")) return "CVV must be 3 or 4 digits.";
        Matcher m = EXPIRY.matcher(expiry == null ? "" : expiry.trim());
        if (!m.matches()) return "Expiry must be in MM/YY format.";
        if (YearMonth.of(2000 + Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1))).isBefore(YearMonth.now()))
            return "This card has expired.";
        String last4 = digits.substring(digits.length() - 4);
        boolean dup = cards.stream().anyMatch(c -> c.getLast4().equals(last4)
                && c.getExpiry().equals(expiry.trim().replace(" ", "")));
        return dup ? "This card is already saved." : null;
    }

    /** Call only after validate() returned null. The first card added becomes the default. */
    public Card add(String holder, String number, String expiry) {
        String digits = digitsOnly(number);
        Matcher m = EXPIRY.matcher(expiry.trim());
        m.matches();
        Card card = new Card(seq.getAndIncrement(), holder.trim().toUpperCase(),
                digits.substring(digits.length() - 4), brandOf(digits),
                Integer.parseInt(m.group(1)), 2000 + Integer.parseInt(m.group(2)));
        card.setDefaultCard(cards.isEmpty());
        cards.add(card);
        return card;
    }

    public boolean setDefault(long id) {
        if (findById(id).isEmpty()) return false;
        cards.forEach(c -> c.setDefaultCard(c.getId() == id));
        return true;
    }

    public boolean remove(long id) {
        Optional<Card> card = findById(id);
        if (card.isEmpty()) return false;
        cards.remove(card.get());
        if (card.get().isDefaultCard() && !cards.isEmpty()) cards.get(0).setDefaultCard(true);
        return true;
    }

    static String digitsOnly(String s) { return s == null ? "" : s.replaceAll("[\\s-]", ""); }

    static String brandOf(String digits) {
        if (digits.startsWith("4")) return "Visa";
        if (digits.matches("^(5[1-5]|2[2-7]).*")) return "Mastercard";
        return "Card";
    }

    static boolean luhn(String digits) {
        if (!digits.matches("\\d+")) return false;
        int sum = 0;
        boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl && (d *= 2) > 9) d -= 9;
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }
}
