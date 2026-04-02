package com.claudecode.core.tool;

import java.util.List;

/**
 * Sealed interface representing the result of input validation.
 */
public sealed interface ValidationResult permits ValidationResult.Valid, ValidationResult.Invalid {

    record Valid() implements ValidationResult {
    }

    record Invalid(List<String> errors) implements ValidationResult {
        public Invalid {
            errors = List.copyOf(errors);
        }

        public String message() {
            return String.join("; ", errors);
        }
    }

    Valid VALID_INSTANCE = new Valid();

    static ValidationResult valid() {
        return VALID_INSTANCE;
    }

    static ValidationResult invalid(String... errors) {
        return new Invalid(List.of(errors));
    }
}
