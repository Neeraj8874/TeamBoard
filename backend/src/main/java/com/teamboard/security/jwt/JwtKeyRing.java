package com.teamboard.security.jwt;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * The signing key and the verification key set, loaded once from the PEM files named by {@link
 * JwtProperties}. Only the active key's private half is ever loaded.
 *
 * @param signingKey the active key, with its private key, used to sign new tokens
 * @param verificationKeys public halves of the active and previous keys
 */
public record JwtKeyRing(RSAKey signingKey, JWKSet verificationKeys) {

  /** Reads the key files. Fails fast: a missing or malformed key stops the application. */
  public static JwtKeyRing load(JwtProperties properties) {
    String activeId = properties.activeKeyId();
    RSAKey signing =
        new RSAKey.Builder(readPublicKey(properties.publicKeyFile(activeId)))
            .privateKey(readPrivateKey(properties.privateKeyFile(activeId)))
            .keyID(activeId)
            .keyUse(KeyUse.SIGNATURE)
            .algorithm(JWSAlgorithm.RS256)
            .build();
    List<JWK> publicKeys =
        properties.verificationKeyIds().stream()
            .map(id -> (JWK) publicJwk(id, readPublicKey(properties.publicKeyFile(id))))
            .toList();
    return new JwtKeyRing(signing, new JWKSet(publicKeys));
  }

  private static RSAKey publicJwk(String keyId, RSAPublicKey key) {
    return new RSAKey.Builder(key)
        .keyID(keyId)
        .keyUse(KeyUse.SIGNATURE)
        .algorithm(JWSAlgorithm.RS256)
        .build();
  }

  private static RSAPublicKey readPublicKey(Path file) {
    try (InputStream in = Files.newInputStream(file)) {
      return RsaKeyConverters.x509().convert(in);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read JWT public key " + file.getFileName(), e);
    }
  }

  private static RSAPrivateKey readPrivateKey(Path file) {
    try (InputStream in = Files.newInputStream(file)) {
      return RsaKeyConverters.pkcs8().convert(in);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read JWT private key " + file.getFileName(), e);
    }
  }

  /** Never render key material. */
  @Override
  public String toString() {
    return "JwtKeyRing[signingKeyId=" + signingKey.getKeyID() + "]";
  }
}
