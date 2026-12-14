package com.olgax.hr.integration.olgax;

import com.olgax.hr.model.InvoiceSyncStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@ConditionalOnProperty(name = "olgax.invoice.mode", havingValue = "sandbox", matchIfMissing = true)
public class SandboxOlgaxInvoiceAdapter implements OlgaxInvoiceAdapter {
    @Override
    public OlgaxInvoiceResult synchronize(OlgaxInvoiceRequest request) {
        return new OlgaxInvoiceResult(null, InvoiceSyncStatus.SIMULATED, Instant.now(), mode());
    }

    @Override
    public String mode() {
        return "SANDBOX";
    }
}
