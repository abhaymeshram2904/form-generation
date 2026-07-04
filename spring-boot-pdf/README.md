# Bank Form PDF Generator

A Spring Boot service that generates bank forms as PDFs with bilingual (English + Arabic/RTL) support. Returns PDF as Base64 — no external browser, no internet, no OS-level dependencies required.

---

## Tech Stack

| Component | Choice | Why |
|-----------|--------|-----|
| PDF engine | `openhtmltopdf` 1.0.10 | Pure Java, no Chromium/Playwright |
| Arabic/RTL | `openhtmltopdf-rtl-support` | ICU bidi shaping built-in |
| Fonts | Bundled `.ttf` in `forms/fonts/` | No @font-face, no network |
| Templates | Plain HTML with `${var}` syntax | No Thymeleaf, hot-reload |
| Framework | Spring Boot 3.3, Java 17 | Minimal JAR, runs anywhere |

---

## Project Structure

```
spring-boot-pdf/
├── forms/                         ← External directory (configurable)
│   ├── templates/                 ← HTML form templates (hot-reload)
│   │   ├── account-opening.html
│   │   ├── credit-card.html
│   │   ├── loan-application.html
│   │   └── wps-account-opening.html
│   ├── fonts/                     ← .ttf/.otf — auto-registered at startup
│   │   ├── Inter.ttf
│   │   ├── NotoSansArabic-Regular.ttf
│   │   └── NotoSansArabic-Bold.ttf
│   └── css/
│       └── common.css             ← Injected into every template
├── src/main/java/com/example/formgen/
│   ├── controller/FormController.java
│   ├── service/PdfGeneratorService.java
│   ├── model/PdfRequest.java
│   └── model/PdfResponse.java
└── src/main/resources/
    ├── application.properties
    └── static/index.html          ← Simple test UI at http://localhost:8080
```

---

## Configuration

`src/main/resources/application.properties`:

```properties
server.port=8080
app.cors.allowed-origins=http://localhost:4200,http://localhost:3000
app.forms.base-dir=/path/to/your/forms
```

Change `app.forms.base-dir` to point to wherever the `forms/` directory lives on the target machine.

---

## Running

```bash
# Build
./mvnw clean package -DskipTests

# Run
java -jar target/form-generation-1.0.0.jar

# Or: set forms dir at runtime (no rebuild needed)
java -jar target/form-generation-1.0.0.jar --app.forms.base-dir=/opt/bank/forms
```

Test UI is available at **http://localhost:8080** once started.

---

## API

### List available templates
```
GET /api/form/templates
```
Returns all `.html` files discovered from `forms/templates/` — no restart needed after adding new files.

**Response:**
```json
{
  "account-opening": { "name": "account-opening", "hasSampleData": true, "fields": [...] },
  "credit-card":     { "name": "credit-card",     "hasSampleData": true, "fields": [...] }
}
```

---

### Download sample PDF
```
GET /api/form/sample/{template}
```

**Response:**
```json
{
  "base64Pdf": "JVBERi0xLjQK...",
  "fileName":  "account-opening_sample.pdf"
}
```

---

### Generate PDF with dynamic data
```
POST /api/form/generate-pdf
Content-Type: application/json

{
  "template": "account-opening",
  "data": {
    "refNo":       "ACC-001",
    "formDate":    "04/07/2026",
    "firstName":   "Abhay",
    "lastName":    "Meshram",
    "crsEntries": [
      { "country": "India", "tin": "ABCDE1234F", "tinCountry": "India", "reasonNoTin": "" }
    ],
    "showNominee": "yes",
    "nomineeName": "Jane Doe"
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

---

## Template Syntax

Templates are plain HTML files. The service processes them with a lightweight built-in engine — no external library needed.

| Syntax | Description |
|--------|-------------|
| `${field}` | Simple value substitution |
| `{{#each listField}}...{{/each}}` | Loop over a list of objects |
| `${_index}` | Row number inside `{{#each}}` (1-based) |
| `${_rowClass}` | Alternates `""` / `"alt"` for zebra striping |
| `{{#if field}}...{{/if}}` | Show block if field is truthy |
| `{{#if field}}...{{#else}}...{{/if}}` | If/else |

**Truthy** = not `null`, not `""`, not `"false"`, not `"no"`, not `"0"`.

**CSS** is shared via `${commonCss}` — include this placeholder inside `<style>` in every template:
```html
<style>
${commonCss}
/* your per-template overrides here */
</style>
```

---

## Adding a New Form

1. Create `forms/templates/my-new-form.html` using the syntax above
2. The template is immediately available at `GET /api/form/templates` — **no restart required**
3. To add sample data, add a `buildMyNewFormSample()` entry in `FormController.java`

---

## Arabic / RTL Support

- Use `class="ar"` on any element that contains Arabic text — common.css applies `direction: rtl; font-family: NotoArabic`
- The PDF engine uses ICU bidi reordering automatically — no extra configuration needed
- Avoid `&nbsp;` in templates — use `&#160;` instead (openhtmltopdf requires valid XML)

---

## Available Templates

| Template | Description |
|----------|-------------|
| `account-opening` | Personal account opening with CRS table, conditional nominee section |
| `credit-card` | Credit card application |
| `loan-application` | Loan application form |
| `wps-account-opening` | Wages Protection System (WPS) payroll account registration |
