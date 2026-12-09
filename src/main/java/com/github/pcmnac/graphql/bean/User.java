package com.github.pcmnac.graphql.bean;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record User(int id, String name, String username, String email, Address address) {}
