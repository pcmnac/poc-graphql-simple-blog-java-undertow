package com.github.pcmnac.graphql.bean;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Geo(double lat, double lng) {}
