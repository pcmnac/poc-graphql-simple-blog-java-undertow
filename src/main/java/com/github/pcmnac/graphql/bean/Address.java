package com.github.pcmnac.graphql.bean;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Address(String street, String suite, String city, String zipcode, Geo geo) {}
