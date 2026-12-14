package com.olgax.hr.service;

import com.olgax.hr.integration.olgax.OlgaxInvoiceClient;
import com.olgax.hr.integration.olgax.OlgaxInvoiceException;
import com.olgax.hr.integration.olgax.OlgaxInvoiceRequest;
import com.olgax.hr.model.ContractorPayment;
import com.olgax.hr.model.InvoiceSyncStatus;
import com.olgax.hr.repository.ContractorPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ContractorPaymentServiceTest {
    @Mock
    private ContractorPaymentRepository repository;

    @Mock
    private OlgaxInvoiceClient invoiceClient;

    private ContractorPaymentService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new ContractorPaymentService(repository, invoiceClient);
    }

    @Test
    void storesTimeoutAndDoesNotSubmitAgainAfterFailure() {
        ContractorPayment payment = ContractorPayment.builder()
                .id(15L)
                .contractorName("Example contractor")
                .contractorReference("contractor-15")
                .invoiceReference("invoice-15")
                .amount(new BigDecimal("25.75"))
                .currency("LKR")
                .paymentDate(LocalDate.of(2026, 12, 1))
                .invoiceSyncStatus(InvoiceSyncStatus.NOT_SYNCED)
                .build();
        when(repository.findByIdForSynchronization(15L)).thenReturn(Optional.of(payment));
        when(invoiceClient.mode()).thenReturn("SANDBOX");
        when(invoiceClient.synchronize(any())).thenThrow(new OlgaxInvoiceException(
                OlgaxInvoiceException.Category.TIMEOUT, "Provider timed out."));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var failed = service.synchronize(15L);
        var repeated = service.synchronize(15L);

        assertEquals(InvoiceSyncStatus.FAILED, failed.getInvoiceSyncStatus());
        assertEquals("TIMEOUT: Provider timed out.", failed.getLastSyncError());
        assertEquals(InvoiceSyncStatus.FAILED, repeated.getInvoiceSyncStatus());
        ArgumentCaptor<OlgaxInvoiceRequest> requestCaptor = ArgumentCaptor.forClass(OlgaxInvoiceRequest.class);
        verify(invoiceClient, times(1)).synchronize(requestCaptor.capture());
        assertEquals("contractor-15", requestCaptor.getValue().contractorReference());
        assertEquals("invoice-15", requestCaptor.getValue().invoiceReference());
        assertEquals(new BigDecimal("25.75"), requestCaptor.getValue().amount());
        assertEquals("LKR", requestCaptor.getValue().currency());
        assertEquals(payment.getSynchronizationKey(), requestCaptor.getValue().synchronizationKey());
    }

    @Test
    void storesUnavailableServiceError() {
        ContractorPayment payment = ContractorPayment.builder()
                .id(16L)
                .contractorName("Example contractor")
                .invoiceSyncStatus(InvoiceSyncStatus.NOT_SYNCED)
                .build();
        when(repository.findByIdForSynchronization(16L)).thenReturn(Optional.of(payment));
        when(invoiceClient.mode()).thenReturn("SANDBOX");
        when(invoiceClient.synchronize(any())).thenThrow(new OlgaxInvoiceException(
                OlgaxInvoiceException.Category.UNAVAILABLE, "Provider is unavailable."));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var failed = service.synchronize(16L);

        assertEquals(InvoiceSyncStatus.FAILED, failed.getInvoiceSyncStatus());
        assertEquals("UNAVAILABLE: Provider is unavailable.", failed.getLastSyncError());
    }
}
