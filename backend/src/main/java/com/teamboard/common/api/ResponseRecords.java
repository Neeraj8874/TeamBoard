package com.teamboard.common.api;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.RegexPatternTypeFilter;
import org.springframework.util.ClassUtils;

/** Finds the API response records ({@code com.teamboard..api.*Response}) by classpath scan. */
final class ResponseRecords {

  private static final String BASE_PACKAGE = "com.teamboard";
  private static final Pattern RESPONSE =
      Pattern.compile("com\\.teamboard\\..*\\.api\\.[A-Za-z]+Response");

  private ResponseRecords() {}

  static List<Class<?>> find() {
    ClassPathScanningCandidateComponentProvider scanner =
        new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new RegexPatternTypeFilter(RESPONSE));
    return scanner.findCandidateComponents(BASE_PACKAGE).stream()
        .<Class<?>>map(definition -> load(Objects.requireNonNull(definition.getBeanClassName())))
        .filter(Class::isRecord)
        .toList();
  }

  private static Class<?> load(String name) {
    return ClassUtils.resolveClassName(name, ClassUtils.getDefaultClassLoader());
  }
}
