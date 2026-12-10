package com.personalfinancehub.investment.price.domain;

/**
 * How current a provider's quotes are. Only {@link #REAL_TIME} may be shown as "real-time";
 * anything a provider does not guarantee is {@link #DELAYED}.
 */
public enum PriceLatency {
    REAL_TIME("Real-time"),
    DELAYED("Delayed"),
    END_OF_DAY("End of day");

    private final String label;

    PriceLatency(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
