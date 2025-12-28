package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.exception.ApiException;
import com.seekerhut.pdf2word.model.OcrElement;
import com.seekerhut.pdf2word.model.OcrPage;
import org.docx4j.XmlUtils;
import org.docx4j.wml.Body;
import org.docx4j.wml.P;
import org.docx4j.wml.SdtBlock;
import org.docx4j.wml.Tbl;
import org.springframework.stereotype.Service;

import jakarta.xml.bind.JAXBElement;
import javax.xml.namespace.QName;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class XmlFragmentService {
    private static final String WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final Pattern AMP_PATTERN = Pattern.compile("&(?!amp;|lt;|gt;|apos;|quot;|#\\d+;|#x[0-9a-fA-F]+;)");
    private static final Pattern ALLOWED_BLOCKS = Pattern.compile(
            "(<w:p\\b[\\s\\S]*?</w:p>|<w:tbl\\b[\\s\\S]*?</w:tbl>|<w:sdt\\b[\\s\\S]*?</w:sdt>|" +
                    "<w:bookmarkStart\\b[^>]*/>|<w:bookmarkEnd\\b[^>]*/>)",
            Pattern.CASE_INSENSITIVE);

    public XmlFragment sanitize(String raw) {
        String cleaned = normalize(raw);
        if (cleaned.isBlank()) {
            throw new ApiException("E_XML_EMPTY", "XML片段为空");
        }
        ApiException lastException = null;
        try {
            return buildFragment(cleaned, List.of());
        } catch (ApiException ex) {
            lastException = ex;
        }

        String extracted = extractAllowedBlocks(cleaned);
        if (!extracted.isBlank() && !extracted.equals(cleaned)) {
            try {
                return buildFragment(extracted, List.of("EXTRACTED_BLOCKS"));
            } catch (ApiException ex) {
                lastException = ex;
            }
        }

        if (lastException != null) {
            throw lastException;
        }
        throw new ApiException("E_XML_PARSE", "XML解析失败");
    }

    public XmlFragment fromPlainText(String text) {
        String normalized = text == null ? "" : text.trim();
        List<String> lines = new ArrayList<>();
        if (!normalized.isEmpty()) {
            for (String line : normalized.split("\\r?\\n")) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    lines.add(trimmed);
                }
            }
        }
        if (lines.isEmpty()) {
            lines.add("");
        }
        StringBuilder xml = new StringBuilder();
        for (String line : lines) {
            xml.append("<w:p><w:r><w:t>")
                    .append(escapeXml(line))
                    .append("</w:t></w:r></w:p>");
        }
        Body body = parseBody(xml.toString());
        return new XmlFragment(xml.toString(), new ArrayList<>(body.getContent()), List.of());
    }

    public XmlFragment fromOcrPage(OcrPage page) {
        if (page == null || page.getElements() == null || page.getElements().isEmpty()) {
            return fromPlainText("");
        }
        StringBuilder xml = new StringBuilder();
        for (OcrElement element : page.getElements()) {
            if (element == null) {
                continue;
            }
            String type = element.getType();
            if ("table".equalsIgnoreCase(type) && element.getRows() != null && !element.getRows().isEmpty()) {
                xml.append(buildTableXml(element.getRows()));
                continue;
            }
            String text = element.getText();
            if (text == null) {
                text = "";
            }
            xml.append("<w:p><w:r><w:t>")
                    .append(escapeXml(text))
                    .append("</w:t></w:r></w:p>");
        }
        if (xml.length() == 0) {
            xml.append("<w:p><w:r><w:t></w:t></w:r></w:p>");
        }
        Body body = parseBody(xml.toString());
        return new XmlFragment(xml.toString(), new ArrayList<>(body.getContent()), List.of());
    }

    private Body parseBody(String fragment) {
        String wrapped = "<w:body xmlns:w=\"" + WORD_NS + "\">" + fragment + "</w:body>";
        try {
            Object parsed = XmlUtils.unmarshalString(wrapped);
            if (parsed instanceof Body) {
                return (Body) parsed;
            }
            if (parsed instanceof JAXBElement) {
                Object value = ((JAXBElement<?>) parsed).getValue();
                if (value instanceof Body) {
                    return (Body) value;
                }
            }
        } catch (Exception ex) {
            throw new ApiException("E_XML_PARSE", "XML解析失败");
        }
        throw new ApiException("E_XML_PARSE", "XML解析失败");
    }

    private String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String content = stripCodeFence(raw.trim());
        content = stripXmlDeclaration(content);
        content = extractBodyContent(content);
        content = wrapInlineTags(content);
        content = trimToXmlEnvelope(content);
        content = stripInvalidXmlChars(content);
        content = escapeLooseAmpersands(content);
        return content.trim();
    }

    private String stripCodeFence(String content) {
        int firstFence = content.indexOf("```");
        if (firstFence < 0) {
            return content;
        }
        int secondFence = content.indexOf("```", firstFence + 3);
        if (secondFence > firstFence) {
            return content.substring(firstFence + 3, secondFence).trim();
        }
        return content;
    }

    private String stripXmlDeclaration(String content) {
        if (content.startsWith("<?xml")) {
            int end = content.indexOf("?>");
            if (end > 0 && end + 2 < content.length()) {
                return content.substring(end + 2).trim();
            }
        }
        return content;
    }

    private String extractBodyContent(String content) {
        String lower = content.toLowerCase();
        int bodyStart = lower.indexOf("<w:body");
        if (bodyStart < 0) {
            return content;
        }
        int bodyStartEnd = content.indexOf(">", bodyStart);
        if (bodyStartEnd < 0) {
            return content;
        }
        int bodyEnd = lower.indexOf("</w:body>", bodyStartEnd);
        if (bodyEnd < 0) {
            return content.substring(bodyStartEnd + 1);
        }
        return content.substring(bodyStartEnd + 1, bodyEnd);
    }

    private String trimToXmlEnvelope(String content) {
        int first = content.indexOf('<');
        int last = content.lastIndexOf('>');
        if (first >= 0 && last > first) {
            return content.substring(first, last + 1);
        }
        return content;
    }

    private String wrapInlineTags(String content) {
        StringBuilder result = new StringBuilder();
        int index = 0;
        while (true) {
            int pStart = content.indexOf("<w:p", index);
            if (pStart < 0) {
                result.append(content.substring(index));
                break;
            }
            int pStartEnd = content.indexOf(">", pStart);
            if (pStartEnd < 0) {
                result.append(content.substring(index));
                break;
            }
            int pEnd = content.indexOf("</w:p>", pStartEnd);
            if (pEnd < 0) {
                result.append(content.substring(index));
                break;
            }
            result.append(content, index, pStartEnd + 1);
            String inner = content.substring(pStartEnd + 1, pEnd);
            result.append(wrapInlineTagsInParagraph(inner));
            result.append("</w:p>");
            index = pEnd + "</w:p>".length();
        }
        return result.toString();
    }

    private String wrapInlineTagsInParagraph(String content) {
        StringBuilder result = new StringBuilder();
        int index = 0;
        int runDepth = 0;
        while (index < content.length()) {
            int lt = content.indexOf('<', index);
            if (lt < 0) {
                result.append(content.substring(index));
                break;
            }
            result.append(content, index, lt);
            int gt = content.indexOf('>', lt);
            if (gt < 0) {
                result.append(content.substring(lt));
                break;
            }
            String tag = content.substring(lt, gt + 1);
            String lower = tag.toLowerCase();
            if (lower.startsWith("<w:r") && !lower.startsWith("</w:r") && !lower.endsWith("/>")) {
                runDepth++;
                result.append(tag);
            } else if (lower.startsWith("</w:r")) {
                runDepth = Math.max(0, runDepth - 1);
                result.append(tag);
            } else if ((lower.startsWith("<w:br") || lower.startsWith("<w:tab")) && runDepth == 0) {
                result.append("<w:r>").append(tag).append("</w:r>");
            } else {
                result.append(tag);
            }
            index = gt + 1;
        }
        return result.toString();
    }

    private String stripInvalidXmlChars(String content) {
        StringBuilder builder = new StringBuilder(content.length());
        for (int i = 0; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (ch == 0x9 || ch == 0xA || ch == 0xD
                    || (ch >= 0x20 && ch <= 0xD7FF)
                    || (ch >= 0xE000 && ch <= 0xFFFD)) {
                builder.append(ch);
            }
        }
        return builder.toString();
    }

    private String escapeLooseAmpersands(String content) {
        Matcher matcher = AMP_PATTERN.matcher(content);
        return matcher.replaceAll("&amp;");
    }

    private String extractAllowedBlocks(String content) {
        Matcher matcher = ALLOWED_BLOCKS.matcher(content);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            builder.append(matcher.group(1));
        }
        return builder.toString().trim();
    }

    private String buildTableXml(List<List<String>> rows) {
        int columns = 0;
        for (List<String> row : rows) {
            if (row != null && row.size() > columns) {
                columns = row.size();
            }
        }
        if (columns == 0) {
            return "<w:p><w:r><w:t></w:t></w:r></w:p>";
        }
        StringBuilder xml = new StringBuilder();
        xml.append("<w:tbl>");
        xml.append("<w:tblGrid>");
        for (int i = 0; i < columns; i++) {
            xml.append("<w:gridCol w:w=\"3000\"/>");
        }
        xml.append("</w:tblGrid>");
        for (List<String> row : rows) {
            if (row == null) {
                continue;
            }
            xml.append("<w:tr>");
            for (int i = 0; i < columns; i++) {
                String cell = i < row.size() && row.get(i) != null ? row.get(i) : "";
                xml.append("<w:tc><w:p><w:r><w:t>")
                        .append(escapeXml(cell))
                        .append("</w:t></w:r></w:p></w:tc>");
            }
            xml.append("</w:tr>");
        }
        xml.append("</w:tbl>");
        return xml.toString();
    }

    private XmlFragment buildFragment(String xml, List<String> baseWarnings) {
        Body body = parseBody(xml);
        List<Object> allowed = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (baseWarnings != null && !baseWarnings.isEmpty()) {
            warnings.addAll(baseWarnings);
        }
        for (Object element : body.getContent()) {
            Object unwrapped = XmlUtils.unwrap(element);
            if (isAllowed(element) || isAllowed(unwrapped)) {
                allowed.add(element);
            } else {
                warnings.add(unwrapped.getClass().getSimpleName());
            }
        }
        if (allowed.isEmpty()) {
            throw new ApiException("E_XML_EMPTY", "XML片段为空");
        }
        return new XmlFragment(xml.trim(), allowed, warnings);
    }

    private boolean isAllowed(Object element) {
        if (element instanceof P || element instanceof Tbl || element instanceof SdtBlock) {
            return true;
        }
        if (element instanceof org.docx4j.wml.CTBookmark
                || element instanceof org.docx4j.wml.CTMarkupRange) {
            return true;
        }
        if (element instanceof JAXBElement) {
            QName name = ((JAXBElement<?>) element).getName();
            String local = name == null ? "" : name.getLocalPart();
            return "bookmarkStart".equals(local) || "bookmarkEnd".equals(local);
        }
        return false;
    }

    private String escapeXml(String input) {
        StringBuilder builder = new StringBuilder();
        for (char ch : input.toCharArray()) {
            switch (ch) {
                case '&':
                    builder.append("&amp;");
                    break;
                case '<':
                    builder.append("&lt;");
                    break;
                case '>':
                    builder.append("&gt;");
                    break;
                case '"':
                    builder.append("&quot;");
                    break;
                case '\'':
                    builder.append("&apos;");
                    break;
                default:
                    builder.append(ch);
            }
        }
        return builder.toString();
    }
}
