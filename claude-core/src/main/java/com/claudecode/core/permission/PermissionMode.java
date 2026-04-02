package com.claudecode.core.permission;

public enum PermissionMode {
    DEFAULT("default"),
    PLAN("plan"),
    BYPASS_PERMISSIONS("bypassPermissions"),
    ACCEPT_EDITS("acceptEdits"),
    DONT_ASK("dontAsk");

    private final String value;

    PermissionMode(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
