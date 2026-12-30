package org.sample;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WordsTest {

    @Test
    void capitalizes() {
        assertEquals("Gradle", Words.capitalize("gradle"));
        assertEquals("", Words.capitalize(""));
    }

    @Test
    void counts() {
        assertEquals(3, Words.count("  one two  three "));
        assertEquals(0, Words.count("   "));
    }

    @Test
    void reverses() {
        assertEquals("eldarg", Words.reverse("gradle"));
    }
}
