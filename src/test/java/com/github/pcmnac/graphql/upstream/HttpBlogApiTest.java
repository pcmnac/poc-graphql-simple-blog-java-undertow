package com.github.pcmnac.graphql.upstream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs the client against a throwaway local HTTP server that plays JSONPlaceholder. */
class HttpBlogApiTest {

  private HttpServer upstream;
  private final List<String> requests = new CopyOnWriteArrayList<>();
  private HttpBlogApi api;

  @BeforeEach
  void start() throws Exception {
    upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    upstream.createContext(
        "/",
        exchange -> {
          String target = exchange.getRequestURI().toString();
          requests.add(target);
          int status = target.startsWith("/comments") ? 500 : 200;
          String body =
              target.startsWith("/users")
                  ? """
                  [{"id":1,"name":"A","username":"a","email":"a@x","phone":"ignored",
                    "address":{"street":"s","suite":"u","city":"c","zipcode":"z","geo":{"lat":"-37.3","lng":"81.1"}}},
                   {"id":2,"name":"B","username":"b","email":"b@x"}]
                  """
                  : "[]";
          byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(status, bytes.length);
          exchange.getResponseBody().write(bytes);
          exchange.close();
        });
    upstream.start();
    api =
        new HttpBlogApi(
            URI.create("http://127.0.0.1:" + upstream.getAddress().getPort() + "/"),
            Duration.ofSeconds(2));
  }

  @AfterEach
  void stop() {
    upstream.stop(0);
  }

  @Test
  void batchesIdsIntoRepeatedQueryParametersAndIgnoresUnknownFields() {
    var users = api.usersByIds(List.of(1, 2));

    assertThat(requests).containsExactly("/users?id=1&id=2");
    assertThat(users).extracting("id").containsExactly(1, 2);
    assertThat(users.get(0).address().geo().lat()).isEqualTo(-37.3);
  }

  @Test
  void emptyBatchesDoNotCallUpstream() {
    assertThat(api.postsByIds(List.of())).isEmpty();
    assertThat(requests).isEmpty();
  }

  @Test
  void nonSuccessStatusBecomesAnUpstreamException() {
    assertThatThrownBy(() -> api.commentsByPostIds(List.of(1)))
        .isInstanceOf(UpstreamException.class)
        .hasMessageContaining("500");
  }
}
