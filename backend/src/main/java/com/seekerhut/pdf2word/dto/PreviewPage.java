package com.seekerhut.pdf2word.dto;

public class PreviewPage {
    private int page;
    private String url;

    public PreviewPage(int page, String url) {
        this.page = page;
        this.url = url;
    }

    public int getPage() {
        return page;
    }

    public String getUrl() {
        return url;
    }
}
