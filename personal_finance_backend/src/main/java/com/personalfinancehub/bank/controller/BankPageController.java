package com.personalfinancehub.bank.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class BankPageController {

    @GetMapping("/bank")
    public String bank() {
        return "bank";
    }
}
