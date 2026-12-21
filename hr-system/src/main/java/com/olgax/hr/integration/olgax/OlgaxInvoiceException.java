package com.olgax.hr.integration.olgax;

public class OlgaxInvoiceException extends RuntimeException {
    public enum Category {
        TIMEOUT,
        UNAVAILABLE,
        INVALID_RESPONSE,
        CONFIGURATION
    }

    private final Category category;

    public OlgaxInvoiceException(Category category, String message) {
        super(message);
        this.category = category;
    }

    public Category getCategory() {
        return category;
    }
}
