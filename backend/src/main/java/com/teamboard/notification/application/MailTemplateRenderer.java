package com.teamboard.notification.application;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Renders {@code templates/mail/<name>.txt}. The first line is {@code Subject: ...}, then a blank
 * line, then the body. {@code {{key}}} placeholders are replaced; an unknown placeholder is an
 * error rather than a silently broken email.
 *
 * <p>Plain text only, so user-supplied values (the display name) cannot inject markup. The subject
 * is fixed text and never contains user input, which rules out header injection.
 */
@Component
public class MailTemplateRenderer {

  private static final String LOCATION = "classpath:templates/mail/%s.txt";
  private static final String SUBJECT_PREFIX = "Subject: ";
  private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-zA-Z]+)}}");

  private final ResourceLoader resources;

  public MailTemplateRenderer(ResourceLoader resources) {
    this.resources = resources;
  }

  /** Renders {@code template} for {@code to} with the given placeholder values. */
  public OutgoingMail render(String template, String to, Map<String, String> values) {
    String source = load(template);
    int headerEnd = source.indexOf("\n\n");
    if (!source.startsWith(SUBJECT_PREFIX) || headerEnd < 0) {
      throw new IllegalStateException("Mail template " + template + " lacks a subject header");
    }
    String subject = source.substring(SUBJECT_PREFIX.length(), headerEnd).strip();
    return new OutgoingMail(to, subject, substitute(source.substring(headerEnd + 2), values));
  }

  private static String substitute(String body, Map<String, String> values) {
    Matcher matcher = PLACEHOLDER.matcher(body);
    StringBuilder rendered = new StringBuilder();
    while (matcher.find()) {
      String value = values.get(matcher.group(1));
      if (value == null) {
        throw new IllegalStateException("No value for mail placeholder " + matcher.group(1));
      }
      matcher.appendReplacement(rendered, Matcher.quoteReplacement(value));
    }
    matcher.appendTail(rendered);
    return rendered.toString();
  }

  private String load(String template) {
    try (InputStream in = resources.getResource(LOCATION.formatted(template)).getInputStream()) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
    } catch (IOException e) {
      throw new UncheckedIOException("Mail template " + template + " not found", e);
    }
  }
}
