# Bank Form PDF Generator

A Spring Boot REST API that generates bank forms as PDFs with full bilingual support (English + Arabic/RTL). The API accepts form data as JSON and returns the PDF as a Base64 string — ready to embed in any frontend or downstream system.

Designed for **air-gapped / offline environments**: no internet required, no external browser, no OS-level installation beyond Java.

---

## Why Not Chromium / Playwright?

Many HTML-to-PDF approaches rely on a headless Chromium browser (Playwright, Puppeteer, wkhtmltopdf). This project deliberately avoids that for the following reasons:

| Concern | Chromium / Playwright | This project (openhtmltopdf) |
|---------|----------------------|------------------------------|
| Deployment | Requires Chromium binary installed on every server | Single JAR — Java only |
| Offline / air-gapped | Needs internet for browser download | Fully offline |
| Arabic / RTL text | Works but needs careful CSS tuning | Built-in ICU bidi shaping |
| Docker image size | ~500 MB+ with Chromium | ~80 MB JRE + app |
| API integration | Extra process management | Native Java library call |
| Font control | OS fonts or bundled Chrome fonts | Fonts bundled in `forms/fonts/` |
| Linux compatibility | Chromium has many shared-library dependencies | No native deps beyond JRE |

**openhtmltopdf** is a pure-Java library that renders HTML+CSS directly to PDF using Apache PDFBox. It runs wherever Java runs.

---

## Features

- **Bilingual forms** — English and Arabic side-by-side with proper RTL text rendering
- **API-first** — POST JSON, get Base64 PDF back; no file system access needed by the caller
- **Dynamic templates** — Drop a new `.html` file into `forms/templates/` and it's instantly available without restart
- **Template engine** — Built-in `${var}`, `{{#each list}}`, `{{#if cond}}/{{#else}}/{{/if}}` — no Thymeleaf dependency
- **Dynamic table rows** — Pass arrays (e.g. CRS tax residency entries) that expand into table rows at render time
- **Conditional sections** — Show/hide form sections based on data values (e.g. nominee section)
- **Shared CSS** — One `common.css` injected into every template; per-template overrides stay in the HTML file
- **Sample endpoints** — `GET /api/form/sample/{template}` renders any form with dummy data for testing

---

## Tech Stack

| Component | Library / Version | Role |
|-----------|-------------------|------|
| Framework | Spring Boot 3.3, Java 17 | REST API, dependency injection |
| PDF engine | `openhtmltopdf-pdfbox` 1.0.10 | HTML → PDF, pure Java |
| Arabic/RTL | `openhtmltopdf-rtl-support` 1.0.10 | ICU bidi splitter + reorderer |
| Latin font | Inter (bundled `.ttf`) | Clean sans-serif for English |
| Arabic font | Noto Sans Arabic (bundled `.ttf`) | Full Arabic glyph support |
| Build | Maven | Produces a single executable JAR |

No Thymeleaf, no Playwright, no Chromium, no iText7.

---

## Project Structure

```
spring-boot-pdf/
├── forms/                              ← External directory (path configurable)
│   ├── templates/                      ← HTML form templates (hot-reload, no restart)
│   │   ├── account-opening.html
│   │   ├── credit-card.html
│   │   ├── loan-application.html
│   │   └── wps-account-opening.html
│   ├── fonts/                          ← .ttf/.otf auto-registered at startup
│   │   ├── Inter.ttf
│   │   ├── NotoSansArabic-Regular.ttf
│   │   └── NotoSansArabic-Bold.ttf
│   └── css/
│       └── common.css                  ← Shared styles injected into all templates
├── src/main/java/com/example/formgen/
│   ├── controller/FormController.java  ← REST endpoints + sample data
│   ├── service/PdfGeneratorService.java← Template engine + PDF renderer
│   ├── model/PdfRequest.java
│   └── model/PdfResponse.java
└── src/main/resources/
    ├── application.properties
    └── static/index.html               ← Browser test UI at http://localhost:8080
```

---

## Configuration

`src/main/resources/application.properties`:

```properties
server.port=8080
app.cors.allowed-origins=http://localhost:4200,http://localhost:3000
app.forms.base-dir=/path/to/your/forms
```

Set `app.forms.base-dir` to wherever the `forms/` directory lives. This can also be overridden at runtime without rebuilding.

