package com.example.formgen.service;

import com.openhtmltopdf.bidi.support.ICUBidiReorderer;
import com.openhtmltopdf.bidi.support.ICUBidiSplitter;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PdfGeneratorService {

    @Value("${app.forms.base-dir}")
    private String baseDir;

    private Path templatesDir;
    private Path fontsDir;
    private Path cssDir;

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");
    private static final Pattern EACH_BLOCK = Pattern.compile(
            "\\{\\{#each\\s+(\\w+)}}(.*?)\\{\\{/each}}", Pattern.DOTALL);
    private static final Pattern IF_BLOCK = Pattern.compile(
            "\\{\\{#if\\s+(\\w+)}}(.*?)(?:\\{\\{#else}}(.*?))?\\{\\{/if}}", Pattern.DOTALL);

    @PostConstruct
    public void init() {
        Path base = Path.of(baseDir).toAbsolutePath();
        this.templatesDir = base.resolve("templates");
        this.fontsDir = base.resolve("fonts");
        this.cssDir = base.resolve("css");
    }

    public List<String> listTemplates() {
        List<String> names = new ArrayList<>();
        File[] files = templatesDir.toFile().listFiles((dir, name) -> name.endsWith(".html"));
        if (files != null) {
            for (File f : files) {
                names.add(f.getName().replace(".html", ""));
            }
            Collections.sort(names);
        }
        return names;
    }

    public boolean templateExists(String templateName) {
        return Files.exists(templatesDir.resolve(templateName + ".html"));
    }

    public String generatePdf(String templateName, Map<String, Object> data) {
        try {
            String template = Files.readString(templatesDir.resolve(templateName + ".html"));
            String commonCss = loadAllCss();

            data.put("commonCss", commonCss);

            String html = processTemplate(template, data);

            return renderPdf(html);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read template: " + templateName, e);
        }
    }

    private String processTemplate(String template, Map<String, Object> data) {
        String result = processIfBlocks(template, data);
        result = processEachBlocks(result, data);
        result = replacePlaceholders(result, data);
        return result;
    }

    @SuppressWarnings("unchecked")
    private String processEachBlocks(String template, Map<String, Object> data) {
        Matcher matcher = EACH_BLOCK.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String body = matcher.group(2);
            Object value = data.get(key);

            StringBuilder rows = new StringBuilder();
            if (value instanceof List<?> list) {
                int index = 0;
                for (Object item : list) {
                    if (item instanceof Map<?, ?> map) {
                        Map<String, Object> rowData = new HashMap<>(data);
                        for (Map.Entry<?, ?> e : map.entrySet()) {
                            rowData.put(e.getKey().toString(), e.getValue());
                        }
                        rowData.put("_index", String.valueOf(index + 1));
                        rowData.put("_rowClass", index % 2 == 1 ? "alt" : "");
                        String rowHtml = replacePlaceholders(body, rowData);
                        rowHtml = processIfBlocks(rowHtml, rowData);
                        rows.append(rowHtml);
                    }
                    index++;
                }
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(rows.toString()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String processIfBlocks(String template, Map<String, Object> data) {
        Matcher matcher = IF_BLOCK.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String trueBlock = matcher.group(2);
            String falseBlock = matcher.group(3);

            boolean condition = isTruthy(data.get(key));
            String replacement = condition ? trueBlock : (falseBlock != null ? falseBlock : "");
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private boolean isTruthy(Object value) {
        if (value == null) return false;
        String str = value.toString().trim().toLowerCase();
        return !str.isEmpty() && !str.equals("false") && !str.equals("no") && !str.equals("0");
    }

    private String replacePlaceholders(String template, Map<String, Object> data) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1).trim();
            Object value = data.get(key);
            String replacement = value != null ? Matcher.quoteReplacement(escapeXml(value.toString())) : "";
            matcher.appendReplacement(sb, replacement);
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String escapeXml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private String renderPdf(String html) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.useUnicodeBidiSplitter(new ICUBidiSplitter.ICUBidiSplitterFactory());
            builder.useUnicodeBidiReorderer(new ICUBidiReorderer());
            builder.defaultTextDirection(PdfRendererBuilder.TextDirection.LTR);

            registerFonts(builder);

            builder.withHtmlContent(html, fontsDir.toUri().toString());
            builder.toStream(baos);
            builder.run();

            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            throw new RuntimeException("PDF generation failed: " + e.getMessage(), e);
        }
    }

    private String loadAllCss() {
        try {
            StringBuilder sb = new StringBuilder();
            File[] cssFiles = cssDir.toFile().listFiles((dir, name) -> name.endsWith(".css"));
            if (cssFiles != null) {
                Arrays.sort(cssFiles);
                for (File f : cssFiles) {
                    sb.append(Files.readString(f.toPath()));
                    sb.append("\n");
                }
            }
            return sb.toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to load CSS: " + e.getMessage(), e);
        }
    }

    private void registerFonts(PdfRendererBuilder builder) {
        File[] fontFiles = fontsDir.toFile().listFiles((dir, name) ->
                name.endsWith(".ttf") || name.endsWith(".otf"));
        if (fontFiles == null) return;

        for (File font : fontFiles) {
            String fileName = font.getName().toLowerCase();
            if (fileName.contains("arabic") || fileName.contains("noto")) {
                String family = "NotoArabic";
                if (fileName.contains("bold")) {
                    builder.useFont(font, family, 700, BaseRendererBuilder.FontStyle.NORMAL, true);
                } else {
                    builder.useFont(font, family);
                }
            } else {
                String family = font.getName().replaceAll("(?i)\\.(ttf|otf)$", "")
                        .replaceAll("-Regular$", "").replaceAll("-Bold$", "");
                if (fileName.contains("bold")) {
                    builder.useFont(font, family, 700, BaseRendererBuilder.FontStyle.NORMAL, true);
                } else {
                    builder.useFont(font, family);
                }
            }
        }
    }
}
