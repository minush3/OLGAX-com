package com.olgax.hr.service;

import com.olgax.hr.exception.ResourceNotFoundException;
import com.olgax.hr.model.Payslip;
import com.olgax.hr.model.UnpaidLeaveDeductionStatus;
import com.olgax.hr.repository.PayslipRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.Normalizer;

@Service
public class PayslipPdfService {

    private final PayslipRepository payslipRepository;
    private final ResourceLoader resourceLoader;
    private final String organizationName;
    private final String logoLocation;

    public PayslipPdfService(
            PayslipRepository payslipRepository,
            ResourceLoader resourceLoader,
            @Value("${hr.organization.name:OLGAX HR}") String organizationName,
            @Value("${hr.organization.logo:}") String logoLocation) {
        this.payslipRepository = payslipRepository;
        this.resourceLoader = resourceLoader;
        this.organizationName = organizationName;
        this.logoLocation = logoLocation;
    }

    @Transactional(readOnly = true)
    public byte[] generate(Long payslipId) {
        Payslip payslip = payslipRepository.findById(payslipId)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip", "id", payslipId));
        String currency = payslip.getCurrency() == null ? "" : payslip.getCurrency() + " ";
        String employeeName = payslip.getEmployee().getFirstName() + " " + payslip.getEmployee().getLastName();

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            PDImageXObject logo = loadLogo(document);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                if (logo != null) {
                    float scale = 42f / Math.max(logo.getWidth(), logo.getHeight());
                    content.drawImage(logo, 50, 720, logo.getWidth() * scale, logo.getHeight() * scale);
                }
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        20, logo == null ? 50 : 104, 740, organizationName + " - PAYSLIP");
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 712, "Payroll period: " + payslip.getPayrollRun().getPeriod());
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 694, "Employee: " + employeeName + " (ID " + payslip.getEmployee().getId() + ")");
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 676, "Email: " + payslip.getEmployee().getEmail());
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 658, "Payment date: " + display(payslip.getPayrollRun().getPaymentDate()));
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 640, "Payroll status: " + payslip.getPayrollRun().getStatus());

                PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
                PDType1Font normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                drawText(content, bold, 12, 50, 610, "Earnings and deductions");
                drawText(content, normal, 11, 55, 584, "Basic salary");
                drawText(content, normal, 11, 400, 584, currency + money(payslip.getBasicSalary()));
                drawText(content, normal, 11, 55, 564, "Housing allowance");
                drawText(content, normal, 11, 400, 564, currency + money(payslip.getHousingAllowance()));
                drawText(content, normal, 11, 55, 544, "Transport allowance");
                drawText(content, normal, 11, 400, 544, currency + money(payslip.getTransportAllowance()));
                drawText(content, normal, 11, 55, 524, "Other allowances");
                drawText(content, normal, 11, 400, 524, currency + money(payslip.getOtherAllowances()));
                drawText(content, bold, 11, 55, 494, "Gross pay");
                drawText(content, bold, 11, 400, 494, currency + money(payslip.getGrossPay()));
                drawText(content, normal, 11, 55, 464, "Tax");
                drawText(content, normal, 11, 400, 464, currency + money(payslip.getTaxAmount()));
                drawText(content, normal, 11, 55, 444, "Other deductions");
                drawText(content, normal, 11, 400, 444, currency + money(payslip.getDeductionsAmount()));
                drawText(content, normal, 11, 55, 424, "Unpaid-leave deduction");
                String leaveDeduction = payslip.getUnpaidLeaveDeductionStatus() == UnpaidLeaveDeductionStatus.APPLIED
                        ? currency + money(payslip.getUnpaidLeaveDeductionAmount())
                        : "Pending policy / integration";
                drawText(content, normal, 11, 400, 424, leaveDeduction);
                drawText(content, bold, 11, 55, 394, "Total deductions");
                drawText(content, bold, 11, 400, 394, currency + money(payslip.getTotalDeductions()));
                drawText(content, bold, 14, 55, 356, "Net pay");
                drawText(content, bold, 14, 400, 356, currency + money(payslip.getNetPay()));
                drawText(content, normal, 10, 50, 70, "Payslip status: " + payslip.getStatus());
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to generate payslip PDF", exception);
        }
    }

    private PDImageXObject loadLogo(PDDocument document) {
        if (logoLocation == null || logoLocation.isBlank()) {
            return null;
        }
        Resource resource = resourceLoader.getResource(logoLocation);
        try (InputStream input = resource.getInputStream()) {
            return PDImageXObject.createFromByteArray(document, input.readAllBytes(), "organization-logo");
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load the configured organization logo", exception);
        }
    }

    private void drawText(PDPageContentStream content, PDType1Font font, int size,
                          int x, int y, String value) throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(toPdfText(value));
        content.endText();
    }

    private String money(BigDecimal amount) {
        return amount == null ? "0.00" : amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private String display(Object value) {
        return value == null ? "Not set" : value.toString();
    }

    private String toPdfText(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^\\x20-\\x7E]", "?");
    }
}
