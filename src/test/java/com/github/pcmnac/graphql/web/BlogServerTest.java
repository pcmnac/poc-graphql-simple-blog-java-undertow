package com.github.pcmnac.graphql.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.pcmnac.graphql.FakeBlogApi;
import com.github.pcmnac.graphql.config.AppConfig;
import com.github.pcmnac.graphql.graphql.BlogGraphQl;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The real server on an ephemeral loopback port, driven with the JDK HTTP client. */
class BlogServerTest {

  private ExecutorService executor;
  private BlogServer server;
  private final HttpClient client = HttpClient.newHttpClient();
  private String base;

  @BeforeEach
  void start() {
    executor = Executors.newVirtualThreadPerTaskExecutor();
    var config = AppConfig.fromEnv(Map.of("HOST", "127.0.0.1", "PORT", "0", "MAX_BODY_KB", "1"));
    server = new BlogServer(config, new BlogGraphQl(new FakeBlogApi(), config, executor));
    server.start();
    base = "http://127.0.0.1:" + server.port();
  }

  @AfterEach
  void stop() throws Exception {
    server.stop(2, TimeUnit.SECONDS);
    executor.shutdownNow();
  }

  private HttpResponse<String> send(
      String method, String path, String contentType, String body, String... headers)
      throws Exception {
    var builder =
        HttpRequest.newBuilder(URI.create(base + path))
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
    if (contentType != null) {
      builder.header("Content-Type", contentType);
    }
    for (int i = 0; i < headers.length; i += 2) {
      builder.header(headers[i], headers[i + 1]);
    }
    return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> query(String json) throws Exception {
    return send("POST", "/graphql", "application/json", json);
  }

  @Test
  void answersQueries() throws Exception {
    var response = query("{\"query\":\"{ hello post(id: 3) { title author { name } } }\"}");
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
    assertThat(response.body())
        .contains("Hello GraphQL Java")
        .contains("\"title\":\"Third\"")
        .contains("Ervin Howell");
  }

  @Test
  void supportsVariablesAndOperationName() throws Exception {
    var response =
        query(
            "{\"query\":\"query A($id: Int!) { post(id: $id) { id } } query B { hello }\","
                + "\"operationName\":\"A\",\"variables\":{\"id\":2}}");
    assertThat(response.body()).contains("\"id\":2");
  }

  @Test
  void healthEndpoint() throws Exception {
    var response = send("GET", "/health", null, null);
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).isEqualTo("{\"status\":\"UP\"}");
  }

  @Test
  void graphiqlAndUnknownPathsAreNotFound() throws Exception {
    assertThat(send("GET", "/graphiql", null, null).statusCode()).isEqualTo(404);
    assertThat(send("GET", "/", null, null).statusCode()).isEqualTo(404);
  }

  @Test
  void rejectsWrongMethodContentTypeAndBodies() throws Exception {
    assertThat(send("GET", "/graphql", null, null).statusCode()).isEqualTo(405);
    assertThat(send("POST", "/graphql", "text/plain", "{}").statusCode()).isEqualTo(415);
    assertThat(query("not json").statusCode()).isEqualTo(400);
    assertThat(query("{\"query\":42}").statusCode()).isEqualTo(400);
    assertThat(query("{\"query\":\"{ hello }\",\"variables\":[1]}").statusCode()).isEqualTo(400);
    assertThat(query("{\"query\":\"{ hello }\",\"pad\":\"" + "x".repeat(2000) + "\"}").statusCode())
        .isEqualTo(413);
  }

  @Test
  void invalidQueriesGetAGraphQlErrorNotAServerError() throws Exception {
    var response = query("{\"query\":\"{ nope }\"}");
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).contains("errors");
  }

  @Test
  void corsAllowsTheConfiguredOriginsOnly() throws Exception {
    var allowed =
        send(
            "OPTIONS",
            "/graphql",
            null,
            null,
            "Origin",
            "http://localhost:3000",
            "Access-Control-Request-Method",
            "POST");
    assertThat(allowed.statusCode()).isEqualTo(204);
    assertThat(allowed.headers().firstValue("Access-Control-Allow-Origin"))
        .contains("http://localhost:3000");

    var denied =
        send(
            "OPTIONS",
            "/graphql",
            null,
            null,
            "Origin",
            "https://evil.example",
            "Access-Control-Request-Method",
            "POST");
    assertThat(denied.statusCode()).isEqualTo(403);
    assertThat(denied.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();

    var simple =
        send(
            "POST",
            "/graphql",
            "application/json",
            "{\"query\":\"{ hello }\"}",
            "Origin",
            "https://evil.example");
    assertThat(simple.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
  }
}
