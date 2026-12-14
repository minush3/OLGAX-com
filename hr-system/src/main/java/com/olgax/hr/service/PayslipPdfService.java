package com.olgax.hr.service;

import com.olgax.hr.exception.ResourceNotFoundException;
import com.olgax.hr.model.Payslip;
import com.olgax.hr.repository.PayslipRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;

@Service
public class PayslipPdfService {

    private final PayslipRepository payslipRepository;

    public PayslipPdfService(PayslipRepository payslipRepository) {
        this.payslipRepository = payslipRepository;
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
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        20, 50, 740, "OLGAX HR - PAYSLIP");
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 712, "Payroll period: " + payslip.getPayrollRun().getPeriod());
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 694, "Employee: " + employeeName + " (ID " + payslip.getEmployee().getId() + ")");
                drawText(content, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 50, 676, "Email: " + payslip.getEmployee().getEmail());

                PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
                PDType1Font normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                drawText(content, bold, 12, 50, 635, "Earnings and deductions");
                drawText(content, normal, 11, 55, 608, "Basic salary");
                drawText(content, normal, 11, 400, 608, currency + money(payslip.getBasicSalary()));
                drawText(content, normal, 11, 55, 588, "Housing allowance");
                drawText(content, normal, 11, 400, 588, currency + money(payslip.getHousingAllowance()));
                drawText(content, normal, 11, 55, 568, "Transport allowance");
                drawText(content, normal, 11, 400, 568, currency + money(payslip.getTransportAllowance()));
                drawText(content, normal, 11, 55, 548, "Other allowances");
                drawText(content, normal, 11, 400, 548, currency + money(payslip.getOtherAllowances()));
                drawText(content, bold, 11, 55, 518, "Gross pay");
                drawText(content, bold, 11, 400, 518, currency + money(payslip.getGrossPay()));
                drawText(content, normal, 11, 55, 488, "Tax");
                drawText(content, normal, 11, 400, 488, currency + money(payslip.getTaxAmount()));
                drawText(content, normal, 11, 55, 468, "Other deductions");
                drawText(content, normal, 11, 400, 468, currency + money(payslip.getDeductionsAmount()));
                drawText(content, bold, 11, 55, 438, "Total deductions");
                drawText(content, bold, 11, 400, 438, currency + money(payslip.getTotalDeductions()));
                drawText(content, bold, 14, 55, 400, "Net pay");
                drawText(content, bold, 14, 400, 400, currency + money(payslip.getNetPay()));
                drawText(content, normal, 10, 50, 70, "Status: " + payslip.getStatus());
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to generate payslip PDF", exception);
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

    private String toPdfText(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^\\x20-\\x7E]", "?");
    }
}
