# Demo

A tour of TeamBoard's security behaviour on the seeded demo data. Start the stack first:

```bash
cp .env.example .env && make keys   # once
make up                             # app on http://localhost:5173, Mailpit on :8025
```

Every demo account uses the password **`TeamBoard-demo-2026`** (see
[LOCAL_DEVELOPMENT.md §6](LOCAL_DEVELOPMENT.md#6-demo-accounts)).

## 1. Automated: `make demo`

`scripts/demo.mjs` runs these 20 checks against the API (through the SPA's origin) and prints
PASS or FAIL for each. It exits non-zero if any check fails.

| # | What it shows | Expected |
|---|---------------|----------|
| 1–2 | A VIEWER can read projects but not create one: roles come from the database, not the token | 200, 403 |
| 3–4 | Tenant isolation: another org (and a project id from it) is invisible | 404, 404 |
| 5 | Mass assignment: `"role": "OWNER"` in a body is rejected | 400 |
| 6–8 | Refresh-token rotation; re-using the old token revokes the whole session, including its access tokens | 200, 401, 401 |
| 9 | Logout kills the access token immediately (`sid` deny-list) | 401 |
| 10–14 | API key: created once (sudo mode), `task:read` can list tasks but not delete them, no account endpoints, revocation is immediate | 201, 200, 403, 403, 401 |
| 15–19 | Super-admin impersonation: needs a reason and sudo mode, acts as the viewer, security settings stay closed, viewers cannot use the admin API, ending it kills the token | 201, 200, 403, 403, 401 |
| 20 | All of it is in the org's audit log | `API_KEY_CREATED`, `API_KEY_REVOKED`, `IMPERSONATED_REQUEST`, … |

The demo uses the rate-limited login endpoint about ten times. If you run it repeatedly within
a minute and get 429, wait for `Retry-After`. `make e2e` resets the buckets.

## 2. In the browser (10 minutes)

1. **Roles in the UI.** Sign in as `viewer@acme.example.com`. Projects and tasks are read-only,
   there is no "New project" form, and the Members page has no invite form. Sign out and sign in
   as `owner@acme.example.com`: everything appears. Compare *Roles* in both sessions. The page
   lists the permissions the **server** reports for you.
2. **"Own" rules.** As `member@acme.example.com`, open *Website launch*. The member can move and
   edit "Write the launch announcement" (created by them), but not "Set up analytics" (created
   by the owner).
3. **Tenant isolation.** Copy a Globex org id (sign in as `owner@globex.example.com`, then look at
   the URL), sign in as an Acme user and open `/orgs/<that id>`: *The organization was not
   found.* It is a 404, not a 403, so the org's existence is not revealed.
4. **Silent refresh.** Open the browser's dev tools. *Application → Local/Session Storage* is
   empty, and the only cookie is the HttpOnly `tb_refresh` on `/api/auth/refresh`. Reload the
   page: you stay signed in (one refresh call in the *Network* tab).
5. **MFA.** Sign in as `mfa@acme.example.com`. You are asked for a code: add the secret
   `JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP` to an authenticator app (manual entry), or run
   `oathtool --totp -b JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP`. The same code cannot be used twice.
6. **Sudo mode.** As any user, open *Account security* about ten minutes after signing in and
   change the password: a dialog asks for your password first, then the change goes through.
7. **API keys.** As `owner@acme.example.com`, open *API keys* and create a key with only
   `task:read`. Copy it (it is shown once), then:

   ```bash
   KEY=tb_live_…; ORG=<acme org id>
   curl -s -H "X-API-Key: $KEY" http://localhost:5173/api/orgs/$ORG/projects            # 403: no project:read scope
   curl -s -H "X-API-Key: $KEY" http://localhost:5173/api/users/me                     # 403: account endpoint
   ```

   Revoke it and repeat: 401.
8. **Impersonation.** Sign in as `superadmin@teamboard.example.com`, open *Admin*, find
   `viewer@acme.example.com`, choose *Impersonate* and give a reason. A yellow banner shows who
   you are acting as and until when. *Account security* is closed. *Exit impersonation* brings you
   back. *Platform audit* lists `IMPERSONATION_STARTED` with your reason, and each request you
   made.
9. **Audit log.** As `owner@acme.example.com`, open *Audit log*: logins are platform entries;
   here you see role changes, invitations, API keys, deletes and impersonated requests, with the
   actor, the API key and the impersonator. Filter by action, e.g. `API_KEY_CREATED`.
10. **Emails.** Sign up a new user, or use *Forgot password*. Every email lands in Mailpit
    (http://localhost:8025). Its links put the token in the `#fragment`, which the SPA strips from
    the address bar as soon as it has read it.

## 3. Attack tests

The full catalogue (forged JWTs, `alg: none`, algorithm confusion, refresh reuse, CSRF, IDOR,
raw-SQL RLS bypass, brute force, enumeration, mass assignment, privilege escalation, API-key
scope escalation, impersonation limits, append-only audit log, and more) runs in the backend
build. See [TESTING.md](TESTING.md#attack-test-catalogue).
