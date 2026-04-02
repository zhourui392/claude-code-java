package com.claudecode.core.tool;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ValidationResultTest {

    @Test
    void testValidResult() {
        ValidationResult result = ValidationResult.valid();

        assertThat(result).isInstanceOf(ValidationResult.Valid.class);
    }

    @Test
    void testInvalidResult() {
        ValidationResult result = ValidationResult.invalid("Field is required");

        assertThat(result).isInstanceOf(ValidationResult.Invalid.class);
        assertThat(((ValidationResult.Invalid) result).message()).isEqualTo("Field is required");
    }

    @Test
    void testInvalidResultWithMultipleErrors() {
        ValidationResult result = ValidationResult.invalid("error1", "error2");

        assertThat(result).isInstanceOf(ValidationResult.Invalid.class);
        ValidationResult.Invalid invalid = (ValidationResult.Invalid) result;
        assertThat(invalid.errors()).containsExactly("error1", "error2");
    }

    @Test
    void testPatternMatching() {
        ValidationResult valid = ValidationResult.valid();
        ValidationResult invalid = ValidationResult.invalid("bad input");

        String validResult = switch (valid) {
            case ValidationResult.Valid v -> "valid";
            case ValidationResult.Invalid i -> "invalid: " + i.message();
        };

        String invalidResult = switch (invalid) {
            case ValidationResult.Valid v -> "valid";
            case ValidationResult.Invalid i -> "invalid: " + i.message();
        };

        assertThat(validResult).isEqualTo("valid");
        assertThat(invalidResult).isEqualTo("invalid: bad input");
    }

    @Test
    void testValidSingleton() {
        ValidationResult a = ValidationResult.valid();
        ValidationResult b = ValidationResult.valid();

        assertThat(a).isSameAs(b);
    }
}
