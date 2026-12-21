package com.olgax.hr.service;

import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollRun;
import com.olgax.hr.model.PayrollStatus;
import com.olgax.hr.model.Payslip;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.PayrollRunRepository;
import com.olgax.hr.repository.PayslipRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class PayslipPdfIntegrationTest {
    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PayrollRunRepository payrollRunRepository;

    @Autowired
    private PayslipRepository payslipRepository;

    @BeforeEach
    void cleanPayslipData() {
        mockMvc = webAppContextSetup(webApplicationContext).build();
        payslipRepository.deleteAll();
        payrollRunRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void downloadsPdfGeneratedFromPersistedPayslipData() throws Exception {
        Payslip payslip = createPersistedPayslip();

        byte[] pdf = mockMvc.perform(get("/api/v1/payroll-runs/payslips/{payslipId}/pdf", payslip.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"payslip-" + payslip.getId() + ".pdf\""))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertTrue(pdf.length > 4);
        assertEquals('%', pdf[0]);
        assertEquals('P', pdf[1]);
        assertEquals('D', pdf[2]);
        assertEquals('F', pdf[3]);
        try (var document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("OLGAX HR - PAYSLIP"));
            assertTrue(text.contains("John Doe (ID " + payslip.getEmployee().getId() + ")"));
            assertTrue(text.contains("Payroll period: 2026-10"));
            assertTrue(text.contains("Basic salary"));
            assertTrue(text.contains("LKR 4000.00"));
            assertTrue(text.contains("Housing allowance"));
            assertTrue(text.contains("LKR 500.00"));
            assertTrue(text.contains("Tax"));
            assertTrue(text.contains("Other deductions"));
            assertTrue(text.contains("Gross pay"));
            assertTrue(text.contains("LKR 4800.00"));
            assertTrue(text.contains("Pending policy / integration"));
            assertTrue(text.contains("Net pay"));
            assertTrue(text.contains("LKR 4350.00"));
            assertTrue(text.contains("Payment date: 2026-11-02"));
            assertTrue(text.contains("Payroll status: APPROVED"));
        }
    }

    @Test
    void returnsNotFoundForMissingPayslip() throws Exception {
        var response = mockMvc.perform(get("/api/v1/payroll-runs/payslips/{payslipId}/pdf", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertTrue(response.contains("Payslip not found"));
    }

    private Payslip createPersistedPayslip() {
        Employee employee = new Employee();
        employee.setFirstName("John");
        employee.setLastName("Doe");
        employee.setEmail("john.doe@example.com");
        employee = employeeRepository.saveAndFlush(employee);

        PayrollRun payrollRun = PayrollRun.builder()
                .period("2026-10")
                .startDate(LocalDate.of(2026, 10, 1))
                .endDate(LocalDate.of(2026, 10, 31))
                .paymentDate(LocalDate.of(2026, 11, 2))
                .status(PayrollStatus.APPROVED)
                .build();
        payrollRun = payrollRunRepository.saveAndFlush(payrollRun);

        Payslip payslip = Payslip.builder()
                .employee(employee)
                .payrollRun(payrollRun)
                .basicSalary(new BigDecimal("4000.00"))
                .housingAllowance(new BigDecimal("500.00"))
                .transportAllowance(new BigDecimal("200.00"))
                .otherAllowances(new BigDecimal("100.00"))
                .totalAllowances(new BigDecimal("800.00"))
                .grossPay(new BigDecimal("4800.00"))
                .taxAmount(new BigDecimal("300.00"))
                .deductionsAmount(new BigDecimal("150.00"))
                .unpaidLeaveDeductionStatus(UnpaidLeaveDeductionStatus.PENDING)
                .totalDeductions(new BigDecimal("450.00"))
                .netPay(new BigDecimal("4350.00"))
                .currency("LKR")
                .status("APPROVED")
                .build();
        return payslipRepository.saveAndFlush(payslip);
    }
}
