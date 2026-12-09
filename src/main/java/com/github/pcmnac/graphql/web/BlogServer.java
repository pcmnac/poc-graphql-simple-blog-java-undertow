package com.github.pcmnac.graphql.web;

import com.github.pcmnac.graphql.config.AppConfig;
import com.github.pcmnac.graphql.graphql.BlogGraphQl;
import io.undertow.Handlers;
import io.undertow.Undertow;
import io.undertow.server.HttpHandler;
import io.undertow.server.handlers.GracefulShutdownHandler;
import io.undertow.util.Headers;
import io.undertow.util.HttpString;
import io.undertow.util.StatusCodes;
import java.util.concurrent.TimeUnit;

/** Wires the Undertow server: /graphql, /health, security headers, CORS and graceful shutdown. */
public class BlogServer {

  private final Undertow server;
  private final GracefulShutdownHandler shutdown;

  public BlogServer(AppConfig config, BlogGraphQl graphQl) {
    HttpHandler routes =
        Handlers.path()
            .addExactPath(
                "/graphql",
                new CorsHandler(
                    new GraphQlHandler(graphQl, config.maxBodyBytes()), config.corsOrigins()))
            .addExactPath(
                "/health",
                exchange -> {
                  exchange.setStatusCode(StatusCodes.OK);
                  exchange.getResponseHeaders().put(Headers.CONTENT_TYPE, "application/json");
                  exchange.getResponseSender().send("{\"status\":\"UP\"}");
                });
    HttpHandler withHeaders =
        exchange -> {
          var headers = exchange.getResponseHeaders();
          headers.put(new HttpString("X-Content-Type-Options"), "nosniff");
          headers.put(Headers.CACHE_CONTROL, "no-store");
          routes.handleRequest(exchange);
        };
    this.shutdown = Handlers.gracefulShutdown(withHeaders);
    this.server =
        Undertow.builder()
            .addHttpListener(config.port(), config.host())
            .setHandler(shutdown)
            .build();
  }

  public void start() {
    server.start();
  }

  /** The port actually bound (useful when the configured port is 0). */
  public int port() {
    return ((java.net.InetSocketAddress) server.getListenerInfo().get(0).getAddress()).getPort();
  }

  /** Stops accepting requests, waits for in-flight ones up to the timeout, then stops. */
  public void stop(long timeout, TimeUnit unit) throws InterruptedException {
    shutdown.shutdown();
    shutdown.awaitShutdown(unit.toMillis(timeout));
    server.stop();
  }
}
