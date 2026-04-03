package com.claudecode.context.prompt;

import java.time.LocalDate;

public final class DateTimePrompt {

    private DateTimePrompt() {}

    public static String build() {
        return "Today's date is " + LocalDate.now() + ".";
    }

    public static String build(LocalDate date) {
        return "Today's date is " + date + ".";
    }
}
