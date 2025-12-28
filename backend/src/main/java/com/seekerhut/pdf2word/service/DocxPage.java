package com.seekerhut.pdf2word.service;

public class DocxPage {
    private final XmlFragment fragment;
    private final double widthPt;
    private final double heightPt;

    public DocxPage(XmlFragment fragment, double widthPt, double heightPt) {
        this.fragment = fragment;
        this.widthPt = widthPt;
        this.heightPt = heightPt;
    }

    public XmlFragment getFragment() {
        return fragment;
    }

    public double getWidthPt() {
        return widthPt;
    }

    public double getHeightPt() {
        return heightPt;
    }
}
