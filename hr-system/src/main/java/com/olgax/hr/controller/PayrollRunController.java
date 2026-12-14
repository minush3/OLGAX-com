package com.olgax.hr.controller;

import com.olgax.hr.dto.PayrollRunRequestDto;
import com.olgax.hr.dto.PayrollRunResponseDto;
import com.olgax.hr.dto.PayslipResponseDto;
import com.olgax.hr.dto.PayrollStatusRequestDto;
import com.olgax.hr.service.PayslipPdfService;
import com.olgax.hr.service.PayrollService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payroll-runs")
@CrossOrigin(origins = "*")
public class PayrollRunController {

    @Autowired
    private PayrollService payrollService;

    @Autowired
    private PayslipPdfService payslipPdfService;

    @PostMapping
    public ResponseEntity<PayrollRunResponseDto> triggerPayrollRun(
            @Valid @RequestBody PayrollRunRequestDto request) {
        PayrollRunResponseDto response = payrollService.triggerPayrollRun(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<PayrollRunResponseDto>> getAllPayrollRuns() {
        List<PayrollRunResponseDto> runs = payrollService.getAllPayrollRuns();
        return ResponseEntity.ok(runs);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PayrollRunResponseDto> getPayrollRunById(@PathVariable Long id) {
        PayrollRunResponseDto run = payrollService.getPayrollRunById(id);
        return ResponseEntity.ok(run);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<PayrollRunResponseDto> updatePayrollRunStatus(
            @PathVariable Long id, @Valid @RequestBody PayrollStatusRequestDto request) {
        return ResponseEntity.ok(payrollService.updatePayrollRunStatus(id, request.getStatus()));
    }

    @GetMapping("/{id}/payslips")
    public ResponseEntity<List<PayslipResponseDto>> getPayslipsByPayrollRunId(@PathVariable Long id) {
        List<PayslipResponseDto> payslips = payrollService.getPayslipsByPayrollRunId(id);
        return ResponseEntity.ok(payslips);
    }

    @GetMapping("/payslips/{payslipId}")
    public ResponseEntity<PayslipResponseDto> getPayslipById(@PathVariable Long payslipId) {
        PayslipResponseDto payslip = payrollService.getPayslipById(payslipId);
        return ResponseEntity.ok(payslip);
    }

    @GetMapping(value = "/payslips/{payslipId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<ByteArrayResource> downloadPayslipPdf(@PathVariable Long payslipId) {
        byte[] pdf = payslipPdfService.generate(payslipId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payslip-" + payslipId + ".pdf\"")
                .contentLength(pdf.length)
                .body(new ByteArrayResource(pdf));
    }

    @GetMapping("/employees/{employeeId}/payslips")
    public ResponseEntity<List<PayslipResponseDto>> getPayslipsByEmployeeId(@PathVariable Long employeeId) {
        List<PayslipResponseDto> payslips = payrollService.getPayslipsByEmployeeId(employeeId);
        return ResponseEntity.ok(payslips);
    }
}
