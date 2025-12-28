package com.seekerhut.pdf2word.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PageRangeParser {
    public static List<Integer> parse(String range, int totalPages) {
        Set<Integer> pages = new LinkedHashSet<>();
        if (range == null || range.isBlank()) {
            for (int i = 0; i < totalPages; i++) {
                pages.add(i);
            }
            return new ArrayList<>(pages);
        }
        String[] parts = range.split(",");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.contains("-")) {
                String[] bounds = trimmed.split("-");
                if (bounds.length != 2) {
                    continue;
                }
                int start = parseInt(bounds[0]);
                int end = parseInt(bounds[1]);
                if (start <= 0 || end <= 0) {
                    continue;
                }
                int from = Math.min(start, end);
                int to = Math.max(start, end);
                for (int i = from; i <= to; i++) {
                    addIfValid(pages, i, totalPages);
                }
            } else {
                int page = parseInt(trimmed);
                if (page > 0) {
                    addIfValid(pages, page, totalPages);
                }
            }
        }
        return new ArrayList<>(pages);
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static void addIfValid(Set<Integer> pages, int page, int total) {
        if (page >= 1 && page <= total) {
            pages.add(page - 1);
        }
    }
}
