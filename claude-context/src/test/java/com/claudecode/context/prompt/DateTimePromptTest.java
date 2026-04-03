package com.claudecode.context.prompt;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DateTimePromptTest {

    @Test
    void testBuild() {
        var result = DateTimePrompt.build();
        assertThat(result).startsWith("Today's date is ");
        assertThat(result).endsWith(".");
    }

    @Test
    void testBuildWithSpecificDate() {
        var date = LocalDate.of(2026, 4, 2);
        var result = DateTimePrompt.build(date);
        assertThat(result).isEqualTo("Today's date is 2026-04-02.");
    }
}
