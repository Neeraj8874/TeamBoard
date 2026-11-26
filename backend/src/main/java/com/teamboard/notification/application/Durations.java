package com.teamboard.notification.application;

import java.time.Duration;

/** Formats link lifetimes for humans: "24 hours", "30 minutes", "1 hour". */
final class Durations {

  private Durations() {}

  static String humanReadable(Duration duration) {
    long minutes = duration.toMinutes();
    if (minutes % Duration.ofHours(1).toMinutes() != 0) {
      return plural(minutes, "minute");
    }
    return plural(duration.toHours(), "hour");
  }

  private static String plural(long amount, String unit) {
    return amount + " " + unit + (amount == 1 ? "" : "s");
  }
}
