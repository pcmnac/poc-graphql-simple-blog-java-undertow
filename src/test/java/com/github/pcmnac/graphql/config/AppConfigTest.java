package com.github.pcmnac.graphql.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AppConfigTest {

  @Test
  void defaults() {
    AppConfig config = AppConfig.fromEnv(Map.of());
    assertThat(config.port()).isEqualTo(8080);
    assertThat(config.upstreamUrl().toString()).isEqualTo("https://jsonplaceholder.typicode.com");
    assertThat(config.corsOrigins())
        .containsExactlyInAnyOrder("http://localhost:3000", "http://localhost:4200");
    assertThat(config.introspection()).isFalse();
    assertThat(config.maxQueryDepth()).isEqualTo(10);
    assertThat(config.maxBodyBytes()).isEqualTo(100 * 1024);
  }

  @Test
  void overrides() {
    AppConfig config =
        AppConfig.fromEnv(
            Map.of(
                "PORT",
                "9000",
                "MAX_BODY_KB",
                "1",
                "CORS_ORIGINS",
                "https://a.example, https://b.example"));
    assertThat(config.port()).isEqualTo(9000);
    assertThat(config.maxBodyBytes()).isEqualTo(1024);
    assertThat(config.corsOrigins())
        .containsExactlyInAnyOrder("https://a.example", "https://b.example");
  }

  @Test
  void rejectsWildcardCorsBadNumbersAndNonHttpUpstreams() {
    assertThatThrownBy(() -> AppConfig.fromEnv(Map.of("CORS_ORIGINS", "*")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> AppConfig.fromEnv(Map.of("PORT", "abc"))).hasMessageContaining("PORT");
    assertThatThrownBy(() -> AppConfig.fromEnv(Map.of("MAX_QUERY_DEPTH", "0")))
        .hasMessageContaining("MAX_QUERY_DEPTH");
    assertThatThrownBy(() -> AppConfig.fromEnv(Map.of("UPSTREAM_API_URL", "file:///etc/passwd")))
        .hasMessageContaining("http");
  }
}
