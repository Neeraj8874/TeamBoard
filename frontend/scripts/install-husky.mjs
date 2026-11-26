// Installs the git hooks (Husky) when the frontend lives in a git checkout. Skipped quietly in
// Docker builds and CI, where there is no .git directory or hooks are not wanted.
import { existsSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';

const repoRoot = resolve(import.meta.dirname ?? new URL('.', import.meta.url).pathname, '..', '..');
if (process.env.CI || !existsSync(resolve(repoRoot, '.git'))) {
  process.exit(0);
}
// Hooks live in frontend/.husky; git runs them for the whole repository (backend included).
execFileSync('npx', ['husky', 'frontend/.husky'], { cwd: repoRoot, stdio: 'inherit' });
