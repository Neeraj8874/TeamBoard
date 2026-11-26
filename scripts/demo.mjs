// A guided, self-checking tour of TeamBoard's security behaviour against the running stack
// (`make up`, dev profile with demo data). Each step prints PASS or FAIL with what it proves.
// Usage: node scripts/demo.mjs [baseUrl]   (default http://localhost:5173)
const BASE = process.argv[2] ?? process.env.DEMO_BASE_URL ?? 'http://localhost:5173';
const PASSWORD = process.env.DEMO_PASSWORD ?? 'TeamBoard-demo-2026';
let failures = 0;

async function call(method, path, { token, apiKey, body, headers = {} } = {}) {
  const response = await fetch(BASE + path, {
    method,
    headers: {
      'Content-Type': 'application/json',
      Origin: BASE,
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(apiKey ? { 'X-API-Key': apiKey } : {}),
      ...headers,
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    json = null;
  }
  return { status: response.status, json, cookies: response.headers.getSetCookie?.() ?? [] };
}

function check(title, actual, expected, detail = '') {
  const ok = Array.isArray(expected) ? expected.includes(actual) : actual === expected;
  if (!ok) failures += 1;
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${title}  (got ${actual}${ok ? '' : `, expected ${expected}`})${detail ? `\n      ${detail}` : ''}`);
}

async function login(email) {
  const { status, json, cookies } = await call('POST', '/api/auth/login', { body: { email, password: PASSWORD } });
  if (status !== 200) throw new Error(`Cannot sign in as ${email} (${status}). Is the demo data loaded (make seed)?`);
  return { token: json.accessToken, refresh: cookies.find((c) => c.startsWith('tb_refresh='))?.split(';')[0] };
}

async function refresh(refreshCookie) {
  const csrf = await fetch(`${BASE}/api/auth/csrf`);
  const csrfCookie = csrf.headers.getSetCookie().find((c) => c.startsWith('XSRF-TOKEN='))?.split(';')[0];
  const { token } = await csrf.json();
  return call('POST', '/api/auth/refresh', { headers: { 'X-XSRF-TOKEN': token, Cookie: `${csrfCookie}; ${refreshCookie}` } });
}

const orgsOf = async (token) => (await call('GET', '/api/orgs', { token })).json.content;

console.log(`TeamBoard security demo against ${BASE}\n`);

// 1. Roles come from the database: a viewer can read but not write.
const viewer = await login('viewer@acme.example.com');
const acme = (await orgsOf(viewer.token))[0].id;
check('Viewer can list projects', (await call('GET', `/api/orgs/${acme}/projects`, { token: viewer.token })).status, 200);
check('Viewer cannot create a project (RBAC)', (await call('POST', `/api/orgs/${acme}/projects`, { token: viewer.token, body: { name: 'X', description: '' } })).status, 403);

// 2. Tenant isolation: another org is invisible, not merely forbidden.
const globexOwner = await login('owner@globex.example.com');
const globex = (await orgsOf(globexOwner.token))[0].id;
const projects = (await call('GET', `/api/orgs/${acme}/projects`, { token: viewer.token })).json.content;
check("Acme viewer requests Globex's org (cross-tenant)", (await call('GET', `/api/orgs/${globex}`, { token: viewer.token })).status, 404);
check("Globex owner requests an Acme project by id (IDOR)", (await call('GET', `/api/orgs/${globex}/projects/${projects[0].id}`, { token: globexOwner.token })).status, 404);

// 3. Mass assignment: privileged fields in a body are rejected.
check('Body with "role": "OWNER" is rejected', (await call('PATCH', `/api/orgs/${acme}`, { token: viewer.token, body: { name: 'X', role: 'OWNER' } })).status, 400);

// 4. Refresh-token rotation and reuse detection.
const member = await login('member@acme.example.com');
const rotated = await refresh(member.refresh);
check('Refresh rotates the token', rotated.status, 200);
const reused = await refresh(member.refresh);
check('Re-using the old refresh token is detected', reused.status, 401, 'The whole session (token family) is now revoked.');
check('...and the session it belonged to is dead', (await call('GET', '/api/users/me', { token: rotated.json.accessToken })).status, 401);

// 5. Logout revokes the access token immediately (sid deny-list).
const admin = await login('admin@acme.example.com');
await call('DELETE', '/api/sessions/current', { token: admin.token });
check('An access token stops working right after logout', (await call('GET', '/api/users/me', { token: admin.token })).status, 401);

// 6. API keys: scopes narrow what the key can do.
const owner = await login('owner@acme.example.com');
const created = await call('POST', `/api/orgs/${acme}/api-keys`, { token: owner.token, body: { name: 'demo (read only)', scopes: ['project:read', 'task:read'] } });
check('Owner creates a read-only API key (sudo mode: fresh login)', created.status, 201, `Shown once: ${created.json?.key?.slice(0, 20)}_… (prefix only)`);
const tasks = (await call('GET', `/api/orgs/${acme}/projects/${projects[0].id}/tasks`, { apiKey: created.json.key })).json?.content ?? [];
check('Key with task:read can list tasks', tasks.length > 0 ? 200 : 0, 200);
check('Key with task:read cannot delete a task', (await call('DELETE', `/api/orgs/${acme}/tasks/${tasks[0]?.id}`, { apiKey: created.json.key })).status, 403);
check('Key cannot reach account endpoints', (await call('GET', '/api/users/me', { apiKey: created.json.key })).status, 403);
await call('DELETE', `/api/orgs/${acme}/api-keys/${created.json.apiKey.id}`, { token: owner.token });
check('A revoked key is rejected at once', (await call('GET', `/api/orgs/${acme}`, { apiKey: created.json.key })).status, 401);

// 7. Impersonation: audited, time-boxed, and closed to security settings.
const superAdmin = await login('superadmin@teamboard.example.com');
const target = (await call('GET', '/api/admin/users?email=viewer%40acme', { token: superAdmin.token })).json.content[0];
const impersonation = await call('POST', `/api/admin/users/${target.id}/impersonation`, { token: superAdmin.token, body: { reason: 'Demo: support ticket #1' } });
check('Super-admin starts impersonating the viewer (reason + sudo)', impersonation.status, 201);
const asViewer = impersonation.json.accessToken;
check('Impersonation token works like the viewer', (await call('GET', `/api/orgs/${acme}/projects`, { token: asViewer })).status, 200);
check('...but security settings are closed', (await call('GET', '/api/sessions', { token: asViewer })).status, 403);
check('Viewer cannot use the admin API', (await call('GET', '/api/admin/users', { token: viewer.token })).status, 403);
await call('DELETE', '/api/impersonation/current', { token: asViewer });
check('Ended impersonation token is rejected', (await call('GET', '/api/users/me', { token: asViewer })).status, 401);

// 8. Everything above is in the audit log.
const audit = (await call('GET', `/api/orgs/${acme}/audit-log?size=100`, { token: owner.token })).json.content;
const actions = [...new Set(audit.map((entry) => entry.action))];
check('Org audit log recorded the API key lifecycle', actions.includes('API_KEY_CREATED') && actions.includes('API_KEY_REVOKED') ? 'yes' : 'no', 'yes', `Actions so far: ${actions.join(', ')}`);

console.log(`\n${failures === 0 ? 'All checks passed.' : `${failures} check(s) failed.`}`);
process.exit(failures === 0 ? 0 : 1);
