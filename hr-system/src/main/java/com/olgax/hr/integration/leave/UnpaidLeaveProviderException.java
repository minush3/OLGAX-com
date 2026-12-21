package com.olgax.hr.integration.leave;

public class UnpaidLeaveProviderException extends RuntimeException {
    public enum Category {
        PENDING_API_CONTRACT,
        PENDING_POLICY,
        UNAVAILABLE,
        TIMEOUT,
        INVALID_RESPONSE
    }

    private final Category category;

    public UnpaidLeaveProviderException(Category category, String message) {
        super(message);
        this.category = category;
    }

    public Category getCategory() {
        return category;
    }
}
