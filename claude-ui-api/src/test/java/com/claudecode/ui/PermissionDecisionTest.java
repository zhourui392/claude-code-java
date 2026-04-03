package com.claudecode.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class PermissionDecisionTest {

    @Test
    void approvedFactoryMethod() {
        PermissionDecision decision = PermissionDecision.approved();
        assertThat(decision).isInstanceOf(PermissionDecision.Approved.class);
    }

    @Test
    void deniedFactoryMethod() {
        PermissionDecision decision = PermissionDecision.denied("not allowed");
        assertThat(decision).isInstanceOf(PermissionDecision.Denied.class);
        assertThat(((PermissionDecision.Denied) decision).reason()).isEqualTo("not allowed");
    }

    @Test
    void alwaysAllowFactoryMethod() {
        PermissionDecision decision = PermissionDecision.alwaysAllow();
        assertThat(decision).isInstanceOf(PermissionDecision.AlwaysAllow.class);
    }

    @Test
    void patternMatchingWithSwitch() {
        PermissionDecision approved = PermissionDecision.approved();
        PermissionDecision denied = PermissionDecision.denied("reason");
        PermissionDecision alwaysAllow = PermissionDecision.alwaysAllow();

        assertThat(describe(approved)).isEqualTo("approved");
        assertThat(describe(denied)).isEqualTo("denied: reason");
        assertThat(describe(alwaysAllow)).isEqualTo("always-allow");
    }

    @Test
    void approvedRecordEquality() {
        assertThat(new PermissionDecision.Approved()).isEqualTo(new PermissionDecision.Approved());
    }

    @Test
    void deniedRecordEquality() {
        assertThat(new PermissionDecision.Denied("a")).isEqualTo(new PermissionDecision.Denied("a"));
        assertThat(new PermissionDecision.Denied("a")).isNotEqualTo(new PermissionDecision.Denied("b"));
    }

    @Test
    void alwaysAllowRecordEquality() {
        assertThat(new PermissionDecision.AlwaysAllow()).isEqualTo(new PermissionDecision.AlwaysAllow());
    }

    @Test
    void sealedInterfaceExhaustivenessViaInstanceOf() {
        // Verify all three subtypes are the only permitted types
        PermissionDecision decision = PermissionDecision.approved();
        assertThat(decision instanceof PermissionDecision.Approved
                || decision instanceof PermissionDecision.Denied
                || decision instanceof PermissionDecision.AlwaysAllow).isTrue();
    }

    private String describe(PermissionDecision decision) {
        return switch (decision) {
            case PermissionDecision.Approved a -> "approved";
            case PermissionDecision.Denied d -> "denied: " + d.reason();
            case PermissionDecision.AlwaysAllow a -> "always-allow";
        };
    }
}
