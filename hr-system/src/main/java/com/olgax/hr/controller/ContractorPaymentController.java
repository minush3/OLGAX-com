package com.olgax.hr.controller;

import com.olgax.hr.dto.ContractorPaymentRequestDto;
import com.olgax.hr.dto.ContractorPaymentResponseDto;
import com.olgax.hr.service.ContractorPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/contractor-payments")
@CrossOrigin(origins = "*")
public class ContractorPaymentController {

    private final ContractorPaymentService contractorPaymentService;

    public ContractorPaymentController(ContractorPaymentService contractorPaymentService) {
        this.contractorPaymentService = contractorPaymentService;
    }

    @PostMapping
    public ResponseEntity<ContractorPaymentResponseDto> create(
            @Valid @RequestBody ContractorPaymentRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contractorPaymentService.create(request));
    }

    @GetMapping
    public List<ContractorPaymentResponseDto> findAll() {
        return contractorPaymentService.findAll();
    }

    @GetMapping("/{id}")
    public ContractorPaymentResponseDto findById(@PathVariable Long id) {
        return contractorPaymentService.findById(id);
    }

    @PostMapping("/{id}/synchronize")
    public ContractorPaymentResponseDto synchronize(@PathVariable Long id) {
        return contractorPaymentService.synchronize(id);
    }

    @PutMapping("/{id}")
    public ContractorPaymentResponseDto update(
            @PathVariable Long id, @Valid @RequestBody ContractorPaymentRequestDto request) {
        return contractorPaymentService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        contractorPaymentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
