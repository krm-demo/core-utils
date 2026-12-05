package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ThToolTerminalTest {

    static final Charset CP1252 = Charset.forName("windows-1252");
    static final Charset POSIX_C = Charset.forName("ANSI_X3.4-1968");  // Java's name for ASCII without LANG

    @Test
    void pipesAndFilesGetUtf8WhateverTheLocale() {
        assertThat(ThToolTerminal.outputCharset(false, CP1252)).isEqualTo(StandardCharsets.UTF_8);
        assertThat(ThToolTerminal.outputCharset(false, POSIX_C)).isEqualTo(StandardCharsets.UTF_8);
        assertThat(ThToolTerminal.outputCharset(false, StandardCharsets.UTF_8)).isEqualTo(StandardCharsets.UTF_8);
    }

    @Test
    void aTerminalKeepsItsEncodingUnlessItIsPlainAscii() {
        assertThat(ThToolTerminal.outputCharset(true, CP1252)).isEqualTo(CP1252);
        assertThat(ThToolTerminal.outputCharset(true, POSIX_C)).isEqualTo(StandardCharsets.UTF_8);
    }

    @Test
    void noTerminalInTests() {
        // Gradle's test worker writes to a pipe: no colors, whatever TERM says
        assertThat(ThToolTerminal.isTerminal()).isFalse();
        assertThat(ThToolTerminal.colorsShow()).isFalse();
    }
}
