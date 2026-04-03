package com.claudecode.permissions.wildcard;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WildcardMatcherTest {

    @Test
    void exactMatch() {
        assertThat(WildcardMatcher.matches("foo.txt", "foo.txt")).isTrue();
    }

    @Test
    void singleStarMatchesWithinSegment() {
        assertThat(WildcardMatcher.matches("*.java", "Foo.java")).isTrue();
        assertThat(WildcardMatcher.matches("*.java", "Bar.java")).isTrue();
    }

    @Test
    void singleStarDoesNotMatchAcrossSegments() {
        assertThat(WildcardMatcher.matches("*.java", "src/Foo.java")).isFalse();
    }

    @Test
    void doubleStarMatchesAcrossSegments() {
        assertThat(WildcardMatcher.matches("src/**/*.java", "src/main/Foo.java")).isTrue();
        assertThat(WildcardMatcher.matches("src/**/*.java", "src/main/java/Bar.java")).isTrue();
    }

    @Test
    void questionMarkMatchesSingleCharacter() {
        assertThat(WildcardMatcher.matches("file?.txt", "file1.txt")).isTrue();
        assertThat(WildcardMatcher.matches("file?.txt", "fileA.txt")).isTrue();
    }

    @Test
    void questionMarkDoesNotMatchEmpty() {
        assertThat(WildcardMatcher.matches("file?.txt", "file.txt")).isFalse();
    }

    @Test
    void questionMarkDoesNotMatchSlash() {
        assertThat(WildcardMatcher.matches("file?txt", "file/txt")).isFalse();
    }

    @Test
    void noMatch() {
        assertThat(WildcardMatcher.matches("*.java", "foo.txt")).isFalse();
        assertThat(WildcardMatcher.matches("src/*.java", "test/Foo.java")).isFalse();
    }

    @Test
    void nullInputReturnsFalse() {
        assertThat(WildcardMatcher.matches(null, "foo")).isFalse();
        assertThat(WildcardMatcher.matches("foo", null)).isFalse();
        assertThat(WildcardMatcher.matches(null, null)).isFalse();
    }

    @Test
    void emptyPatternMatchesEmptyPath() {
        assertThat(WildcardMatcher.matches("", "")).isTrue();
    }

    @Test
    void specialCharactersAreEscaped() {
        assertThat(WildcardMatcher.matches("file.txt", "file.txt")).isTrue();
        assertThat(WildcardMatcher.matches("file.txt", "fileatxt")).isFalse();
    }

    @Test
    void doubleStarAtStart() {
        assertThat(WildcardMatcher.matches("**/*.java", "src/main/Foo.java")).isTrue();
        assertThat(WildcardMatcher.matches("**/*.java", "Foo.java")).isTrue();
    }

    @Test
    void wildcardStar() {
        assertThat(WildcardMatcher.matches("*", "anything")).isTrue();
        assertThat(WildcardMatcher.matches("*", "")).isTrue();
    }
}
