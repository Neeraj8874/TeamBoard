package com.teamboard.common.crypto;

import java.io.ByteArrayOutputStream;

/**
 * RFC 4648 base32 without padding: the encoding authenticator apps expect for TOTP secrets.
 * Decoding is strict (only {@code A-Z2-7}, case-insensitive) so a corrupted secret fails loudly
 * instead of yielding a different key.
 */
public final class Base32 {

  private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  private static final int BITS_PER_CHAR = 5;
  private static final int BITS_PER_BYTE = 8;
  private static final int CHAR_MASK = 0x1F;
  private static final int BYTE_MASK = 0xFF;
  private static final int ROUNDING = BITS_PER_CHAR - 1;

  private Base32() {}

  /** Encodes {@code data} as upper-case base32 without padding. */
  public static String encode(byte[] data) {
    StringBuilder out = new StringBuilder((data.length * BITS_PER_BYTE + ROUNDING) / BITS_PER_CHAR);
    int buffer = 0;
    int bits = 0;
    for (byte b : data) {
      buffer = (buffer << BITS_PER_BYTE) | (b & BYTE_MASK);
      bits += BITS_PER_BYTE;
      while (bits >= BITS_PER_CHAR) {
        bits -= BITS_PER_CHAR;
        out.append(ALPHABET.charAt((buffer >> bits) & CHAR_MASK));
      }
    }
    if (bits > 0) {
      out.append(ALPHABET.charAt((buffer << (BITS_PER_CHAR - bits)) & CHAR_MASK));
    }
    return out.toString();
  }

  /**
   * Decodes unpadded base32.
   *
   * @throws IllegalArgumentException if {@code encoded} contains a character outside the alphabet
   */
  public static byte[] decode(String encoded) {
    ByteArrayOutputStream out =
        new ByteArrayOutputStream(encoded.length() * BITS_PER_CHAR / BITS_PER_BYTE);
    int buffer = 0;
    int bits = 0;
    for (int i = 0; i < encoded.length(); i++) {
      int value = valueOf(encoded.charAt(i));
      buffer = (buffer << BITS_PER_CHAR) | value;
      bits += BITS_PER_CHAR;
      if (bits >= BITS_PER_BYTE) {
        bits -= BITS_PER_BYTE;
        out.write((buffer >> bits) & BYTE_MASK);
      }
    }
    return out.toByteArray();
  }

  /** ASCII-only case folding: no locale- or Unicode-dependent mapping is involved. */
  private static int valueOf(char c) {
    char upper = c >= 'a' && c <= 'z' ? (char) (c - ('a' - 'A')) : c;
    int value = ALPHABET.indexOf(upper);
    if (value < 0) {
      throw new IllegalArgumentException("Not a base32 string");
    }
    return value;
  }
}
