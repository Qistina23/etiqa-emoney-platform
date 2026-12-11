package com.etiqa.emoney.controller;

import com.etiqa.emoney.model.Card;
import com.etiqa.emoney.model.TopUpTransaction;
import com.etiqa.emoney.service.CardService;
import com.etiqa.emoney.service.WalletService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/** Top Up System module: top up form, success receipt, and history. */
@Controller
public class TopUpController {

    private final WalletService walletService;
    private final CardService cardService;

    public TopUpController(WalletService walletService, CardService cardService) {
        this.walletService = walletService;
        this.cardService = cardService;
    }

    @GetMapping("/topup")
    public String form(Model model) {
        fill(model);
        model.addAttribute("selectedCard", cardService.findDefault().map(Card::getId).orElse(null));
        return "topup";
    }

    @PostMapping("/topup")
    public String submit(@RequestParam String amount, @RequestParam(required = false) Long cardId, Model model) {
        BigDecimal value = null;
        try {
            value = new BigDecimal(amount.trim());
        } catch (NumberFormatException ignored) { }

        String error = walletService.validateAmount(value);
        Card card = cardId == null ? null : cardService.findById(cardId).orElse(null);
        if (error == null && card == null) error = "Please select a card.";

        if (error != null) {
            fill(model);
            model.addAttribute("error", error);
            model.addAttribute("amount", amount);
            model.addAttribute("selectedCard", cardId);
            return "topup";
        }
        TopUpTransaction tx = walletService.topUp(value, card);
        return "redirect:/topup/success?ref=" + tx.getRef();
    }

    @GetMapping("/topup/success")
    public String success(@RequestParam String ref, Model model) {
        return walletService.findByRef(ref).map(tx -> {
            model.addAttribute("tx", tx);
            model.addAttribute("balance", walletService.getBalance());
            return "topup-success";
        }).orElse("redirect:/topup");
    }

    @GetMapping("/topup/history")
    public String history(Model model) {
        model.addAttribute("transactions", walletService.getHistory());
        return "topup-history";
    }

    private void fill(Model model) {
        model.addAttribute("balance", walletService.getBalance());
        model.addAttribute("cards", cardService.findAll());
        model.addAttribute("min", WalletService.MIN_TOPUP);
        model.addAttribute("max", WalletService.MAX_TOPUP);
    }
}
