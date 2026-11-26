package com.teamboard.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Lets controllers declare a {@link ClientContext} parameter instead of reading the request. */
public class ClientContextArgumentResolver implements HandlerMethodArgumentResolver {

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return ClientContext.class.equals(parameter.getParameterType());
  }

  @Override
  public ClientContext resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer mavContainer,
      NativeWebRequest webRequest,
      WebDataBinderFactory binderFactory) {
    HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
    if (request == null) {
      return new ClientContext(null, null);
    }
    return from(request);
  }

  /** Builds the context from a servlet request (also used by filters and interceptors). */
  public static ClientContext from(HttpServletRequest request) {
    return new ClientContext(request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));
  }
}
