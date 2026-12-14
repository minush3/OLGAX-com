package com.olgax.hr.integration.olgax;

import com.olgax.hr.model.InvoiceSyncStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OlgaxInvoiceClientTest {
    @Test
    void rejectsMalformedAdapterResultInsteadOfReportingSynchronization() {
        OlgaxInvoiceAdapter adapter = new OlgaxInvoiceAdapter() {
            @Override
            public OlgaxInvoiceResult synchronize(OlgaxInvoiceRequest request) {
                return new OlgaxInvoiceResult(null, InvoiceSyncStatus.SYNCED, Instant.now(), "REAL");
            }

            @Override
            public String mode() {
                return "REAL";
            }
        };
        OlgaxInvoiceClient client = new OlgaxInvoiceClient(adapter);

        OlgaxInvoiceException exception = assertThrows(
                OlgaxInvoiceException.class,
                () -> client.synchronize(null));

        assertEquals(OlgaxInvoiceException.Category.INVALID_RESPONSE, exception.getCategory());
    }
}
