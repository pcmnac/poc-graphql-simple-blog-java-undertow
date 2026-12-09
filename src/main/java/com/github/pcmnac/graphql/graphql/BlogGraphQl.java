package com.github.pcmnac.graphql.graphql;

import com.github.pcmnac.graphql.bean.Comment;
import com.github.pcmnac.graphql.bean.Post;
import com.github.pcmnac.graphql.bean.User;
import com.github.pcmnac.graphql.config.AppConfig;
import com.github.pcmnac.graphql.upstream.BlogApi;
import graphql.ExecutionInput;
import graphql.ExecutionResult;
import graphql.GraphQL;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.analysis.MaxQueryDepthInstrumentation;
import graphql.execution.DataFetcherExceptionHandler;
import graphql.execution.DataFetcherExceptionHandlerResult;
import graphql.introspection.Introspection;
import graphql.schema.DataFetchingEnvironment;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.SchemaGenerator;
import graphql.schema.idl.SchemaParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.dataloader.BatchLoader;
import org.dataloader.DataLoader;
import org.dataloader.DataLoaderFactory;
import org.dataloader.DataLoaderRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The GraphQL engine: schema, resolvers (data fetchers) and per-request DataLoaders. Each request
 * gets fresh loaders, so batching works within a request and nothing is cached across requests.
 */
public final class BlogGraphQl {

  private static final Logger LOG = LoggerFactory.getLogger(BlogGraphQl.class);
  private static final String SCHEMA = "/graphql/simple-blog.schema.graphqls";

  private final BlogApi api;
  private final boolean introspection;
  private final Executor executor;
  private final GraphQL graphQL;

  public BlogGraphQl(BlogApi api, AppConfig config, Executor executor) {
    this.api = api;
    this.introspection = config.introspection();
    this.executor = executor;
    var wiring =
        RuntimeWiring.newRuntimeWiring()
            .type(
                "Query",
                t ->
                    t.dataFetcher(
                            "hello",
                            env -> "Hello GraphQL Java (graphql-java + Undertow + DataLoader)")
                        .dataFetcher("posts", env -> async(api::posts))
                        .dataFetcher(
                            "post", env -> loader(env, "posts").load(env.getArgument("id")))
                        .dataFetcher("users", env -> async(api::users)))
            .type(
                "Post",
                t ->
                    t.dataFetcher(
                            "author",
                            env -> loader(env, "users").load(env.<Post>getSource().userId()))
                        .dataFetcher(
                            "comments",
                            env -> loader(env, "commentsByPost").load(env.<Post>getSource().id())))
            .type(
                "Comment",
                t ->
                    t.dataFetcher(
                        "post",
                        env -> loader(env, "posts").load(env.<Comment>getSource().postId())))
            .type(
                "User",
                t ->
                    t.dataFetcher(
                        "posts",
                        env -> loader(env, "postsByUser").load(env.<User>getSource().id())))
            .build();
    var schema =
        new SchemaGenerator()
            .makeExecutableSchema(new SchemaParser().parse(schemaReader()), wiring);
    this.graphQL =
        GraphQL.newGraphQL(schema)
            // The schema is cyclic (Post.comments.post.comments...): bound the fan-out.
            .instrumentation(new MaxQueryDepthInstrumentation(config.maxQueryDepth()))
            .defaultDataFetcherExceptionHandler(MASKING_HANDLER)
            .build();
  }

  /**
   * Executes one request. Syntax and validation errors reach the client; resolver failures are
   * masked.
   */
  public CompletableFuture<ExecutionResult> execute(
      String query, String operationName, Map<String, Object> variables) {
    return graphQL.executeAsync(
        ExecutionInput.newExecutionInput()
            .query(query)
            .operationName(operationName)
            .variables(variables == null ? Map.of() : variables)
            .dataLoaderRegistry(newLoaders())
            // Per request: introspection (__schema, __type) is refused unless enabled in the
            // config.
            .graphQLContext(Map.of(Introspection.INTROSPECTION_DISABLED, !introspection))
            .build());
  }

  private DataLoaderRegistry newLoaders() {
    return DataLoaderRegistry.newRegistry()
        .register("users", byId(ids -> api.usersByIds(ids), User::id))
        .register("posts", byId(ids -> api.postsByIds(ids), Post::id))
        .register("commentsByPost", grouped(ids -> api.commentsByPostIds(ids), Comment::postId))
        .register("postsByUser", grouped(ids -> api.postsByUserIds(ids), Post::userId))
        .build();
  }

  /** Batch loader for "one object per id": result order follows the keys, missing ids give null. */
  private <V> DataLoader<Integer, V> byId(
      Function<Collection<Integer>, List<V>> fetch, Function<V, Integer> idOf) {
    BatchLoader<Integer, V> batch =
        ids ->
            async(() -> {
              Map<Integer, V> byId = new HashMap<>();
              for (V value : fetch.apply(ids.stream().distinct().toList())) {
                byId.putIfAbsent(idOf.apply(value), value);
              }
              return ids.stream().map(byId::get).collect(Collectors.toCollection(ArrayList::new));
            });
    return DataLoaderFactory.newDataLoader(batch);
  }

  /** Batch loader for "many objects per id" (comments of a post, posts of a user). */
  private <V> DataLoader<Integer, List<V>> grouped(
      Function<Collection<Integer>, List<V>> fetch, Function<V, Integer> keyOf) {
    BatchLoader<Integer, List<V>> batch =
        ids ->
            async(() -> {
              Map<Integer, List<V>> byKey =
                  fetch.apply(ids.stream().distinct().toList()).stream()
                      .collect(Collectors.groupingBy(keyOf));
              return ids.stream()
                  .map(id -> byKey.getOrDefault(id, List.of()))
                  .collect(Collectors.toCollection(ArrayList::new));
            });
    return DataLoaderFactory.newDataLoader(batch);
  }

  private <T> CompletableFuture<T> async(Supplier<T> supplier) {
    return CompletableFuture.supplyAsync(supplier, executor);
  }

  private static <K, V> DataLoader<K, V> loader(DataFetchingEnvironment env, String name) {
    return Objects.requireNonNull(env.<K, V>getDataLoader(name), "missing data loader " + name);
  }

  private static InputStreamReader schemaReader() {
    InputStream in = BlogGraphQl.class.getResourceAsStream(SCHEMA);
    if (in == null) {
      throw new IllegalStateException("Schema not found on the classpath: " + SCHEMA);
    }
    return new InputStreamReader(in, StandardCharsets.UTF_8);
  }

  /** Resolver failures: full detail in the log, a generic message for the client. */
  private static final DataFetcherExceptionHandler MASKING_HANDLER =
      params -> {
        LOG.error("Resolver failed at {}", params.getPath(), params.getException());
        GraphQLError error =
            GraphqlErrorBuilder.newError()
                .message("Internal server error")
                .path(params.getPath())
                .location(params.getSourceLocation())
                .extensions(Map.of("classification", "INTERNAL_ERROR"))
                .build();
        return CompletableFuture.completedFuture(
            DataFetcherExceptionHandlerResult.newResult().error(error).build());
      };
}
