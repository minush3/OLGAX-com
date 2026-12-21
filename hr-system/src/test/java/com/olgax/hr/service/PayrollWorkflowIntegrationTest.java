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
