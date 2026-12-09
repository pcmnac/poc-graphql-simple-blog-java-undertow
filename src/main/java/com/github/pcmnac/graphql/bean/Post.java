package com.github.pcmnac.graphql.bean;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Post(int id, String title, String body, int userId) {}
