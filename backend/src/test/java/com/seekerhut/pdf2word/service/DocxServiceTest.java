package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import org.docx4j.XmlUtils;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.wml.Body;
import org.docx4j.wml.Br;
import org.docx4j.wml.P;
import org.docx4j.wml.PPr;
import org.docx4j.wml.R;
import org.docx4j.wml.SectPr;
import org.docx4j.wml.STBrType;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DocxServiceTest {
    @Test
    void writeDocxFollowPdfUsesSectionBreaks() throws Exception {
        Pdf2WordProperties properties = new Pdf2WordProperties();
        properties.getProcessing().getXml().setPageSizeMode("FollowPdf");
        properties.getProcessing().getXml().setPageBreak(true);

        DocxService docxService = new DocxService(properties);
        XmlFragmentService xmlService = new XmlFragmentService();

        DocxPage page1 = new DocxPage(xmlService.fromPlainText("page1"), 400, 600);
        DocxPage page2 = new DocxPage(xmlService.fromPlainText("page2"), 500, 700);

        Path temp = Files.createTempFile("pdf2word", ".docx");
        docxService.writeDocx(List.of(page1, page2), temp.toFile());

        WordprocessingMLPackage pkg = WordprocessingMLPackage.load(temp.toFile());
        Body body = pkg.getMainDocumentPart().getJaxbElement().getBody();

        SectPr bodySectPr = body.getSectPr();
        assertNotNull(bodySectPr);
        assertNotNull(bodySectPr.getPgSz());
        assertEquals(Math.round(500 * 20), bodySectPr.getPgSz().getW().intValue());
        assertEquals(Math.round(700 * 20), bodySectPr.getPgSz().getH().intValue());

        P sectionBreakParagraph = null;
        for (Object element : body.getContent()) {
            Object unwrapped = XmlUtils.unwrap(element);
            if (unwrapped instanceof P) {
                P p = (P) unwrapped;
                PPr ppr = p.getPPr();
                if (ppr != null && ppr.getSectPr() != null
                        && ppr.getSectPr().getType() != null
                        && "nextPage".equals(ppr.getSectPr().getType().getVal())) {
                    sectionBreakParagraph = p;
                    break;
                }
            }
        }

        assertNotNull(sectionBreakParagraph);
        SectPr.PgSz pgSz = sectionBreakParagraph.getPPr().getSectPr().getPgSz();
        assertNotNull(pgSz);
        assertEquals(Math.round(400 * 20), pgSz.getW().intValue());
        assertEquals(Math.round(600 * 20), pgSz.getH().intValue());
    }

    @Test
    void writeDocxA4InsertsPageBreak() throws Exception {
        Pdf2WordProperties properties = new Pdf2WordProperties();
        properties.getProcessing().getXml().setPageSizeMode("A4");
        properties.getProcessing().getXml().setPageBreak(true);

        DocxService docxService = new DocxService(properties);
        XmlFragmentService xmlService = new XmlFragmentService();

        DocxPage page1 = new DocxPage(xmlService.fromPlainText("page1"), 400, 600);
        DocxPage page2 = new DocxPage(xmlService.fromPlainText("page2"), 500, 700);

        Path temp = Files.createTempFile("pdf2word", ".docx");
        docxService.writeDocx(List.of(page1, page2), temp.toFile());

        WordprocessingMLPackage pkg = WordprocessingMLPackage.load(temp.toFile());
        Body body = pkg.getMainDocumentPart().getJaxbElement().getBody();

        boolean hasPageBreak = false;
        for (Object element : body.getContent()) {
            Object unwrapped = XmlUtils.unwrap(element);
            if (unwrapped instanceof P) {
                P p = (P) unwrapped;
                for (Object run : p.getContent()) {
                    Object runObj = XmlUtils.unwrap(run);
                    if (runObj instanceof R) {
                        R r = (R) runObj;
                        for (Object content : r.getContent()) {
                            Object inner = XmlUtils.unwrap(content);
                            if (inner instanceof Br) {
                                Br br = (Br) inner;
                                if (br.getType() == STBrType.PAGE) {
                                    hasPageBreak = true;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
            if (hasPageBreak) {
                break;
            }
        }

        assertTrue(hasPageBreak);
    }
}
