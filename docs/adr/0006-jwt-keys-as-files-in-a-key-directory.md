# ADR-0006: JWT signing keys as PEM files in a key directory, addressed by `kid`

- Status: Accepted
- Date: 2026-11-24

## Context
Access tokens are signed with RS256 and must support rotation (active + previous keys,
`kid` header). The first design bound a list of per-key resource URLs. Those URLs differ
between the host (Mode B) and the container (Mode A), which forced placeholder tricks into
generated env files. A resource URL could also point to `classpath:`, i.e. a key baked into
the artifact.

## Decision
- `teamboard.jwt.key-directory` + `active-key-id` + `previous-key-ids`.
- Files: `<kid>.private.pem` (PKCS#8, needed only for the active key) and
  `<kid>.public.pem` (X.509 SPKI, needed for every trusted kid).
- Key IDs must match `^[A-Za-z0-9_-]{1,64}$`. They are re-checked in the cross-field
  validators, so a kid can never traverse out of the directory.
- `scripts/keys.{sh,ps1}` generate RSA-3072 keys. `--rotate`/`-Rotate` promotes a new key,
  keeps exactly one previous key (public half only) and prunes older ones.
- RSA-3072 rather than EdDSA: RS256 is universally supported by JOSE libraries and API
  gateways, and Nimbus' RSA path is the best-trodden one in Spring Security.

## Consequences
- Keys can only come from the filesystem, so they can never be packaged in the image.
- Works with Kubernetes/Docker secrets mounted as a directory.
- Rotation is an environment-variable change plus a file drop; see DEPLOYMENT.md.
