package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import org.docx4j.XmlUtils;
import org.docx4j.jaxb.Context;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.docx4j.wml.Body;
import org.docx4j.wml.*;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.InputStream;
import java.math.BigInteger;
import java.util.List;

@Service
public class DocxService {
    private final ObjectFactory factory = Context.getWmlObjectFactory();
    private final Pdf2WordProperties properties;
    private static final double A4_WIDTH_PT = 595.3;
    private static final double A4_HEIGHT_PT = 841.9;

    public DocxService(Pdf2WordProperties properties) {
        this.properties = properties;
    }

    public void writeDocx(List<DocxPage> pages, File outputFile) throws Exception {
        WordprocessingMLPackage word = loadTemplate();
        MainDocumentPart main = word.getMainDocumentPart();

        Body body = main.getJaxbElement().getBody();
        body.getContent().clear();

        Pdf2WordProperties.Processing.Xml xml = properties.getProcessing().getXml();
        boolean pageBreak = xml != null && xml.isPageBreak();
        String pageSizeMode = xml == null ? "FollowPdf" : xml.getPageSizeMode();
        boolean followPdf = isFollowPdf(pageSizeMode);
        SectPr baseSectPr = body.getSectPr();

        if (followPdf) {
            for (int i = 0; i < pages.size(); i++) {
                DocxPage page = pages.get(i);
                body.getContent().addAll(page.getFragment().getElements());
                if (pageBreak && i < pages.size() - 1) {
                    body.getContent().add(sectionBreak(baseSectPr, page.getWidthPt(), page.getHeightPt()));
                }
            }
            if (!pages.isEmpty()) {
                DocxPage lastPage = pages.get(pages.size() - 1);
                body.setSectPr(buildSectPr(baseSectPr, lastPage.getWidthPt(), lastPage.getHeightPt(), false));
            }
        } else {
            body.setSectPr(buildSectPr(baseSectPr, A4_WIDTH_PT, A4_HEIGHT_PT, false));
            for (int i = 0; i < pages.size(); i++) {
                DocxPage page = pages.get(i);
                body.getContent().addAll(page.getFragment().getElements());
                if (pageBreak && i < pages.size() - 1) {
                    body.getContent().add(pageBreak());
                }
            }
        }
        word.save(outputFile);
    }

    private P pageBreak() {
        P p = factory.createP();
        R r = factory.createR();
        Br br = factory.createBr();
        br.setType(STBrType.PAGE);
        r.getContent().add(br);
        p.getContent().add(r);
        return p;
    }

    private P sectionBreak(SectPr base, double widthPt, double heightPt) {
        P p = factory.createP();
        PPr ppr = factory.createPPr();
        SectPr sectPr = buildSectPr(base, widthPt, heightPt, true);
        ppr.setSectPr(sectPr);
        p.setPPr(ppr);
        return p;
    }

    private SectPr buildSectPr(SectPr base, double widthPt, double heightPt, boolean nextPage) {
        SectPr sectPr = base == null ? factory.createSectPr() : (SectPr) XmlUtils.deepCopy(base);
        SectPr.PgSz pgSz = factory.createSectPrPgSz();
        pgSz.setW(BigInteger.valueOf(Math.round(widthPt * 20)));
        pgSz.setH(BigInteger.valueOf(Math.round(heightPt * 20)));
        sectPr.setPgSz(pgSz);
        if (nextPage) {
            SectPr.Type type = factory.createSectPrType();
            type.setVal("nextPage");
            sectPr.setType(type);
        } else {
            sectPr.setType(null);
        }
        return sectPr;
    }

    private boolean isFollowPdf(String mode) {
        if (mode == null || mode.isBlank()) {
            return true;
        }
        return "followpdf".equalsIgnoreCase(mode.trim());
    }

    private WordprocessingMLPackage loadTemplate() throws Exception {
        String templatePath = properties.getProcessing().getXml().getTemplatePath();
        if (templatePath == null || templatePath.isBlank()) {
            return WordprocessingMLPackage.createPackage();
        }
        if (templatePath.startsWith("classpath:")) {
            String path = templatePath.substring("classpath:".length());
            try (InputStream inputStream = getClass().getResourceAsStream(path)) {
                if (inputStream == null) {
                    return WordprocessingMLPackage.createPackage();
                }
                return WordprocessingMLPackage.load(inputStream);
            }
        }
        File file = new File(templatePath);
        if (!file.exists()) {
            return WordprocessingMLPackage.createPackage();
        }
        return WordprocessingMLPackage.load(file);
    }
}
