package com.github.pcmnac.graphql.web;

import io.undertow.server.HttpHandler;
import io.undertow.server.HttpServerExchange;
import io.undertow.util.HttpString;
import io.undertow.util.Methods;
import io.undertow.util.StatusCodes;
import java.util.Set;

/**
 * CORS for an explicit list of origins (never a wildcard). Requests without Origin pass through.
 */
public class CorsHandler implements HttpHandler {

  private static final HttpString ORIGIN = new HttpString("Origin");
  private static final HttpString VARY = new HttpString("Vary");
  private static final HttpString ALLOW_ORIGIN = new HttpString("Access-Control-Allow-Origin");
  private static final HttpString ALLOW_METHODS = new HttpString("Access-Control-Allow-Methods");
  private static final HttpString ALLOW_HEADERS = new HttpString("Access-Control-Allow-Headers");
  private static final HttpString MAX_AGE = new HttpString("Access-Control-Max-Age");

  private final HttpHandler next;
  private final Set<String> allowedOrigins;

  public CorsHandler(HttpHandler next, Set<String> allowedOrigins) {
    this.next = next;
    this.allowedOrigins = Set.copyOf(allowedOrigins);
  }

  @Override
  public void handleRequest(HttpServerExchange exchange) throws Exception {
    String origin = exchange.getRequestHeaders().getFirst(ORIGIN);
    if (origin == null) {
      next.handleRequest(exchange);
      return;
    }
    exchange.getResponseHeaders().put(VARY, "Origin");
    boolean preflight = Methods.OPTIONS.equals(exchange.getRequestMethod());
    if (!allowedOrigins.contains(origin)) {
      if (preflight) {
        exchange.setStatusCode(StatusCodes.FORBIDDEN);
        exchange.endExchange();
        return;
      }
      // Not a browser-allowed origin: serve normally, without CORS headers (the browser blocks it).
      next.handleRequest(exchange);
      return;
    }
    exchange.getResponseHeaders().put(ALLOW_ORIGIN, origin);
    if (preflight) {
      exchange.getResponseHeaders().put(ALLOW_METHODS, "POST");
      exchange.getResponseHeaders().put(ALLOW_HEADERS, "content-type");
      exchange.getResponseHeaders().put(MAX_AGE, "600");
      exchange.setStatusCode(StatusCodes.NO_CONTENT);
      exchange.endExchange();
      return;
    }
    next.handleRequest(exchange);
  }
}
