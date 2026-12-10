package com.personalfinancehub.investment.price.provider;

/**
 * A provider could not return a usable quote. The message is safe to show to users:
 * it never contains API keys or raw response bodies.
 */
public class QuoteUnavailableException extends RuntimeException {

    public QuoteUnavailableException(String message) {
        super(message);
    }

    public QuoteUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
