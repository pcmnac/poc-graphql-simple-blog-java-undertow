package com.github.pcmnac.graphql.upstream;

/** The data store failed or answered with something unusable. Never shown to clients. */
public class UpstreamException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public UpstreamException(String message, Throwable cause) {
    super(message, cause);
  }

  public UpstreamException(String message) {
    super(message);
  }
}
