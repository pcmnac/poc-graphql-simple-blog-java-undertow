package com.github.pcmnac.graphql.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pcmnac.graphql.graphql.BlogGraphQl;
import graphql.ExecutionResult;
import io.undertow.server.HttpHandler;
import io.undertow.server.HttpServerExchange;
import io.undertow.util.Headers;
import io.undertow.util.Methods;
import io.undertow.util.StatusCodes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code POST /graphql}: validates the HTTP request (method, content type, body size, JSON shape),
 * runs the query and writes the GraphQL response. Anything unexpected is answered with a generic
 * message; the details go to the log.
 */
public class GraphQlHandler implements HttpHandler {

  private static final Logger LOG = LoggerFactory.getLogger(GraphQlHandler.class);
  private static final ObjectMapper JSON = new ObjectMapper();

  private final BlogGraphQl graphQl;
  private final long maxBodyBytes;

  public GraphQlHandler(BlogGraphQl graphQl, long maxBodyBytes) {
    this.graphQl = graphQl;
    this.maxBodyBytes = maxBodyBytes;
  }

  @Override
  public void handleRequest(HttpServerExchange exchange) throws Exception {
    if (exchange.isInIoThread()) {
      // Reading the body and waiting for the query are blocking: do it on a worker thread.
      exchange.dispatch(this);
      return;
    }
    exchange.startBlocking();
    try {
      handle(exchange);
    } catch (Exception e) {
      LOG.error("Unhandled error in /graphql", e);
      if (!exchange.isResponseStarted()) {
        error(exchange, StatusCodes.INTERNAL_SERVER_ERROR, "Internal server error");
      }
    } finally {
      exchange.endExchange();
    }
  }

  private void handle(HttpServerExchange exchange) throws IOException {
    if (!Methods.POST.equals(exchange.getRequestMethod())) {
      exchange.getResponseHeaders().put(Headers.ALLOW, "POST");
      error(exchange, StatusCodes.METHOD_NOT_ALLOWED, "Use POST");
      return;
    }
    String contentType = exchange.getRequestHeaders().getFirst(Headers.CONTENT_TYPE);
    if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
      error(exchange, StatusCodes.UNSUPPORTED_MEDIA_TYPE, "Content-Type must be application/json");
      return;
    }
    long declared = exchange.getRequestContentLength();
    if (declared > maxBodyBytes) {
      error(exchange, StatusCodes.REQUEST_ENTITY_TOO_LARGE, "Request body too large");
      return;
    }
    byte[] body = exchange.getInputStream().readNBytes((int) maxBodyBytes + 1);
    if (body.length > maxBodyBytes) {
      error(exchange, StatusCodes.REQUEST_ENTITY_TOO_LARGE, "Request body too large");
      return;
    }

    JsonNode payload;
    try {
      payload = JSON.readTree(body);
    } catch (JsonProcessingException e) {
      error(exchange, StatusCodes.BAD_REQUEST, "Body is not valid JSON");
      return;
    }
    JsonNode query = payload == null ? null : payload.get("query");
    if (query == null || !query.isTextual() || query.asText().isBlank()) {
      error(exchange, StatusCodes.BAD_REQUEST, "\"query\" must be a non-empty string");
      return;
    }
    JsonNode operation = payload.get("operationName");
    if (operation != null && !operation.isNull() && !operation.isTextual()) {
      error(exchange, StatusCodes.BAD_REQUEST, "\"operationName\" must be a string");
      return;
    }
    JsonNode variables = payload.get("variables");
    if (variables != null && !variables.isNull() && !variables.isObject()) {
      error(exchange, StatusCodes.BAD_REQUEST, "\"variables\" must be an object");
      return;
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> variableMap =
        variables == null || variables.isNull()
            ? Map.of()
            : JSON.convertValue(variables, Map.class);
    ExecutionResult result =
        graphQl
            .execute(
                query.asText(),
                operation == null || operation.isNull() ? null : operation.asText(),
                variableMap)
            .join();
    write(exchange, StatusCodes.OK, result.toSpecification());
  }

  private static void error(HttpServerExchange exchange, int status, String message)
      throws IOException {
    write(exchange, status, Map.of("errors", List.of(Map.of("message", message))));
  }

  private static void write(HttpServerExchange exchange, int status, Object payload)
      throws IOException {
    byte[] bytes = JSON.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);
    exchange.setStatusCode(status);
    exchange.getResponseHeaders().put(Headers.CONTENT_TYPE, "application/json; charset=utf-8");
    exchange.getResponseSender().send(java.nio.ByteBuffer.wrap(bytes));
  }
}
