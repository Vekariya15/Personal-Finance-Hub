package com.personalfinancehub.user.controller;

import com.personalfinancehub.user.service.UserRegistrationService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Sign-in and registration pages. Sign-in itself is handled by Spring Security's form login.
 */
@Controller
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final UserRegistrationService registrationService;

    public AuthController(UserRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/login")
    public String login(Authentication authentication) {
        return isSignedIn(authentication) ? "redirect:/overview" : "auth/login";
    }

    @GetMapping("/register")
    public String registerForm(Authentication authentication, Model model) {
        if (isSignedIn(authentication)) {
            return "redirect:/overview";
        }
        model.addAttribute("form", new RegisterForm());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(
            @ModelAttribute("form") RegisterForm form,
            Model model,
            HttpServletRequest request) {
        String error = null;
        if (form.getPassword() == null || !form.getPassword().equals(form.getConfirmPassword())) {
            error = "The two passwords do not match.";
        } else {
            try {
                registrationService.register(form.getUsername(), form.getDisplayName(), form.getPassword());
            } catch (IllegalArgumentException exception) {
                error = exception.getMessage();
            }
        }
        if (error != null) {
            form.setPassword(null);
            form.setConfirmPassword(null);
            model.addAttribute("error", error);
            return "auth/register";
        }
        // Sign the new user straight in; fall back to the sign-in page if that fails.
        try {
            request.login(UserRegistrationService.normalizeUsername(form.getUsername()), form.getPassword());
            request.changeSessionId();
            return "redirect:/overview";
        } catch (ServletException | IllegalStateException exception) {
            logger.warn("Automatic sign-in after registration failed", exception);
            return "redirect:/login?registered";
        }
    }

    private static boolean isSignedIn(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    /** Registration form fields. */
    public static class RegisterForm {
        private String username;
        private String displayName;
        private String password;
        private String confirmPassword;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getConfirmPassword() {
            return confirmPassword;
        }

        public void setConfirmPassword(String confirmPassword) {
            this.confirmPassword = confirmPassword;
        }
    }
}
