package com.personalfinancehub.investment.holding.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Serves the Thymeleaf pages for investment holdings management.
 */
@Controller
@RequestMapping("/investments")
public class InvestmentPageController {

    @GetMapping
    public String holdings() {
        return "investment/holdings";
    }

    @GetMapping("/upload")
    public String upload() {
        return "investment/upload-holdings";
    }

    @GetMapping("/imports/{importId}/preview")
    public String preview(@PathVariable Long importId) {
        return "investment/import-preview";
    }

    @GetMapping("/brokers")
    public String brokers() {
        return "investment/brokers";
    }

    @GetMapping("/accounts")
    public String accounts() {
        return "investment/accounts";
    }
}
