package com.olgax.hr.service;

import com.olgax.hr.dto.ContractorPaymentRequestDto;
import com.olgax.hr.dto.ContractorPaymentResponseDto;
import com.olgax.hr.exception.ResourceNotFoundException;
import com.olgax.hr.integration.olgax.OlgaxInvoiceClient;
import com.olgax.hr.integration.olgax.OlgaxInvoiceException;
import com.olgax.hr.integration.olgax.OlgaxInvoiceRequest;
import com.olgax.hr.integration.olgax.OlgaxInvoiceResult;
import com.olgax.hr.model.ContractorPayment;
import com.olgax.hr.model.ContractorPaymentStatus;
import com.olgax.hr.model.InvoiceSyncStatus;
import com.olgax.hr.model.PayrollConstants;
import com.olgax.hr.repository.ContractorPaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.Instant;
import java.util.UUID;

@Service
@Transactional
public class ContractorPaymentService {

    private final ContractorPaymentRepository contractorPaymentRepository;
    private final OlgaxInvoiceClient olgaxInvoiceClient;

    public ContractorPaymentService(
            ContractorPaymentRepository contractorPaymentRepository,
            OlgaxInvoiceClient olgaxInvoiceClient) {
        this.contractorPaymentRepository = contractorPaymentRepository;
        this.olgaxInvoiceClient = olgaxInvoiceClient;
    }

    public ContractorPaymentResponseDto create(ContractorPaymentRequestDto request) {
        return toResponse(contractorPaymentRepository.save(toEntity(request)));
    }

    @Transactional(readOnly = true)
    public List<ContractorPaymentResponseDto> findAll() {
        return contractorPaymentRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ContractorPaymentResponseDto findById(Long id) {
        return toResponse(findEntity(id));
    }

    public ContractorPaymentResponseDto update(Long id, ContractorPaymentRequestDto request) {
        ContractorPayment payment = findEntity(id);
        payment.setContractorName(request.getContractorName());
        payment.setAmount(request.getAmount());
        payment.setPaymentDate(request.getPaymentDate());
        payment.setCurrency(request.getCurrency() == null ? PayrollConstants.DEFAULT_CURRENCY : request.getCurrency());
        payment.setDescription(request.getDescription());
        payment.setInvoiceReference(request.getInvoiceReference());
        payment.setContractorReference(request.getContractorReference());
        payment.setPaymentStatus(request.getPaymentStatus() == null
                ? ContractorPaymentStatus.PENDING : request.getPaymentStatus());
        ensureNotSynchronized(payment);
        return toResponse(contractorPaymentRepository.save(payment));
    }

    public void delete(Long id) {
        ContractorPayment payment = findEntity(id);
        ensureNotSynchronized(payment);
        contractorPaymentRepository.delete(payment);
    }

    public ContractorPaymentResponseDto synchronize(Long id) {
        ContractorPayment payment = contractorPaymentRepository.findByIdForSynchronization(id)
                .orElseThrow(() -> new ResourceNotFoundException("ContractorPayment", "id", id));
        if (payment.getInvoiceSyncStatus() != InvoiceSyncStatus.NOT_SYNCED) {
            return toResponse(payment);
        }

        if (payment.getSynchronizationKey() == null) {
            payment.setSynchronizationKey(UUID.randomUUID().toString());
        }
        payment.setInvoiceSyncStatus(InvoiceSyncStatus.SYNCING);
        payment.setInvoiceSyncMode(olgaxInvoiceClient.mode());
        payment.setLastSynchronizedAt(Instant.now());
        payment.setLastSyncError(null);
        try {
            OlgaxInvoiceResult result = olgaxInvoiceClient.synchronize(new OlgaxInvoiceRequest(
                    payment.getSynchronizationKey(),
                    payment.getContractorReference(),
                    payment.getContractorName(),
                    payment.getInvoiceReference(),
                    payment.getAmount(),
                    payment.getCurrency(),
                    payment.getDescription(),
                    payment.getPaymentDate()));
            payment.setExternalInvoiceReference(result.externalInvoiceReference());
            payment.setInvoiceSyncStatus(result.status());
            payment.setInvoiceSyncMode(result.mode());
            payment.setLastSynchronizedAt(result.synchronizedAt());
        } catch (OlgaxInvoiceException exception) {
            payment.setInvoiceSyncStatus(InvoiceSyncStatus.FAILED);
            payment.setLastSyncError(
                    exception.getCategory() + ": " + truncate(exception.getMessage(), 950));
        }
        return toResponse(contractorPaymentRepository.save(payment));
    }

    private ContractorPayment findEntity(Long id) {
        return contractorPaymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ContractorPayment", "id", id));
    }

    private ContractorPayment toEntity(ContractorPaymentRequestDto request) {
        return ContractorPayment.builder()
                .contractorName(request.getContractorName())
                .amount(request.getAmount())
                .paymentDate(request.getPaymentDate())
                .currency(request.getCurrency() == null ? PayrollConstants.DEFAULT_CURRENCY : request.getCurrency())
                .description(request.getDescription())
                .invoiceReference(request.getInvoiceReference())
                .contractorReference(request.getContractorReference())
                .paymentStatus(request.getPaymentStatus() == null
                        ? ContractorPaymentStatus.PENDING : request.getPaymentStatus())
                .build();
    }

    private ContractorPaymentResponseDto toResponse(ContractorPayment payment) {
        return ContractorPaymentResponseDto.builder()
                .id(payment.getId())
                .contractorName(payment.getContractorName())
                .amount(payment.getAmount())
                .paymentDate(payment.getPaymentDate())
                .currency(payment.getCurrency())
                .description(payment.getDescription())
                .invoiceReference(payment.getInvoiceReference())
                .contractorReference(payment.getContractorReference())
                .externalInvoiceReference(payment.getExternalInvoiceReference())
                .createdAt(payment.getCreatedAt())
                .lastSynchronizedAt(payment.getLastSynchronizedAt())
                .lastSyncError(payment.getLastSyncError())
                .invoiceSyncMode(payment.getInvoiceSyncMode())
                .paymentStatus(payment.getPaymentStatus() == null
                        ? ContractorPaymentStatus.PENDING : payment.getPaymentStatus())
                .invoiceSyncStatus(payment.getInvoiceSyncStatus() == null
                        ? InvoiceSyncStatus.NOT_SYNCED : payment.getInvoiceSyncStatus())
                .build();
    }

    private void ensureNotSynchronized(ContractorPayment payment) {
        if (payment.getInvoiceSyncStatus() != InvoiceSyncStatus.NOT_SYNCED) {
            throw new IllegalArgumentException(
                    "A contractor payment cannot be changed or deleted after synchronization has been attempted.");
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return "Synchronization failed without a provider message.";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
