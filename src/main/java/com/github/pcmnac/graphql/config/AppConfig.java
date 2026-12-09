package com.github.pcmnac.graphql.config;

import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Settings read from environment variables (see .env.example); every one is optional. */
public record AppConfig(
    String host,
    int port,
    URI upstreamUrl,
    Duration upstreamTimeout,
    Set<String> corsOrigins,
    boolean introspection,
    int maxQueryDepth,
    long maxBodyBytes) {

  public static AppConfig fromEnv(Map<String, String> env) {
    int port = intValue(env, "PORT", 8080, 0, 65535);
    URI upstream =
        URI.create(env.getOrDefault("UPSTREAM_API_URL", "https://jsonplaceholder.typicode.com"));
    if (!"http".equals(upstream.getScheme()) && !"https".equals(upstream.getScheme())) {
      throw new IllegalArgumentException("UPSTREAM_API_URL must be an http(s) URL");
    }
    Set<String> origins =
        Arrays.stream(
                env.getOrDefault("CORS_ORIGINS", "http://localhost:3000,http://localhost:4200")
                    .split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toUnmodifiableSet());
    if (origins.contains("*")) {
      throw new IllegalArgumentException("CORS_ORIGINS must list explicit origins, not *");
    }
    return new AppConfig(
        env.getOrDefault("HOST", "0.0.0.0"),
        port,
        upstream,
        Duration.ofMillis(intValue(env, "UPSTREAM_TIMEOUT_MS", 5000, 1, 120_000)),
        origins,
        Boolean.parseBoolean(env.getOrDefault("GRAPHQL_INTROSPECTION", "false")),
        intValue(env, "MAX_QUERY_DEPTH", 10, 1, 100),
        intValue(env, "MAX_BODY_KB", 100, 1, 10_240) * 1024L);
  }

  private static int intValue(
      Map<String, String> env, String name, int fallback, int min, int max) {
    String raw = env.get(name);
    if (raw == null || raw.isBlank()) {
      return fallback;
    }
    try {
      int value = Integer.parseInt(raw.trim());
      if (value < min || value > max) {
        throw new IllegalArgumentException(name + " must be between " + min + " and " + max);
      }
      return value;
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException(name + " must be an integer");
    }
  }
}
