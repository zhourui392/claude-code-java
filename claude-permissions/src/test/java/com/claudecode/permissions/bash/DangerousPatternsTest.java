package com.claudecode.permissions.bash;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DangerousPatternsTest {

    // rm -rf variants
    @Test
    void rmRfRootIsBlocked() {
        assertThat(DangerousPatterns.check("rm -rf /").isBlocked()).isTrue();
    }

    @Test
    void rmFrRootIsBlocked() {
        assertThat(DangerousPatterns.check("rm -fr /").isBlocked()).isTrue();
    }

    @Test
    void rmRfWithExtraFlagsBlocked() {
        assertThat(DangerousPatterns.check("rm -rvf /usr").isBlocked()).isTrue();
    }

    @Test
    void rmRfTmpIsAllowed() {
        assertThat(DangerousPatterns.check("rm -rf /tmp").isAllowed()).isTrue();
    }

    @Test
    void rmRfTmpSubdirIsAllowed() {
        assertThat(DangerousPatterns.check("rm -rf /tmp/foo").isAllowed()).isTrue();
    }

    @Test
    void rmSingleFileIsAllowed() {
        assertThat(DangerousPatterns.check("rm file.txt").isAllowed()).isTrue();
    }

    // chmod 777
    @Test
    void chmod777IsBlocked() {
        assertThat(DangerousPatterns.check("chmod 777 /some/file").isBlocked()).isTrue();
    }

    @Test
    void chmod644IsAllowed() {
        assertThat(DangerousPatterns.check("chmod 644 /some/file").isAllowed()).isTrue();
    }

    @Test
    void chmod755IsAllowed() {
        assertThat(DangerousPatterns.check("chmod 755 /some/file").isAllowed()).isTrue();
    }

    // dd
    @Test
    void ddIfDevIsBlocked() {
        assertThat(DangerousPatterns.check("dd if=/dev/sda of=disk.img").isBlocked()).isTrue();
    }

    @Test
    void ddIfRegularFileIsAllowed() {
        assertThat(DangerousPatterns.check("dd if=input.img of=output.img").isAllowed()).isTrue();
    }

    // mkfs
    @Test
    void mkfsExt4IsBlocked() {
        assertThat(DangerousPatterns.check("mkfs.ext4 /dev/sda1").isBlocked()).isTrue();
    }

    @Test
    void mkfsXfsIsBlocked() {
        assertThat(DangerousPatterns.check("mkfs.xfs /dev/sdb1").isBlocked()).isTrue();
    }

    // fork bomb
    @Test
    void forkBombIsBlocked() {
        assertThat(DangerousPatterns.check(":(){ :|:& };:").isBlocked()).isTrue();
    }

    @Test
    void forkBombWithSpacesIsBlocked() {
        assertThat(DangerousPatterns.check(":(){ :|: & };:").isBlocked()).isTrue();
    }

    // safe commands
    @Test
    void lsIsAllowed() {
        assertThat(DangerousPatterns.check("ls -la").isAllowed()).isTrue();
    }

    @Test
    void echoIsAllowed() {
        assertThat(DangerousPatterns.check("echo hello").isAllowed()).isTrue();
    }

    @Test
    void nullIsAllowed() {
        assertThat(DangerousPatterns.check(null).isAllowed()).isTrue();
    }

    @Test
    void emptyIsAllowed() {
        assertThat(DangerousPatterns.check("").isAllowed()).isTrue();
    }
}
