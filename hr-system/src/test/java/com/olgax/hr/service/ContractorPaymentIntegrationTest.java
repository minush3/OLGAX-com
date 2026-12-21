package com.olgax.hr.service;

import com.olgax.hr.dto.ContractorPaymentRequestDto;
import com.olgax.hr.model.ContractorPayment;
import com.olgax.hr.model.ContractorPaymentStatus;
import com.olgax.hr.model.InvoiceSyncStatus;
import com.olgax.hr.repository.ContractorPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ContractorPaymentIntegrationTest {
    @Autowired
    private ContractorPaymentService service;

    @Autowired
    private ContractorPaymentRepository repository;

    @BeforeEach
    void cleanPayments() {
        repository.deleteAll();
    }

    @Test
    void createsAndSynchronizesPaymentOnlyInSandboxAndIgnoresDuplicateRequest() {
        ContractorPaymentRequestDto request = new ContractorPaymentRequestDto();
        request.setContractorName("Example contractor");
        request.setContractorReference("contractor-42");
        request.setInvoiceReference("invoice-19");
        request.setAmount(new BigDecimal("125.50"));
        request.setCurrency("LKR");
        request.setPaymentDate(LocalDate.of(2026, 12, 1));
        request.setDescription("Consulting services");

        var created = service.create(request);
        ContractorPayment persisted = repository.findById(created.getId()).orElseThrow();
        assertNotNull(persisted.getCreatedAt());
        assertNotNull(persisted.getSynchronizationKey());
        assertEquals(InvoiceSyncStatus.NOT_SYNCED, created.getInvoiceSyncStatus());

        var synchronizedPayment = service.synchronize(created.getId());
        var duplicateAttempt = service.synchronize(created.getId());

        assertEquals(InvoiceSyncStatus.SIMULATED, synchronizedPayment.getInvoiceSyncStatus());
        assertEquals("SANDBOX", synchronizedPayment.getInvoiceSyncMode());
        assertNull(synchronizedPayment.getExternalInvoiceReference());
        assertNotNull(synchronizedPayment.getLastSynchronizedAt());
        assertEquals(ContractorPaymentStatus.PENDING, synchronizedPayment.getPaymentStatus());
        assertEquals(InvoiceSyncStatus.SIMULATED, duplicateAttempt.getInvoiceSyncStatus());
        assertEquals(1, repository.count());
    }
}
