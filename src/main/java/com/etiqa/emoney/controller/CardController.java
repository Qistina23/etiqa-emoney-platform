package com.etiqa.emoney.controller;

import com.etiqa.emoney.service.CardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Card Management module: list, add, set default, remove. */
@Controller
@RequestMapping("/cards")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) { this.cardService = cardService; }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("cards", cardService.findAll());
        return "cards";
    }

    @GetMapping("/add")
    public String addForm() { return "card-add"; }

    @PostMapping("/add")
    public String add(@RequestParam String holderName, @RequestParam String cardNumber,
                      @RequestParam String expiry, @RequestParam String cvv,
                      Model model, RedirectAttributes ra) {
        String error = cardService.validate(holderName, cardNumber, expiry, cvv);
        if (error != null) {
            // Card number and CVV are deliberately NOT sent back to the page
            model.addAttribute("error", error);
            model.addAttribute("holderName", holderName);
            model.addAttribute("expiry", expiry);
            return "card-add";
        }
        cardService.add(holderName, cardNumber, expiry);
        ra.addFlashAttribute("message", "Card added successfully.");
        return "redirect:/cards";
    }

    @PostMapping("/{id}/default")
    public String makeDefault(@PathVariable long id, RedirectAttributes ra) {
        if (cardService.setDefault(id)) ra.addFlashAttribute("message", "Default card updated.");
        else ra.addFlashAttribute("error", "Card not found.");
        return "redirect:/cards";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id, RedirectAttributes ra) {
        if (cardService.remove(id)) ra.addFlashAttribute("message", "Card removed.");
        else ra.addFlashAttribute("error", "Card not found.");
        return "redirect:/cards";
    }
}
