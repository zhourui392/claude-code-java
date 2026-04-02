plugins {
    application
}

application {
    mainClass.set("com.claudecode.cli.ClaudeCodeApp")
}

dependencies {
    implementation(project(":claude-core"))
    implementation(project(":claude-ui-api"))
    implementation(project(":claude-config"))
    implementation(project(":claude-api"))
    implementation(project(":claude-permissions"))
    implementation(project(":claude-session"))
    implementation(project(":claude-context"))
    implementation(project(":claude-tools"))
    implementation(project(":claude-mcp"))
    implementation(project(":claude-query"))

    implementation("info.picocli:picocli:4.7.6")
    implementation("org.jline:jline:3.27.1")
    implementation("org.fusesource.jansi:jansi:2.4.1")
}
