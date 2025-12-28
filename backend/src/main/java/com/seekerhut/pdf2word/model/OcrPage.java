package com.seekerhut.pdf2word.model;

import java.util.ArrayList;
import java.util.List;

public class OcrPage {
    private List<OcrElement> elements = new ArrayList<>();

    public List<OcrElement> getElements() {
        return elements;
    }

    public void setElements(List<OcrElement> elements) {
        this.elements = elements;
    }
}
