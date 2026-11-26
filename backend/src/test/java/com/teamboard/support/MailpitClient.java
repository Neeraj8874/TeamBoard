package com.teamboard.support;

import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Minimal client for the Mailpit API (https://mailpit.axllent.org/docs/api-v1/). */
public final class MailpitClient {

  private static final Pattern TOKEN_IN_FRAGMENT = Pattern.compile("#token=([A-Za-z0-9_-]+)");
  private static final Duration DELIVERY_TIMEOUT = Duration.ofSeconds(15);

  private final String baseUrl;
  private final HttpClient http = HttpClient.newHttpClient();
  private final ObjectMapper json = new ObjectMapper();

  MailpitClient(String baseUrl) {
    this.baseUrl = baseUrl;
  }

  /** An email as Mailpit stores it. */
  public record Mail(String subject, String text) {}

  /** Waits until at least {@code count} messages to {@code recipient} have arrived. */
  public List<Mail> awaitMessagesTo(String recipient, int count) {
    List<Mail> found = new ArrayList<>();
    await()
        .atMost(DELIVERY_TIMEOUT)
        .until(() -> {
          found.clear();
          found.addAll(messagesTo(recipient));
          return found.size() >= count;
        });
    return List.copyOf(found);
  }

  /** The newest message to {@code recipient} whose subject contains {@code subjectPart}. */
  public Mail awaitMessage(String recipient, String subjectPart) {
    List<Mail> match = new ArrayList<>();
    await()
        .atMost(DELIVERY_TIMEOUT)
        .until(() -> {
          match.clear();
          messagesTo(recipient).stream()
              .filter(mail -> mail.subject().contains(subjectPart))
              .findFirst()
              .ifPresent(match::add);
          return !match.isEmpty();
        });
    return match.get(0);
  }

  /** The single-use token in the link of {@code mail}. */
  public static String tokenIn(Mail mail) {
    Matcher matcher = TOKEN_IN_FRAGMENT.matcher(mail.text());
    if (!matcher.find()) {
      throw new AssertionError("No #token= link in mail: " + mail.subject());
    }
    return matcher.group(1);
  }

  /** Every message to {@code recipient}, newest first. */
  public List<Mail> messagesTo(String recipient) {
    String query = URLEncoder.encode("to:\"" + recipient + "\"", StandardCharsets.UTF_8);
    JsonNode result = get("/api/v1/search?query=" + query);
    List<Mail> mails = new ArrayList<>();
    for (JsonNode message : result.path("messages")) {
      JsonNode full = get("/api/v1/message/" + message.path("ID").asText());
      mails.add(new Mail(full.path("Subject").asText(), full.path("Text").asText()));
    }
    return mails;
  }

  private JsonNode get(String path) {
    try {
      HttpResponse<String> response =
          http.send(
              HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build(),
              HttpResponse.BodyHandlers.ofString());
      return json.readTree(response.body());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
