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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@SpringBootTest
class ContractorPaymentIntegrationTest {
    private MockMvc mockMvc;

    @Autowired
    private ContractorPaymentService service;

    @Autowired
    private ContractorPaymentRepository repository;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @BeforeEach
    void cleanPayments() {
        mockMvc = webAppContextSetup(webApplicationContext).build();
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

    @Test
    void rejectsInvalidContractorPaymentValuesThroughTheApi() throws Exception {
        mockMvc.perform(post("/api/v1/contractor-payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "contractorName": "",
                                  "amount": -1,
                                  "paymentDate": null,
                                  "currency": "usd"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.contractorName").exists())
                .andExpect(jsonPath("$.validationErrors.amount").exists())
                .andExpect(jsonPath("$.validationErrors.paymentDate").exists())
                .andExpect(jsonPath("$.validationErrors.currency").exists());
    }

    @Test
    void returnsNotFoundForUnknownContractorPayment() throws Exception {
        mockMvc.perform(get("/api/v1/contractor-payments/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(
                        "ContractorPayment not found with id: '999999'"));
    }
}
