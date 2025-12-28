package com.seekerhut.pdf2word.service;

import java.util.List;

public class XmlFragment {
    private final String xml;
    private final List<Object> elements;
    private final List<String> warnings;

    public XmlFragment(String xml, List<Object> elements, List<String> warnings) {
        this.xml = xml;
        this.elements = elements;
        this.warnings = warnings;
    }

    public String getXml() {
        return xml;
    }

    public List<Object> getElements() {
        return elements;
    }

    public List<String> getWarnings() {
        return warnings;
    }
}
