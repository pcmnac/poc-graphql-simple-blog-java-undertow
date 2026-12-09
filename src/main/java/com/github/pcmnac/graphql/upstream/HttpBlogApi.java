package com.github.pcmnac.graphql.upstream;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pcmnac.graphql.bean.Comment;
import com.github.pcmnac.graphql.bean.Post;
import com.github.pcmnac.graphql.bean.User;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** {@link BlogApi} over HTTP (JDK HttpClient) against JSONPlaceholder or a compatible service. */
public class HttpBlogApi implements BlogApi {

  private final HttpClient client;
  private final ObjectMapper mapper =
      new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
  private final String baseUrl;
  private final Duration timeout;

  public HttpBlogApi(URI baseUrl, Duration timeout) {
    this.client = HttpClient.newBuilder().connectTimeout(timeout).build();
    this.baseUrl = baseUrl.toString().replaceAll("/+$", "");
    this.timeout = timeout;
  }

  @Override
  public List<Post> posts() {
    return get("/posts", new TypeReference<>() {});
  }

  @Override
  public List<User> users() {
    return get("/users", new TypeReference<>() {});
  }

  @Override
  public List<User> usersByIds(Collection<Integer> ids) {
    return getBy("/users", "id", ids, new TypeReference<>() {});
  }

  @Override
  public List<Post> postsByIds(Collection<Integer> ids) {
    return getBy("/posts", "id", ids, new TypeReference<>() {});
  }

  @Override
  public List<Post> postsByUserIds(Collection<Integer> userIds) {
    return getBy("/posts", "userId", userIds, new TypeReference<>() {});
  }

  @Override
  public List<Comment> commentsByPostIds(Collection<Integer> postIds) {
    return getBy("/comments", "postId", postIds, new TypeReference<>() {});
  }

  private <T> List<T> getBy(
      String path, String param, Collection<Integer> values, TypeReference<List<T>> type) {
    if (values.isEmpty()) {
      return List.of();
    }
    // Values are Integers, so there is nothing to escape.
    String query = values.stream().map(v -> param + "=" + v).collect(Collectors.joining("&"));
    return get(path + "?" + query, type);
  }

  private <T> List<T> get(String pathAndQuery, TypeReference<List<T>> type) {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create(baseUrl + pathAndQuery))
            .timeout(timeout)
            .header("Accept", "application/json")
            .GET()
            .build();
    try {
      HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
      if (response.statusCode() / 100 != 2) {
        throw new UpstreamException(
            "Upstream answered " + response.statusCode() + " for " + pathAndQuery);
      }
      return mapper.readValue(response.body(), type);
    } catch (IOException e) {
      throw new UpstreamException("Upstream call failed: " + pathAndQuery, e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new UpstreamException("Interrupted: " + pathAndQuery, e);
    }
  }
}