---

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.8+ (or use the included `./mvnw` wrapper)

### Build and Run

```bash
# Clone
git clone https://github.com/abhaymeshram2904/form-generation.git
cd form-generation/spring-boot-pdf

# Build
./mvnw clean package -DskipTests

# Run (forms dir defaults to the path in application.properties)
java -jar target/form-generation-1.0.0.jar

# Run with a custom forms directory (no rebuild needed)
java -jar target/form-generation-1.0.0.jar --app.forms.base-dir=/opt/bank/forms
```

Open **http://localhost:8080** in a browser for the test UI.

---

## API Reference

### List templates
```
GET /api/form/templates
```
Discovers all `.html` files from `forms/templates/` at request time — no restart needed after adding files.

**Response:**
```json
{
  "account-opening": { "name": "account-opening", "hasSampleData": true, "fields": ["refNo", "firstName", ...] },
  "credit-card":     { "name": "credit-card",     "hasSampleData": true, "fields": [...] }
}
```

---

### Download sample PDF
```
GET /api/form/sample/{template}
```
Renders the template with built-in dummy data. Useful for testing and previewing a form layout.

**Response:**
```json
{
  "base64Pdf": "JVBERi0xLjQK...",
  "fileName":  "account-opening_sample.pdf"
}
```

---

### Generate PDF with your data
```
POST /api/form/generate-pdf
Content-Type: application/json

{
  "template": "account-opening",
  "data": {
    "refNo":         "ACC-2026-001",
    "formDate":      "04/07/2026",
    "firstName":     "Abhay",
    "lastName":      "Meshram",
    "taxResidentOther": "Yes",
    "crsEntries": [
      { "country": "India", "tin": "ABCDE1234F", "tinCountry": "India", "reasonNoTin": "" },
      { "country": "Qatar", "tin": "",            "tinCountry": "",      "reasonNoTin": "TIN not issued" }
    ],
    "showNominee":   "yes",
    "nomineeName":   "Jane Doe",
    "nomineeRelation": "Spouse"
  }
}
```

**Response:**
```json
{
  "base64Pdf": "JVBERi0xLjQK...",
  "fileName":  "account-opening_form.pdf"
}
```

Decode the `base64Pdf` string to get the raw PDF bytes.

---

## Template Syntax

Templates are plain HTML. The built-in engine supports:

| Syntax | Description |
|--------|-------------|
| `${field}` | Substitute a simple string value |
| `{{#each listField}}...{{/each}}` | Repeat a block for each item in a list |
| `${_index}` | Current row number (1-based) inside `{{#each}}` |
| `${_rowClass}` | Alternates `""` / `"alt"` — for zebra-stripe table rows |
| `{{#if field}}...{{/if}}` | Render block only if field is truthy |
| `{{#if field}}...{{#else}}...{{/if}}` | Conditional with fallback |

**Truthy rule:** a value is truthy unless it is `null`, `""`, `"false"`, `"no"`, or `"0"`.

**Shared CSS** is injected via `${commonCss}` — every template must include this inside its `<style>` block:
```html
<style>
${commonCss}
/* per-template overrides below */
.header { background-color: #003366; }
</style>
```

---

## Adding a New Form (No Restart)

1. Create `forms/templates/my-form.html` — use `${field}` and the other syntax above
2. Call `GET /api/form/templates` — the new template appears immediately
3. Call `POST /api/form/generate-pdf` with `"template": "my-form"` and your data
4. *(Optional)* Add a `buildMyFormSample()` method in `FormController.java` for a sample endpoint

---

## Arabic / RTL Support

- Wrap Arabic text in an element with `class="ar"` — `common.css` applies `direction: rtl; font-family: NotoArabic` automatically
- The PDF engine applies ICU bidi reordering at render time — no extra configuration needed
- Use `&#160;` instead of `&nbsp;` — openhtmltopdf requires well-formed XML

---

## Available Templates

| Template | Description |
|----------|-------------|
| `account-opening` | Personal bank account opening — includes CRS tax residency table (dynamic rows) and conditional nominee section |
| `credit-card` | Credit card application with employment and card preference details |
| `loan-application` | Loan application form |
| `wps-account-opening` | Wages Protection System (WPS) payroll account registration |

