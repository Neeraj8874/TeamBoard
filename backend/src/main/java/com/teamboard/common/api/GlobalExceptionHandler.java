package com.teamboard.common.api;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;
import com.teamboard.common.domain.RetryLaterException;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * The single place where exceptions become HTTP responses.
 *
 * <p>Domain exceptions map by {@link ErrorCategory}; Spring MVC's own exceptions keep their
 * standard status but gain our problem fields; anything unexpected becomes a generic 500 whose
 * details stay in the server log, correlated by request ID.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  static final String VALIDATION_ERRORS_PROPERTY = "errors";
  static final String UNEXPECTED_ERROR_DETAIL =
      "An unexpected error occurred. Quote the requestId when reporting this problem.";

  private static final long MILLIS_PER_SECOND = 1000L;
  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  private final ProblemDetailFactory problems;

  public GlobalExceptionHandler(ProblemDetailFactory problems) {
    this.problems = problems;
  }

  @ExceptionHandler(DomainException.class)
  public ProblemDetail handleDomainException(DomainException exception) {
    return problems.create(
        statusFor(exception.category()), exception.code(), exception.getMessage());
  }

  /** Rate limits: the problem plus a {@code Retry-After} header in whole seconds (rounded up). */
  @ExceptionHandler(RetryLaterException.class)
  public ResponseEntity<ProblemDetail> handleRetryLater(RetryLaterException exception) {
    long seconds =
        Math.max(
            1L, (exception.retryAfter().toMillis() + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND);
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
        .header(HttpHeaders.RETRY_AFTER, Long.toString(seconds))
        .body(handleDomainException(exception));
  }

  /**
   * Two requests updated the same row at once and JPA's {@code @Version} check caught it. The loser
   * gets the same answer as a stale explicit version: reload and retry.
   */
  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  public ProblemDetail handleConcurrentUpdate(ObjectOptimisticLockingFailureException exception) {
    return problems.create(
        HttpStatus.CONFLICT,
        "concurrent-update",
        "The resource was changed by someone else. Reload it and try again.");
  }

  /**
   * A unique or foreign-key constraint rejected a write that passed the application's own checks,
   * typically two concurrent requests racing for the same unique value. The constraint held; the
   * client gets a generic conflict without database details.
   */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ProblemDetail handleConstraintViolation(DataIntegrityViolationException exception) {
    LOG.info("Write rejected by a database constraint: {}", exception.getClass().getSimpleName());
    return problems.create(
        HttpStatus.CONFLICT,
        "conflict",
        "The request conflicts with the current state. Try again.");
  }

  /**
   * Security exceptions thrown by method security inside the dispatcher are re-thrown untouched so
   * Spring Security's {@code ExceptionTranslationFilter} decides between 401 and 403. Catching them
   * here would turn them into 500s via the generic handler below.
   */
  @ExceptionHandler(AccessDeniedException.class)
  public void rethrowAccessDenied(AccessDeniedException exception) {
    throw exception;
  }

  /** See {@link #rethrowAccessDenied}: 401 handling belongs to the security entry point. */
  @ExceptionHandler(AuthenticationException.class)
  public void rethrowAuthenticationFailure(AuthenticationException exception) {
    throw exception;
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpected(Exception exception) {
    LOG.error("Unhandled exception", exception);
    return problems.create(
        HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", UNEXPECTED_ERROR_DETAIL);
  }

  /** Reports which fields failed and why, but never echoes the rejected values back. */
  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    ProblemDetail problem =
        problems.create(HttpStatus.BAD_REQUEST, "validation-failed", "Request validation failed.");
    problem.setProperty(VALIDATION_ERRORS_PROPERTY, fieldViolations(exception));
    return ResponseEntity.badRequest().headers(headers).body(problem);
  }

  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception exception,
      Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    if (body instanceof ProblemDetail problem) {
      problems.enrich(problem, codeFor(statusCode));
    }
    return super.handleExceptionInternal(exception, body, headers, statusCode, request);
  }

  private static List<FieldViolation> fieldViolations(MethodArgumentNotValidException exception) {
    return exception.getBindingResult().getFieldErrors().stream()
        .map(GlobalExceptionHandler::toViolation)
        .toList();
  }

  private static FieldViolation toViolation(FieldError error) {
    return new FieldViolation(error.getField(), error.getDefaultMessage());
  }

  private static String codeFor(HttpStatusCode statusCode) {
    HttpStatus status = HttpStatus.resolve(statusCode.value());
    String reason = status == null ? "http-" + statusCode.value() : status.name();
    return reason.toLowerCase(Locale.ROOT).replace('_', '-');
  }

  static HttpStatus statusFor(ErrorCategory category) {
    return switch (category) {
      case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
      case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
      case FORBIDDEN -> HttpStatus.FORBIDDEN;
      case NOT_FOUND -> HttpStatus.NOT_FOUND;
      case CONFLICT -> HttpStatus.CONFLICT;
      case TOO_MANY_REQUESTS -> HttpStatus.TOO_MANY_REQUESTS;
    };
  }
}
