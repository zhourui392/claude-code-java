package com.claudecode.tools;

import com.claudecode.core.tool.Tool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ToolRegistrarTest {

    private ToolRegistrar registrar;

    @BeforeEach
    void setUp() {
        registrar = new ToolRegistrar();
    }

    @Test
    void allToolsRegistered() {
        List<Tool<?, ?>> tools = registrar.getAllBaseTools();
        assertThat(tools).isNotEmpty();

        Set<String> names = tools.stream()
                .map(Tool::name)
                .collect(Collectors.toSet());

        // Core tools must be present
        assertThat(names).contains("Bash", "Read", "Write", "Edit", "Glob", "Grep");
        // Stub tools must be present
        assertThat(names).contains("Agent", "WebFetch", "WebSearch");
        assertThat(names).contains("TaskCreate", "TaskGet", "TaskUpdate", "TaskList");
    }

    @Test
    void totalToolCount() {
        List<Tool<?, ?>> tools = registrar.getAllBaseTools();
        assertThat(tools).hasSize(13);
    }

    @Test
    void findByNameViaBash() {
        DefaultToolRegistry registry = new DefaultToolRegistry();
        registrar.registerAll(registry);

        var found = registry.findByName("Bash");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("Bash");
    }

    @Test
    void findByNameViaRead() {
        DefaultToolRegistry registry = new DefaultToolRegistry();
        registrar.registerAll(registry);

        var found = registry.findByName("Read");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("Read");
    }

    @Test
    void findByNameNotFound() {
        DefaultToolRegistry registry = new DefaultToolRegistry();
        registrar.registerAll(registry);

        var found = registry.findByName("DoesNotExist");
        assertThat(found).isEmpty();
    }

    @Test
    void registerAllPopulatesRegistry() {
        DefaultToolRegistry registry = new DefaultToolRegistry();
        registrar.registerAll(registry);

        List<Tool<?, ?>> all = registry.getAllTools();
        assertThat(all).hasSize(registrar.getAllBaseTools().size());
    }

    @Test
    void allToolsAreEnabled() {
        for (Tool<?, ?> tool : registrar.getAllBaseTools()) {
            assertThat(tool.isEnabled())
                    .as("Tool %s should be enabled", tool.name())
                    .isTrue();
        }
    }

    @Test
    void allToolsHaveNonNullSchema() {
        for (Tool<?, ?> tool : registrar.getAllBaseTools()) {
            assertThat(tool.inputSchema())
                    .as("Tool %s should have non-null input schema", tool.name())
                    .isNotNull();
        }
    }
}
