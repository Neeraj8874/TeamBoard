package com.teamboard.common.api;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Stable JSON shape for paginated lists. Spring's {@code Page} serialisation is not a stable API,
 * so endpoints return this record instead.
 *
 * @param content the items on this page
 * @param page zero-based page index
 * @param size requested page size (capped by {@code spring.data.web.pageable.max-page-size})
 * @param totalElements total number of items
 * @param totalPages total number of pages
 */
public record PageResponse<T>(
    List<T> content, int page, int size, long totalElements, int totalPages) {

  public PageResponse {
    content = List.copyOf(content);
  }

  /** Converts a page of application views, mapping each item to its response type. */
  public static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> mapper) {
    return new PageResponse<>(
        page.getContent().stream().map(mapper).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages());
  }
}
