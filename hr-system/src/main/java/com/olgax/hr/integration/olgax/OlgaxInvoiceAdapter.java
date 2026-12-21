package com.olgax.hr.integration.olgax;

public interface OlgaxInvoiceAdapter {
    OlgaxInvoiceResult synchronize(OlgaxInvoiceRequest request);

    String mode();
}
