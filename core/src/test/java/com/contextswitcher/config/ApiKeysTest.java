package com.contextswitcher.config;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class ApiKeysTest {

    @Test
    // [utest->dsn~task-api-key~2]
    void storesPerTaskAndRemembersTheLastAsDefault(@TempDir Path home) {
        String original = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
        try {
            assertThat(ApiKeys.last()).isNull();
            ApiKeys.put("g/a", " sk-ant-one ");
            ApiKeys.put("g/b", "sk-ant-two");
            ApiKeys.put("g/c", "not a key");
            assertThat(ApiKeys.get("g/a")).isEqualTo("sk-ant-one");
            assertThat(ApiKeys.get("g/c")).isNull();
            assertThat(ApiKeys.last()).isEqualTo("sk-ant-two");
        } finally {
            System.setProperty("user.home", original);
        }
    }
}
