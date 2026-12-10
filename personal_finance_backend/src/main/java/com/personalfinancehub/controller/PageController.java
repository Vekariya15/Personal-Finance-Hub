package com.personalfinancehub.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.view.RedirectView;

/**
 * Serves the server-rendered finance pages.
 */
@Controller
public class PageController {

    private static final Logger logger =
            LoggerFactory.getLogger(PageController.class);

    /**
     * Redirects the application root to the financial overview.
     *
     * @return redirect to the overview page
     */
    @GetMapping("/")
    public RedirectView home() {
        logger.debug("Redirecting application root to financial overview");
        return new RedirectView("/overview");
    }

    /**
     * Renders the financial overview dashboard.
     *
     * @return Thymeleaf template name
     */
    @GetMapping("/overview")
    public String overview() {
        logger.debug("Serving financial overview");
        return "overview";
    }

    /**
     * Renders the income workspace.
     *
     * @return Thymeleaf template name
     */
    @GetMapping("/income")
    public String income() {
        logger.debug("Serving income page");
        return "income";
    }

    /**
     * Renders the expenses workspace.
     *
     * @return Thymeleaf template name
     */
    @GetMapping("/expenses")
    public String expenses() {
        logger.debug("Serving expenses page");
        return "expenses";
    }
}
