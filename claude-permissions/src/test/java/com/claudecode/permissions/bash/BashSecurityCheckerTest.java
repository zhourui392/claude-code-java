package com.claudecode.permissions.bash;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BashSecurityCheckerTest {

    private BashSecurityChecker checker;

    @BeforeEach
    void setUp() {
        checker = new BashSecurityChecker();
    }

    @Test
    void safeCommandIsAllowed() {
        assertThat(checker.check("ls -la").isAllowed()).isTrue();
    }

    @Test
    void safeGrepIsAllowed() {
        assertThat(checker.check("grep -r 'pattern' src/").isAllowed()).isTrue();
    }

    @Test
    void dangerousRmRfRootIsBlocked() {
        BashSecurityResult result = checker.check("rm -rf /");
        assertThat(result.isBlocked()).isTrue();
    }

    @Test
    void dangerousRmFrRootIsBlocked() {
        BashSecurityResult result = checker.check("rm -fr /");
        assertThat(result.isBlocked()).isTrue();
    }

    @Test
    void chmod777IsBlocked() {
        BashSecurityResult result = checker.check("chmod 777 /etc/passwd");
        assertThat(result.isBlocked()).isTrue();
    }

    @Test
    void forkBombIsBlocked() {
        BashSecurityResult result = checker.check(":(){ :|:& };:");
        assertThat(result.isBlocked()).isTrue();
    }

    @Test
    void ddIfDevIsBlocked() {
        BashSecurityResult result = checker.check("dd if=/dev/sda of=backup.img");
        assertThat(result.isBlocked()).isTrue();
    }

    @Test
    void mkfsIsBlocked() {
        BashSecurityResult result = checker.check("mkfs.ext4 /dev/sda1");
        assertThat(result.isBlocked()).isTrue();
    }

    @Test
    void compoundCommandWithDangerousPartIsBlocked() {
        BashSecurityResult result = checker.check("echo hello && rm -rf /");
        assertThat(result.isBlocked()).isTrue();
    }

    @Test
    void compoundSafeCommandIsAllowed() {
        BashSecurityResult result = checker.check("cd src && ls -la");
        assertThat(result.isAllowed()).isTrue();
    }

    @Test
    void nullCommandIsAllowed() {
        assertThat(checker.check(null).isAllowed()).isTrue();
    }

    @Test
    void emptyCommandIsAllowed() {
        assertThat(checker.check("").isAllowed()).isTrue();
    }
}
