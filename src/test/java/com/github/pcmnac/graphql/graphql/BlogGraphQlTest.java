package com.github.pcmnac.graphql.graphql;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.pcmnac.graphql.FakeBlogApi;
import com.github.pcmnac.graphql.config.AppConfig;
import graphql.ExecutionResult;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class BlogGraphQlTest {

  private final FakeBlogApi api = new FakeBlogApi();
  private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

  @AfterEach
  void tearDown() {
    executor.shutdownNow();
  }

  private BlogGraphQl engine(boolean introspection) {
    var config = AppConfig.fromEnv(Map.of("GRAPHQL_INTROSPECTION", String.valueOf(introspection)));
    return new BlogGraphQl(api, config, executor);
  }

  private ExecutionResult run(BlogGraphQl engine, String query) {
    return engine.execute(query, null, null).join();
  }

  @Test
  void helloAnswers() {
    Map<String, Object> data = run(engine(false), "{ hello }").getData();
    assertThat((String) data.get("hello")).startsWith("Hello GraphQL Java");
  }

  @Test
  void postResolvesAuthorAndCommentsAndBackToThePost() {
    ExecutionResult result =
        run(
            engine(false),
            "{ post(id: 3) { title author { name address { city geo { lat } } } comments { name post { id } } } }");

    assertThat(result.getErrors()).isEmpty();
    assertThat(result.<Map<String, Object>>getData().toString())
        .contains("title=Third", "name=Ervin Howell", "name=nice", "id=3");
  }

  @Test
  void unknownPostIsNull() {
    ExecutionResult result = run(engine(false), "{ post(id: 999) { id } }");
    assertThat(result.getErrors()).isEmpty();
    assertThat(result.<Map<String, Object>>getData().get("post")).isNull();
  }

  @Test
  void sameLevelObjectsShareOneUpstreamCall() {
    ExecutionResult result = run(engine(false), "{ users { id posts { id author { id } } } }");

    assertThat(result.getErrors()).isEmpty();
    // 2 users -> 1 call for their posts; 3 posts by 2 distinct authors -> 1 call for the authors.
    assertThat(api.calls)
        .containsExactlyInAnyOrder("users", "postsByUserIds[1, 2]", "usersByIds[1, 2]");
  }

  @Test
  void loadersAreNotSharedBetweenRequests() {
    BlogGraphQl engine = engine(false);
    run(engine, "{ post(id: 1) { id } }");
    run(engine, "{ post(id: 1) { id } }");
    assertThat(api.calls).containsExactly("postsByIds[1]", "postsByIds[1]");
  }

  @Test
  void deepQueriesAreRejectedBeforeAnyUpstreamCall() {
    String deep = "{ post(id: 3) { comments { post { ".repeat(4) + "id" + " } } }".repeat(4) + " }";
    ExecutionResult result = run(engine(false), deep);
    assertThat(result.getErrors()).isNotEmpty();
    assertThat(api.calls).isEmpty();
  }

  @Test
  void introspectionIsOffUnlessEnabled() {
    String query = "{ __schema { queryType { name } } }";
    assertThat(run(engine(false), query).getErrors()).isNotEmpty();
    assertThat(run(engine(true), query).getErrors()).isEmpty();
  }

  @Test
  void upstreamFailuresAreMasked() {
    api.failing = true;
    ExecutionResult result = run(engine(false), "{ posts { id } }");
    assertThat(result.getErrors()).hasSize(1);
    assertThat(result.getErrors().get(0).getMessage())
        .isEqualTo("Internal server error")
        .doesNotContain("secret", "internal");
  }
}
