package com.olgax.hr.integration.olgax;

import com.olgax.hr.model.InvoiceSyncStatus;
import org.springframework.stereotype.Service;

import java.util.EnumSet;

@Service
public class OlgaxInvoiceClient {
    private final OlgaxInvoiceAdapter adapter;

    public OlgaxInvoiceClient(OlgaxInvoiceAdapter adapter) {
        this.adapter = adapter;
    }

    public OlgaxInvoiceResult synchronize(OlgaxInvoiceRequest request) {
        OlgaxInvoiceResult result = adapter.synchronize(request);
        if (result == null
                || !EnumSet.of(InvoiceSyncStatus.SYNCED, InvoiceSyncStatus.SIMULATED).contains(result.status())
                || result.synchronizedAt() == null
                || result.mode() == null
                || result.mode().isBlank()
                || (result.status() == InvoiceSyncStatus.SYNCED
                    && (result.externalInvoiceReference() == null || result.externalInvoiceReference().isBlank()))) {
            throw new OlgaxInvoiceException(
                    OlgaxInvoiceException.Category.INVALID_RESPONSE,
                    "Olgax Invoice adapter returned an invalid synchronization result.");
        }
        return result;
    }

    public String mode() {
        return adapter.mode();
    }
}
