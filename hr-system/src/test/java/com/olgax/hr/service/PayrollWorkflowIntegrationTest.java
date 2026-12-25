package com.olgax.hr.service;

import com.olgax.hr.model.Deduction;
import com.olgax.hr.model.DeductionType;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.PayrollRun;
import com.olgax.hr.model.PayrollStatus;
import com.olgax.hr.model.Payslip;
import com.olgax.hr.model.SalaryStructure;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.PayrollRunRepository;
import com.olgax.hr.repository.PayslipRepository;
import com.olgax.hr.repository.SalaryStructureRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@SpringBootTest
class PayrollWorkflowIntegrationTest {
    private static final String PERIOD = "2099-12";
    private static final LocalDate START_DATE = LocalDate.of(2099, 12, 1);
    private static final LocalDate END_DATE = LocalDate.of(2099, 12, 31);

    private MockMvc mockMvc;
    private Long employeeId;
    private Long salaryStructureId;
    private Long payrollRunId;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private SalaryStructureRepository salaryStructureRepository;

    @Autowired
    private PayrollRunRepository payrollRunRepository;

    @Autowired
    private PayslipRepository payslipRepository;

    @Test
    void rejectsMissingPayrollFieldsWithControllerValidation() throws Exception {
        mockMvc.perform(post("/api/v1/payroll-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "period": "",
                                  "startDate": null,
                                  "endDate": null
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.period").exists())
                .andExpect(jsonPath("$.validationErrors.startDate").exists())
                .andExpect(jsonPath("$.validationErrors.endDate").exists());
    }

    @Test
    void rejectsMalformedPayrollPeriodWithControllerValidation() throws Exception {
        mockMvc.perform(post("/api/v1/payroll-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "period": "2026-13",
                                  "startDate": "2026-10-01",
                                  "endDate": "2026-10-31"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.period").exists());
    }

    @Test
    void rejectsMalformedJsonAndOversizedPayrollNotes() throws Exception {
        mockMvc.perform(post("/api/v1/payroll-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Request body is invalid or contains an unsupported value"));

        mockMvc.perform(post("/api/v1/payroll-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "period": "2026-10",
                                  "startDate": "2026-10-01",
                                  "endDate": "2026-10-31",
                                  "notes": "%s"
                                }
                                """.formatted("x".repeat(1001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.notes").exists());
    }

    @Test
    void rejectsMissingSalaryStructureFieldsWithControllerValidation() throws Exception {
        mockMvc.perform(post("/api/v1/salary-structures")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "basicSalary": -100,
                                  "housingAllowance": -1,
                                  "effectiveDate": null,
                                  "currency": "usd"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.employeeId").exists())
                .andExpect(jsonPath("$.validationErrors.basicSalary").exists())
                .andExpect(jsonPath("$.validationErrors.housingAllowance").exists())
                .andExpect(jsonPath("$.validationErrors.effectiveDate").exists())
                .andExpect(jsonPath("$.validationErrors.currency").exists());
    }

    @Test
    void returnsNotFoundForUnknownPayrollRunAndPayslip() throws Exception {
        mockMvc.perform(get("/api/v1/payroll-runs/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(
                        "PayrollRun not found with id: '999999'"));

        mockMvc.perform(get("/api/v1/payroll-runs/payslips/{payslipId}", 999998L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(
                        "Payslip not found with id: '999998'"));
    }

    @Test
    void rejectsInvalidPayrollStatusAndInvalidStatusPayload() throws Exception {
        mockMvc.perform(patch("/api/v1/payroll-runs/{id}/status", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/payroll-runs/{id}/status", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NOT_A_STATUS\"}"))
                .andExpect(status().isBadRequest());
    }

    @BeforeEach
    void setUp() {
        mockMvc = webAppContextSetup(webApplicationContext).build();

        Employee employee = new Employee();
        employee.setFirstName("Payroll");
        employee.setLastName("Review");
        employee.setEmail("payroll-review-" + UUID.randomUUID() + "@example.test");
        employee = employeeRepository.saveAndFlush(employee);
        employeeId = employee.getId();

        SalaryStructure structure = SalaryStructure.builder()
                .employee(employee)
                .basicSalary(new BigDecimal("1000.00"))
                .housingAllowance(new BigDecimal("100.00"))
                .transportAllowance(BigDecimal.ZERO)
                .otherAllowances(BigDecimal.ZERO)
                .currency("LKR")
                .effectiveDate(START_DATE)
                .active(true)
                .build();
        structure.addDeduction(Deduction.builder()
                .name("Income Tax")
                .type(DeductionType.PERCENTAGE)
                .percentage(new BigDecimal("10.00"))
                .amount(BigDecimal.ZERO)
                .tax(true)
                .build());
        structure.addDeduction(Deduction.builder()
                .name("Health Insurance")
                .type(DeductionType.FIXED)
                .amount(new BigDecimal("25.00"))
                .build());
        structure = salaryStructureRepository.saveAndFlush(structure);
        salaryStructureId = structure.getId();
    }

    @AfterEach
    void cleanUp() {
        if (payrollRunId != null) {
            payrollRunRepository.findById(payrollRunId).ifPresent(payrollRunRepository::delete);
        }
        if (salaryStructureId != null) {
            salaryStructureRepository.deleteById(salaryStructureId);
        }
        if (employeeId != null) {
            employeeRepository.deleteById(employeeId);
        }
    }

    @Test
    void createsPersistsApprovesPaysAndDownloadsTheDatabaseBackedPayslip() throws Exception {
        String request = """
                {
                  "period": "%s",
                  "startDate": "%s",
                  "endDate": "%s",
                  "paymentDate": "%s",
                  "employeeIds": [%d]
                }
                """.formatted(PERIOD, START_DATE, END_DATE, END_DATE, employeeId);

        mockMvc.perform(post("/api/v1/payroll-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.totalGrossPay").value(1100.0))
                .andExpect(jsonPath("$.totalTax").value(100.0))
                .andExpect(jsonPath("$.totalDeductions").value(125.0))
                .andExpect(jsonPath("$.totalNetPay").value(975.0))
                .andExpect(jsonPath("$.payslips[0].unpaidLeaveDeductionStatus").value("PENDING"))
                .andExpect(jsonPath("$.payslips[0].id").exists());
        payrollRunId = payrollRunRepository.findByPeriod(PERIOD).orElseThrow().getId();
        long payslipId = payslipRepository.findByPayrollRunId(payrollRunId).get(0).getId();

        PayrollRun persistedRun = payrollRunRepository.findById(payrollRunId).orElseThrow();
        Payslip persistedPayslip = payslipRepository.findById(payslipId).orElseThrow();
        assertEquals(PayrollStatus.DRAFT, persistedRun.getStatus());
        assertEquals(1, payslipRepository.findByPayrollRunId(payrollRunId).size());
        assertEquals(new BigDecimal("975.00"), persistedPayslip.getNetPay());
        assertEquals(UnpaidLeaveDeductionStatus.PENDING, persistedPayslip.getUnpaidLeaveDeductionStatus());
        assertNull(persistedPayslip.getUnpaidLeaveDeductionAmount());

        mockMvc.perform(post("/api/v1/payroll-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/payroll-runs/{id}/status", payrollRunId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/payroll-runs/{id}/status", payrollRunId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isBadRequest());

        persistedPayslip.setUnpaidLeaveDeductionStatus(UnpaidLeaveDeductionStatus.APPLIED);
        persistedPayslip.setUnpaidLeaveDeductionAmount(BigDecimal.ZERO);
        payslipRepository.saveAndFlush(persistedPayslip);

        mockMvc.perform(patch("/api/v1/payroll-runs/{id}/status", payrollRunId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(patch("/api/v1/payroll-runs/{id}/status", payrollRunId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        assertEquals(PayrollStatus.PAID, payrollRunRepository.findById(payrollRunId).orElseThrow().getStatus());
        assertEquals("PAID", payslipRepository.findById(payslipId).orElseThrow().getStatus());

        byte[] pdf = mockMvc.perform(get("/api/v1/payroll-runs/payslips/{payslipId}/pdf", payslipId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"payslip-" + payslipId + ".pdf\""))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertTrue(pdf.length > 4);
        assertEquals('%', pdf[0]);
        assertEquals('P', pdf[1]);
        assertEquals('D', pdf[2]);
        assertEquals('F', pdf[3]);
    }
}
