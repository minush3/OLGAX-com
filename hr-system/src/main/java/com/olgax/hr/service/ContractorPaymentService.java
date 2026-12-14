package com.olgax.hr.service;

import com.olgax.hr.dto.ContractorPaymentRequestDto;
import com.olgax.hr.dto.ContractorPaymentResponseDto;
import com.olgax.hr.exception.ResourceNotFoundException;
import com.olgax.hr.model.ContractorPayment;
import com.olgax.hr.model.ContractorPaymentStatus;
import com.olgax.hr.model.InvoiceSyncStatus;
import com.olgax.hr.repository.ContractorPaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ContractorPaymentService {

    private final ContractorPaymentRepository contractorPaymentRepository;

    public ContractorPaymentService(ContractorPaymentRepository contractorPaymentRepository) {
        this.contractorPaymentRepository = contractorPaymentRepository;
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
        payment.setCurrency(request.getCurrency() == null ? "LKR" : request.getCurrency());
        payment.setDescription(request.getDescription());
        payment.setInvoiceReference(request.getInvoiceReference());
        payment.setPaymentStatus(request.getPaymentStatus() == null
                ? ContractorPaymentStatus.PENDING : request.getPaymentStatus());
        payment.setInvoiceSyncStatus(request.getInvoiceSyncStatus() == null
                ? InvoiceSyncStatus.NOT_SYNCED : request.getInvoiceSyncStatus());
        return toResponse(contractorPaymentRepository.save(payment));
    }

    public void delete(Long id) {
        contractorPaymentRepository.delete(findEntity(id));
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
                .currency(request.getCurrency() == null ? "LKR" : request.getCurrency())
                .description(request.getDescription())
                .invoiceReference(request.getInvoiceReference())
                .paymentStatus(request.getPaymentStatus() == null
                        ? ContractorPaymentStatus.PENDING : request.getPaymentStatus())
                .invoiceSyncStatus(request.getInvoiceSyncStatus() == null
                        ? InvoiceSyncStatus.NOT_SYNCED : request.getInvoiceSyncStatus())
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
                .paymentStatus(payment.getPaymentStatus() == null
                        ? ContractorPaymentStatus.PENDING : payment.getPaymentStatus())
                .invoiceSyncStatus(payment.getInvoiceSyncStatus() == null
                        ? InvoiceSyncStatus.NOT_SYNCED : payment.getInvoiceSyncStatus())
                .build();
    }
}
