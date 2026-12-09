package com.github.pcmnac.graphql.bean;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Comment(int id, int postId, String name, String body, String email) {}
