# ADR-0019: TOTP second factor, backup codes and the `mfa_pending` token

- Status: Accepted
- Date: 2026-11-25

## Context
The spec asks for:

- TOTP enrollment confirmed with a code;
- 10 hashed backup codes;
- disabling only after re-authentication;
- a two-step login with a 5-minute `mfa_pending` token accepted only by `/api/auth/mfa/verify`;
- rejection of a TOTP code reused within its window;
- secrets encrypted at rest with AES-256-GCM.

It names `dev.samstevens.totp` "or an equivalent maintained library".

## Decision

### Algorithm: RFC 6238 implemented in the domain, not a library
- `dev.samstevens.totp` has had no release since 2020 and pulls in a QR library and commons-codec.
- TOTP is about 40 lines: an HMAC plus dynamic truncation, using only the JDK. Owning those lines is
  easier to audit than a stale dependency.
- `Totp` is pinned to the RFC 6238 test vectors (`TotpTest`); `Base32` to the RFC 4648 vectors.
- Parameters are the ones every authenticator app supports: HMAC-SHA1, 30-second steps, 6 digits,
  ±1 step of clock drift. All candidate codes are compared in constant time.
- Secrets are 160 random bits (RFC 4226's recommendation), base32-encoded.

### QR code: rendered by the SPA
- Enrollment returns the secret and the `otpauth://` Key URI. The SPA (Phase 6) draws the QR code
  locally, so the secret never goes to an external QR service.
- The server needs no image library.

### Replay protection: the last used step, in the database
- `users.mfa_last_used_step` stores the time step of the last accepted code. Any code for that step
  or an earlier one is refused.
- This is stricter than "not the same code within its window": an older, observed code is useless
  too.
- The check runs under the user's row lock, so two parallel requests with the same code cannot both
  pass.
- Confirming the enrollment records its step as well.

### Brute force: one lockout counter for passwords and codes
- Wrong codes count towards the same 5-failure lockout as wrong passwords. A locked account accepts
  no code at all.
- The counter is cleared only when the sign-in completes. Clearing it after the password of an MFA
  account would let someone who knows the password guess codes forever, re-entering the password
  every few attempts. This is tested.
- `/api/auth/mfa/verify` is rate-limited per IP (20 / 15 min) and per account (10 / 15 min).

### The `mfa_pending` token is opaque, not a JWT
- It is 256 random bits; Redis holds `tb:mfa-pending:<sha256>` with a 5-minute TTL
  (`teamboard.mfa.challenge-ttl`, at most 5 min). The value names the user, plus any OAuth link
  waiting for the second factor.
- It is not a JWT, so the resource server can never accept it as an access token: a request to
  `/api/**` with it is rejected (tested). It is single-use (deleted on success), and it can be
  revoked, which a JWT cannot without a deny-list.
- This replaces the Phase 1 plan to give it its own JWT decoder.
- A wrong code does not consume the token, so a typo does not force the password again. The
  lockout bounds the attempts.

### Backup codes
- There are 10 codes of 16 characters from Crockford's base32 alphabet (no I, L, O or U), shown as
  `XXXX-XXXX-XXXX-XXXX`: 80 random bits each.
- At that entropy a plain SHA-256 is safe, as for tokens. Codes are looked up by hash, and a
  conditional `UPDATE … WHERE used_at IS NULL` makes each one single-use even under concurrency.
- Input is case- and separator-insensitive. Codes are shown once; regenerating replaces all of them.

### Encryption at rest
- `MfaSecretConverter` is a JPA `AttributeConverter` using AES-256-GCM with a fresh 96-bit IV per
  value. The stored format is `v1:` + base64(iv ‖ ciphertext ‖ tag).
- The column name is the GCM associated data, so a ciphertext copied into another column does not
  decrypt.
- The key is `TEAMBOARD_MFA_ENCRYPTION_KEY`: 32 bytes, validated at startup, created once by
  `make keys`.
- A database CHECK refuses plaintext (the value must start with `v1:`).

### Life cycle (every change needs sudo mode)
- `POST /api/users/me/mfa/enrollment` stores a new secret that is **not yet required**. Starting
  again replaces it, so an abandoned QR code never becomes valid.
- `POST …/enrollment/confirm {code}` enables MFA, returns the backup codes once, and **ends every
  other session**, which was established without the second factor.
- `POST …/backup-codes` regenerates the codes. `DELETE /api/users/me/mfa` disables MFA, deletes the
  codes and emails the owner.
- Enrolling and regenerating also need sudo mode, beyond the spec's "disable":
  - With a stolen access token alone, an attacker could otherwise enrol their own authenticator
    (locking the owner out at the next sign-in) or read fresh backup codes.
  - For an MFA account, sudo mode itself needs a code (ADR-0020).

## Consequences
- Two TOTP sign-ins within the same 30 seconds need two different codes; the second waits for the
  next step or uses a backup code. This is inherent to single-use codes.
- Rotating `TEAMBOARD_MFA_ENCRYPTION_KEY` needs a re-encryption job. The `v1:` prefix leaves room
  for a key id; until then the key is never rotated (`make keys` keeps it).
- MFA applies to OAuth sign-ins as well (ADR-0018).
