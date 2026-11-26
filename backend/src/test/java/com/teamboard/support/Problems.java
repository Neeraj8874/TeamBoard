package com.teamboard.support;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.springframework.test.web.servlet.ResultMatcher;

/** Assertions on RFC 7807 problem responses. */
public final class Problems {

  private Problems() {}

  /** The response is the problem {@code urn:teamboard:problem:<code>}. */
  public static ResultMatcher problemType(String code) {
    return jsonPath("$.type").value("urn:teamboard:problem:" + code);
  }
}
