package com.github.pcmnac.graphql;

import com.github.pcmnac.graphql.config.AppConfig;
import com.github.pcmnac.graphql.graphql.BlogGraphQl;
import com.github.pcmnac.graphql.upstream.HttpBlogApi;
import com.github.pcmnac.graphql.web.BlogServer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * GraphQL blog API (posts, comments, users) on Undertow, backed by the JSONPlaceholder REST
 * service.
 */
public final class Application {

  private static final Logger LOG = LoggerFactory.getLogger(Application.class);

  private Application() {}

  public static void main(String[] args) {
    AppConfig config;
    try {
      config = AppConfig.fromEnv(System.getenv());
    } catch (IllegalArgumentException e) {
      LOG.error("Invalid configuration: {}", e.getMessage());
      System.exit(1);
      return;
    }

    // Resolvers block on the upstream HTTP call: run them on virtual threads.
    ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    var api = new HttpBlogApi(config.upstreamUrl(), config.upstreamTimeout());
    var server = new BlogServer(config, new BlogGraphQl(api, config, executor));

    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(() -> {
              LOG.info("Shutting down");
              try {
                server.stop(10, TimeUnit.SECONDS);
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
              }
              executor.shutdown();
            }));

    server.start();
    LOG.info(
        "GraphQL API listening on {}:{} (introspection {})",
        config.host(),
        server.port(),
        config.introspection() ? "on" : "off");
  }
}
