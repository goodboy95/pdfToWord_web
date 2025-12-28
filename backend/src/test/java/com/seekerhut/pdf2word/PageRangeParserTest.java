package com.seekerhut.pdf2word;

import com.seekerhut.pdf2word.util.PageRangeParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class PageRangeParserTest {
    @Test
    void parseAllPagesWhenEmpty() {
        List<Integer> pages = PageRangeParser.parse(null, 3);
        assertEquals(List.of(0, 1, 2), pages);
    }

    @Test
    void parseRanges() {
        List<Integer> pages = PageRangeParser.parse("1,3-4", 5);
        assertEquals(List.of(0, 2, 3), pages);
    }

    @Test
    void ignoreOutOfBounds() {
        List<Integer> pages = PageRangeParser.parse("0,6,2", 3);
        assertEquals(List.of(1), pages);
    }
}
