package com.claudecode.config;

import com.claudecode.core.config.ConfigKey;
import com.claudecode.core.config.SettingsSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigChainTest {

    private static final ConfigKey<String> MODEL_KEY =
            new ConfigKey<>("model", "The model to use", "default-model", String.class);
    private static final ConfigKey<Integer> MAX_TOKENS_KEY =
            new ConfigKey<>("maxTokens", "Max tokens", 1000, Integer.class);

    @Test
    void resolve_returnsHighestPriorityValue() {
        SettingsFile low = new SettingsFile();
        low.setModel("low-model");

        SettingsFile high = new SettingsFile();
        high.setModel("high-model");

        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.GLOBAL, low, 1),
                new ConfigSource(SettingsSource.LOCAL, high, 3)
        ));

        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("high-model");
    }

    @Test
    void resolve_skipsNullValues_fallsToLowerPriority() {
        SettingsFile high = new SettingsFile();
        // model is null

        SettingsFile low = new SettingsFile();
        low.setModel("low-model");

        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.LOCAL, high, 3),
                new ConfigSource(SettingsSource.GLOBAL, low, 1)
        ));

        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("low-model");
    }

    @Test
    void resolve_returnsDefaultWhenNoSourceHasValue() {
        SettingsFile empty = new SettingsFile();

        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.DEFAULT, empty, 0)
        ));

        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("default-model");
        assertThat(chain.resolve(MAX_TOKENS_KEY)).isEqualTo(1000);
    }

    @Test
    void resolve_sourcesAreSortedByPriority() {
        SettingsFile a = new SettingsFile();
        a.setModel("a");

        SettingsFile b = new SettingsFile();
        b.setModel("b");

        SettingsFile c = new SettingsFile();
        c.setModel("c");

        // Provide them out of order
        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.GLOBAL, a, 1),
                new ConfigSource(SettingsSource.CLI_ARG, c, 5),
                new ConfigSource(SettingsSource.PROJECT, b, 2)
        ));

        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("c");
    }

    @Test
    void getSettings_returnsMatchingSource() {
        SettingsFile userSettings = new SettingsFile();
        userSettings.setModel("user-model");

        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.GLOBAL, userSettings, 1),
                new ConfigSource(SettingsSource.DEFAULT, new SettingsFile(), 0)
        ));

        Optional<SettingsFile> result = chain.getSettings(SettingsSource.GLOBAL);
        assertThat(result).isPresent();
        assertThat(result.get().getModel()).isEqualTo("user-model");
    }

    @Test
    void getSettings_returnsEmptyWhenSourceNotPresent() {
        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.DEFAULT, new SettingsFile(), 0)
        ));

        Optional<SettingsFile> result = chain.getSettings(SettingsSource.LOCAL);
        assertThat(result).isEmpty();
    }

    @Test
    void getAllSources_returnsInPriorityOrder() {
        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.DEFAULT, new SettingsFile(), 0),
                new ConfigSource(SettingsSource.CLI_ARG, new SettingsFile(), 5),
                new ConfigSource(SettingsSource.PROJECT, new SettingsFile(), 2)
        ));

        List<ConfigSource> sources = chain.getAllSources();
        assertThat(sources).hasSize(3);
        assertThat(sources.get(0).priority()).isEqualTo(5);
        assertThat(sources.get(1).priority()).isEqualTo(2);
        assertThat(sources.get(2).priority()).isEqualTo(0);
    }

    @Test
    void resolve_skipsNullSettingsFile() {
        SettingsFile valid = new SettingsFile();
        valid.setModel("valid");

        ConfigChain chain = new ConfigChain(List.of(
                new ConfigSource(SettingsSource.LOCAL, null, 3),
                new ConfigSource(SettingsSource.GLOBAL, valid, 1)
        ));

        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("valid");
    }

    @Test
    void resolve_emptyChain_returnsDefault() {
        ConfigChain chain = new ConfigChain(List.of());
        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("default-model");
    }
}
