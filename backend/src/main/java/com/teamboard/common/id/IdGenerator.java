package com.teamboard.common.id;

import java.util.UUID;

/**
 * Source of identifiers for new aggregates. Application code asks this port instead of calling
 * {@code UUID.randomUUID()} so identifiers are time-ordered (index-friendly) and tests can pin
 * them.
 */
public interface IdGenerator {

  /** Returns a new, globally unique identifier. */
  UUID newId();
}
