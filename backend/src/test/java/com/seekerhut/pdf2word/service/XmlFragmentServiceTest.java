package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.exception.ApiException;
import com.seekerhut.pdf2word.model.OcrElement;
import com.seekerhut.pdf2word.model.OcrPage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class XmlFragmentServiceTest {

    @Test
    void shouldStripCodeFenceAndParse() {
        XmlFragmentService service = new XmlFragmentService();
        String xml = "```xml\n<w:p><w:r><w:t>Hi</w:t></w:r></w:p>\n```";

        XmlFragment fragment = service.sanitize(xml);

        assertEquals(1, fragment.getElements().size());
    }

    @Test
    void shouldExtractBodyContent() {
        XmlFragmentService service = new XmlFragmentService();
        String xml = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
                "<w:body><w:p><w:r><w:t>Line</w:t></w:r></w:p></w:body></w:document>";

        XmlFragment fragment = service.sanitize(xml);

        assertEquals(1, fragment.getElements().size());
    }

    @Test
    void shouldFallbackFromPlainText() {
        XmlFragmentService service = new XmlFragmentService();
        XmlFragment fragment = service.fromPlainText("a\nb");

        assertEquals(2, fragment.getElements().size());
    }

    @Test
    void shouldRecoverFromBrokenXml() {
        XmlFragmentService service = new XmlFragmentService();
        String xml = "Here is xml <w:p><w:r><w:t>A & B</w:t></w:r></w:p><w:p><w:r><w:t>Broken";

        XmlFragment fragment = service.sanitize(xml);

        assertEquals(1, fragment.getElements().size());
        assertTrue(fragment.getWarnings().contains("EXTRACTED_BLOCKS"));
    }

    @Test
    void shouldBuildXmlFromOcrPage() {
        XmlFragmentService service = new XmlFragmentService();
        OcrElement paragraph = new OcrElement();
        paragraph.setType("paragraph");
        paragraph.setText("Hello");
        OcrElement table = new OcrElement();
        table.setType("table");
        table.setRows(List.of(List.of("A1", "B1"), List.of("A2", "B2")));
        OcrPage page = new OcrPage();
        page.setElements(List.of(paragraph, table));

        XmlFragment fragment = service.fromOcrPage(page);

        assertEquals(2, fragment.getElements().size());
    }

    @Test
    void shouldWrapLineBreakIntoRun() {
        XmlFragmentService service = new XmlFragmentService();
        String xml = "<w:p><w:r><w:t>Hi</w:t></w:r><w:br/><w:r><w:t>Bye</w:t></w:r></w:p>";

        XmlFragment fragment = service.sanitize(xml);

        assertEquals(1, fragment.getElements().size());
    }

    @Test
    void shouldRejectEmptyFragments() {
        XmlFragmentService service = new XmlFragmentService();

        ApiException ex = assertThrows(ApiException.class, () -> service.sanitize("<w:sectPr/>"));
        assertEquals("E_XML_EMPTY", ex.getCode());
    }
}
