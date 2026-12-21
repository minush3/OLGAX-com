package com.olgax.hr.integration.olgax;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OlgaxInvoiceRequest(
        String synchronizationKey,
        String contractorReference,
        String contractorName,
        String invoiceReference,
        BigDecimal amount,
        String currency,
        String description,
        LocalDate paymentDate) {
}
