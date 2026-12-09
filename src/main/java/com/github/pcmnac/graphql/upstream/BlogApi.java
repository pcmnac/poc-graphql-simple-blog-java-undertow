package com.github.pcmnac.graphql.upstream;

import com.github.pcmnac.graphql.bean.Comment;
import com.github.pcmnac.graphql.bean.Post;
import com.github.pcmnac.graphql.bean.User;
import java.util.Collection;
import java.util.List;

/** The REST data store behind the API. The only code that talks to it implements this. */
public interface BlogApi {

  List<Post> posts();

  List<User> users();

  /** One request for many ids, e.g. {@code /users?id=1&id=2}. */
  List<User> usersByIds(Collection<Integer> ids);

  List<Post> postsByIds(Collection<Integer> ids);

  List<Post> postsByUserIds(Collection<Integer> userIds);

  List<Comment> commentsByPostIds(Collection<Integer> postIds);
}
