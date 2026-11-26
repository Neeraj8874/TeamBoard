package com.teamboard.security.authorization;

import com.teamboard.auth.application.RecentAuthentication;
import com.teamboard.membership.application.MembershipLookup;
import com.teamboard.user.application.UserDirectoryService;
import org.springframework.aop.Advisor;
import org.springframework.aop.Pointcut;
import org.springframework.aop.support.ComposablePointcut;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;
import org.springframework.security.authorization.method.AuthorizationInterceptorsOrder;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Method security. Deciding who may call: {@code @PreAuthorize} (Spring's, also behind
 * {@code @RequireUser}), {@code @RequirePermission} ({@link PermissionAuthorizationManager}) and
 * {@code @RequireSuperAdmin}. Every controller method must carry one of them or
 * {@code @PublicEndpoint} (ArchUnit). Additional restrictions on top:
 * {@code @NotWhileImpersonating} and {@code @RequiresRecentAuth} (sudo mode).
 *
 * <p>Interceptor order: the "who may call" checks first, then the impersonation restriction, then
 * sudo mode. So a non-member gets 404 and a member without the permission 403 before anything else,
 * and an impersonator is told so before being asked for a password they cannot know.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class MethodSecurityConfig {

  /** Who-may-call checks: {@code @RequirePermission}, {@code @RequireSuperAdmin}. */
  static final int CALLER_CHECK_ORDER = AuthorizationInterceptorsOrder.PRE_AUTHORIZE.getOrder() + 1;

  static final int IMPERSONATION_CHECK_ORDER = CALLER_CHECK_ORDER + 1;
  static final int RECENT_AUTH_CHECK_ORDER = IMPERSONATION_CHECK_ORDER + 1;

  /**
   * Infrastructure-role advisor, as Spring Security requires for method interceptors. The manager
   * is looked up lazily so this static bean does not force early initialisation of the data layer.
   */
  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor requirePermissionAuthorization(ObjectProvider<MembershipLookup> memberships) {
    AuthorizationManagerBeforeMethodInterceptor interceptor =
        new AuthorizationManagerBeforeMethodInterceptor(
            new AnnotationMatchingPointcut(null, RequirePermission.class, true),
            new PermissionAuthorizationManager(memberships::getObject));
    interceptor.setOrder(CALLER_CHECK_ORDER);
    return interceptor;
  }

  /** Ordered like {@link #requirePermissionAuthorization}; the two never share a method. */
  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor requireSuperAdminAuthorization(ObjectProvider<UserDirectoryService> users) {
    AuthorizationManagerBeforeMethodInterceptor interceptor =
        new AuthorizationManagerBeforeMethodInterceptor(
            new AnnotationMatchingPointcut(null, RequireSuperAdmin.class, true),
            new SuperAdminAuthorizationManager<>(users::getObject));
    interceptor.setOrder(CALLER_CHECK_ORDER);
    return interceptor;
  }

  /** Security settings are closed to impersonators; on a class or a single method. */
  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor notWhileImpersonatingAuthorization() {
    Pointcut annotated =
        new ComposablePointcut(new AnnotationMatchingPointcut(NotWhileImpersonating.class, true))
            .union(new AnnotationMatchingPointcut(null, NotWhileImpersonating.class, true));
    AuthorizationManagerBeforeMethodInterceptor interceptor =
        new AuthorizationManagerBeforeMethodInterceptor(
            annotated, new ImpersonationRestrictionAuthorizationManager());
    interceptor.setOrder(IMPERSONATION_CHECK_ORDER);
    return interceptor;
  }

  /** Sudo mode; ordered after every other check. */
  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor requiresRecentAuthAuthorization(
      ObjectProvider<RecentAuthentication> recentAuthentication) {
    AuthorizationManagerBeforeMethodInterceptor interceptor =
        new AuthorizationManagerBeforeMethodInterceptor(
            new AnnotationMatchingPointcut(null, RequiresRecentAuth.class, true),
            new RecentAuthenticationAuthorizationManager(recentAuthentication::getObject));
    interceptor.setOrder(RECENT_AUTH_CHECK_ORDER);
    return interceptor;
  }

  @Bean
  public FilterRegistrationBean<OrgContextCleanupFilter> orgContextCleanupFilter() {
    FilterRegistrationBean<OrgContextCleanupFilter> registration =
        new FilterRegistrationBean<>(new OrgContextCleanupFilter());
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
    return registration;
  }
}
