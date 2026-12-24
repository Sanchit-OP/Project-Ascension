package com.ascension.journal.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ErrorBookTest {

    private static String key(String format) {
        return ErrorBook.key("WARN", "Models", format, null, null);
    }

    @Test
    void theSecondTimeIsOnlyCounted() {
        ErrorBook book = new ErrorBook();
        assertEquals(1, book.see(key("no model for {}"), "no model for a"));
        for (int i = 0; i < 9; i++) {
            assertEquals(0, book.see(key("no model for {}"), "no model for a"));
        }
        assertEquals(Map.of("n", Map.of("1", 9L)), book.take());
        assertTrue(book.take().isEmpty(), "told once");
    }

    @Test
    void aFewOtherFillingsAreKept() {
        ErrorBook book = new ErrorBook();
        for (String each : List.of("a", "b", "a", "c", "d", "e", "f", "g")) {
            book.see(key("no model for {}"), "no model for " + each);
        }
        assertEquals(Map.of("1", List.of("no model for b", "no model for c", "no model for d", "no model for e")), book.take().get("also"));
    }

    @Test
    void numbersInASentenceDoNotMakeItNew() {
        assertEquals(key("Nothing at x=1 y=64"), key("Nothing at x=-20 y=70"));
        assertNotEquals(key("Nothing at x=1"), key("Something at x=1"));
    }

    @Test
    void theSameSentenceAboutAnotherFailureIsNew() {
        StackTraceElement here = new StackTraceElement("A", "a", null, 1);
        StackTraceElement there = new StackTraceElement("B", "b", null, 1);
        assertNotEquals(ErrorBook.key("ERROR", "x", "oops", "E", here), ErrorBook.key("ERROR", "x", "oops", "E", there));
    }

    @Test
    void thereIsAnEndToDifferentOnes() {
        ErrorBook book = new ErrorBook();
        for (int i = 0; i < ErrorBook.MOST + 5; i++) {
            book.see("key" + i, "text");
        }
        assertEquals(5L, book.take().get("beyond"));
    }
}
