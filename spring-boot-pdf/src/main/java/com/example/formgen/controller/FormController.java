package com.example.formgen.controller;

import com.example.formgen.model.PdfRequest;
import com.example.formgen.model.PdfResponse;
import com.example.formgen.service.PdfGeneratorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/form")
public class FormController {

    private final PdfGeneratorService pdfService;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Map<String, Map<String, Object>> SAMPLE_DATA = new LinkedHashMap<>();

    static {
        SAMPLE_DATA.put("account-opening", buildAccountSample());
        SAMPLE_DATA.put("credit-card", buildCreditCardSample());
        SAMPLE_DATA.put("wps-account-opening", buildWpsSample());
    }

    public FormController(PdfGeneratorService pdfService) {
        this.pdfService = pdfService;
    }

    @GetMapping("/templates")
    public ResponseEntity<Map<String, Object>> listTemplates() {
        List<String> templates = pdfService.listTemplates();
        Map<String, Object> result = new LinkedHashMap<>();
        for (String name : templates) {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("name", name);
            info.put("hasSampleData", SAMPLE_DATA.containsKey(name));
            if (SAMPLE_DATA.containsKey(name)) {
                info.put("fields", SAMPLE_DATA.get(name).keySet());
            }
            result.put(name, info);
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/generate-pdf")
    public ResponseEntity<PdfResponse> generatePdf(@RequestBody PdfRequest request) {
        if (!pdfService.templateExists(request.template())) {
            return ResponseEntity.badRequest().body(
                    new PdfResponse(null, "Template not found: " + request.template()
                            + ". Available: " + pdfService.listTemplates()));
        }
        String base64 = pdfService.generatePdf(request.template(), new LinkedHashMap<>(request.data()));
        return ResponseEntity.ok(new PdfResponse(base64, request.template() + "_form.pdf"));
    }

    @GetMapping("/sample/{template}")
    public ResponseEntity<PdfResponse> samplePdf(@PathVariable String template) {
        if (!pdfService.templateExists(template)) {
            return ResponseEntity.badRequest().body(
                    new PdfResponse(null, "Template not found: " + template
                            + ". Available: " + pdfService.listTemplates()));
        }

            Map<String, Object> data = SAMPLE_DATA.get(template);
        if (data == null) {
            return ResponseEntity.badRequest().body(
                    new PdfResponse(null, "No sample data for template: " + template
                            + ". Use POST /api/form/generate-pdf with your own data."));
        }

        String base64 = pdfService.generatePdf(template, new LinkedHashMap<>(data));
        return ResponseEntity.ok(new PdfResponse(base64, template + "_sample.pdf"));
    }

    private static Map<String, Object> buildAccountSample() {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("refNo", "ACC-" + System.currentTimeMillis());
        d.put("formDate", LocalDate.now().format(DATE_FMT));
        d.put("firstName", "تاريخ الميلاد");
        d.put("lastName", "Meshram");
        d.put("dateOfBirth", "15/01/1990");
        d.put("gender", "Male");
        d.put("email", "abhay.meshram@example.com");
        d.put("phone", "+971 50 123 4567");
        d.put("emiratesId", "784-1990-1234567-1");
        d.put("passportNumber", "Z1234567");
        d.put("nationality", "Indian");
        d.put("addressLine1", "123 Sheikh Zayed Road");
        d.put("addressLine2", "Business Bay, Tower A, Floor 12");
        d.put("city", "Dubai");
        d.put("country", "UAE");
        d.put("poBox", "12345");
        d.put("accountType", "Savings");
        d.put("currency", "AED");
        d.put("initialDeposit", "10,000 AED");
        d.put("occupation", "Software Engineer");
        d.put("annualIncome", "250,000 AED");
        // CRS tax residency entries (array)
        d.put("taxResidentOther", "Yes");
        d.put("crsEntries", List.of(
                Map.of("country", "India", "tin", "ABCDE1234F", "tinCountry", "India", "reasonNoTin", ""),
                Map.of("country", "United States", "tin", "XXX-XX-1234", "tinCountry", "USA", "reasonNoTin", ""),
                Map.of("country", "Qatar", "tin", "", "tinCountry", "", "reasonNoTin", "TIN not issued by country"),
                Map.of("country", "UAE", "tin", "", "tinCountry", "", "reasonNoTin", "TIN not issued by country")
        ));

        // Nominee — set to "yes" to show, "no" to hide
        d.put("showNominee", "no");
        d.put("nomineeName", "Abhay Meshram");
        d.put("nomineeRelation", "Father");
        d.put("nomineeId", "784-1985-7654321-0");
        d.put("nomineePhone", "+971 55 987 6543");
        return d;
    }

    private static Map<String, Object> buildCreditCardSample() {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("refNo", "CC-" + System.currentTimeMillis());
        d.put("formDate", LocalDate.now().format(DATE_FMT));
        d.put("fullName", "تاريخ الميلاد");
        d.put("dateOfBirth", "15/01/1990");
        d.put("emiratesId", "784-1990-1234567-1");
        d.put("nationality", "Indian");
        d.put("email", "abhay.meshram@example.com");
        d.put("mobile", "+971 50 123 4567");
        d.put("address", "123 Sheikh Zayed Road, Business Bay");
        d.put("city", "Dubai");
        d.put("country", "UAE");
        d.put("poBox", "12345");
        d.put("employerName", "Tech Solutions LLC");
        d.put("designation", "Senior Software Engineer");
        d.put("monthlySalary", "22,000 AED");
        d.put("yearsOfService", "5");
        d.put("cardType", "Visa");
        d.put("cardVariant", "Platinum");
        d.put("creditLimit", "50,000 AED");
        d.put("supplementaryCard", "No");
        d.put("nameOnCard", "ABHAY MESHRAM");
        d.put("statementDelivery", "Email");
        d.put("existingAccountNo", "1234567890");
        d.put("branch", "Business Bay Branch");
        return d;
    }

    private static Map<String, Object> buildWpsSample() {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("corporateName", "Al Rayyan Tech Solutions W.L.L");
        d.put("iban", "QA58 QISB 0000 0000 0012 3456 7890");
        d.put("companyRegNo", "CR-98765");
        d.put("companyEid", "28463710052");
        d.put("eidExpiryDate", "31/12/2027");
        d.put("payerName", "");
        d.put("payerQidEid", "");
        d.put("companyEmail", "hr@alrayyantech.qa");
        d.put("repName", "Abhay Meshram");
        d.put("repQid", "28412345678");
        d.put("repMobile", "+974 5512 3456");
        d.put("userIdThree", "");
        d.put("userIdTwo", "✓");
        d.put("userIdOne", "");
        d.put("methodEmail", "✓");
        d.put("methodSms", "");
        d.put("specialInstruction", "");
        d.put("eStatementYes", "✓");
        d.put("eStatementNo", "");
        d.put("bankAuthSignatory", "");
        d.put("bankSigVerification", "");
        d.put("bankRegCompletedBy", "");
        d.put("bankOfficerName", "");
        return d;
    }
}
