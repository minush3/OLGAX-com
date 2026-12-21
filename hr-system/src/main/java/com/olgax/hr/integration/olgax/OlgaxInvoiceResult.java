package com.olgax.hr.integration.olgax;

import com.olgax.hr.model.InvoiceSyncStatus;

import java.time.Instant;

public record OlgaxInvoiceResult(
        String externalInvoiceReference,
        InvoiceSyncStatus status,
        Instant synchronizedAt,
        String mode) {
}
