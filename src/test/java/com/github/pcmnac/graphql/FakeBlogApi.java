package com.github.pcmnac.graphql;

import com.github.pcmnac.graphql.bean.Address;
import com.github.pcmnac.graphql.bean.Comment;
import com.github.pcmnac.graphql.bean.Geo;
import com.github.pcmnac.graphql.bean.Post;
import com.github.pcmnac.graphql.bean.User;
import com.github.pcmnac.graphql.upstream.BlogApi;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** In-memory data store that records every call, so tests can assert on batching. */
public class FakeBlogApi implements BlogApi {

  public static final User LEANNE =
      new User(
          1,
          "Leanne Graham",
          "Bret",
          "leanne@example.org",
          new Address(
              "Kulas Light", "Apt. 556", "Gwenborough", "92998-3874", new Geo(-37.3159, 81.1496)));
  public static final User ERVIN = new User(2, "Ervin Howell", "Antonette", null, null);
  public static final Post POST_1 = new Post(1, "First", "Body 1", 1);
  public static final Post POST_2 = new Post(2, "Second", "Body 2", 1);
  public static final Post POST_3 = new Post(3, "Third", "Body 3", 2);
  public static final Comment COMMENT_1 = new Comment(11, 3, "nice", "text", "a@b.c");

  public final List<String> calls = new CopyOnWriteArrayList<>();
  public volatile boolean failing;

  private void record(String call) {
    calls.add(call);
    if (failing) {
      throw new IllegalStateException("secret upstream detail http://internal.example/boom");
    }
  }

  @Override
  public List<Post> posts() {
    record("posts");
    return List.of(POST_1, POST_2, POST_3);
  }

  @Override
  public List<User> users() {
    record("users");
    return List.of(LEANNE, ERVIN);
  }

  @Override
  public List<User> usersByIds(Collection<Integer> ids) {
    record("usersByIds" + ids);
    return filter(List.of(LEANNE, ERVIN), ids, User::id);
  }

  @Override
  public List<Post> postsByIds(Collection<Integer> ids) {
    record("postsByIds" + ids);
    return filter(List.of(POST_1, POST_2, POST_3), ids, Post::id);
  }

  @Override
  public List<Post> postsByUserIds(Collection<Integer> userIds) {
    record("postsByUserIds" + userIds);
    return filter(List.of(POST_1, POST_2, POST_3), userIds, Post::userId);
  }

  @Override
  public List<Comment> commentsByPostIds(Collection<Integer> postIds) {
    record("commentsByPostIds" + postIds);
    return filter(List.of(COMMENT_1), postIds, Comment::postId);
  }

  private static <T> List<T> filter(
      List<T> all, Collection<Integer> ids, java.util.function.Function<T, Integer> key) {
    List<T> out = new ArrayList<>();
    for (T item : all) {
      if (ids.contains(key.apply(item))) {
        out.add(item);
      }
    }
    return out;
  }
}
