package com.teamboard.security.authentication;

import com.teamboard.audit.application.AuditCallerProvider;
import com.teamboard.audit.domain.AuditCaller;
import com.teamboard.common.web.ClientContext;
import com.teamboard.common.web.ClientContextArgumentResolver;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The audit caller from the Spring Security context of the current request: user (or impersonated
 * user and impersonator), or API key and the member it acts as; plus the client address.
 */
@Component
class SecurityContextAuditCallerProvider implements AuditCallerProvider {

  @Override
  public AuditCaller current() {
    Optional<ClientContext> client = currentClient();
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    Optional<UUID> user = Optional.empty();
    Optional<UUID> apiKey = Optional.empty();
    Optional<UUID> impersonator = Optional.empty();
    if (authentication instanceof AuthenticatedUserToken token) {
      user = Optional.of(token.getPrincipal().userId());
      impersonator = token.impersonatorId();
    } else if (authentication instanceof ApiKeyAuthenticationToken token
        && token.apiKey().isPresent()) {
      user = token.apiKey().map(ApiKeyPrincipal::createdBy);
      apiKey = token.apiKey().map(ApiKeyPrincipal::keyId);
    }
    return new AuditCaller(
        user,
        apiKey,
        impersonator,
        client.map(ClientContext::ipAddress),
        client.map(ClientContext::userAgent));
  }

  private static Optional<ClientContext> currentClient() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request) {
      return Optional.of(ClientContextArgumentResolver.from(request.getRequest()));
    }
    return Optional.empty();
  }
}
