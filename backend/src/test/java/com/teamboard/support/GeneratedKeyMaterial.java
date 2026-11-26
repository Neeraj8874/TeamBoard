package com.teamboard.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates throw-away signing keys and encryption keys at test time, so no key material (not even
 * test keys) is ever committed to the repository.
 */
public final class GeneratedKeyMaterial {

  private static final int RSA_KEY_BITS = 2048;
  private static final int AES_256_KEY_BYTES = 32;
  private static final int PEM_LINE_LENGTH = 64;

  private GeneratedKeyMaterial() {}

  /** Paths of a freshly generated RSA key pair written as PEM files. */
  public record PemKeyPair(String keyId, Path privateKey, Path publicKey) {}

  /** Writes a new RSA key pair as PKCS#8 / X.509 PEM files into {@code directory}. */
  public static PemKeyPair writeRsaKeyPair(Path directory, String keyId) {
    try {
      KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(RSA_KEY_BITS);
      KeyPair pair = generator.generateKeyPair();
      Path privateKey = directory.resolve(keyId + ".private.pem");
      Path publicKey = directory.resolve(keyId + ".public.pem");
      Files.writeString(privateKey, pem("PRIVATE KEY", pair.getPrivate().getEncoded()));
      Files.writeString(publicKey, pem("PUBLIC KEY", pair.getPublic().getEncoded()));
      return new PemKeyPair(keyId, privateKey, publicKey);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("RSA is not available", e);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** A random base64-encoded AES-256 key. */
  public static String randomAes256KeyBase64() {
    byte[] key = new byte[AES_256_KEY_BYTES];
    new SecureRandom().nextBytes(key);
    return Base64.getEncoder().encodeToString(key);
  }

  private static String pem(String type, byte[] der) {
    String body =
        Base64.getMimeEncoder(PEM_LINE_LENGTH, "\n".getBytes(StandardCharsets.US_ASCII))
            .encodeToString(der);
    return "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n";
  }
}
