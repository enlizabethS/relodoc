#!/usr/bin/env node
import { randomBytes } from 'node:crypto';
import { readFile, writeFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const repositoryRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const examplePath = resolve(repositoryRoot, '.env.example');
const targetPath = resolve(repositoryRoot, '.env');
const secretNames = [
  'POSTGRES_PASSWORD',
  'DB_MIGRATION_PASSWORD',
  'DB_APP_PASSWORD',
  'JWT_SECRET_BASE64',
];

async function main() {
  let content = await readFile(examplePath, 'utf8');

  for (const name of secretNames) {
    const pattern = new RegExp(`^${name}=$`, 'gm');
    const occurrences = [...content.matchAll(pattern)];
    if (occurrences.length !== 1) {
      throw new Error(`Expected exactly one empty ${name} assignment in .env.example.`);
    }
    const secret = name === 'JWT_SECRET_BASE64'
      ? randomBytes(64).toString('base64')
      : randomBytes(36).toString('base64url');
    content = content.replace(pattern, () => `${name}=${secret}`);
  }

  try {
    await writeFile(targetPath, content, { encoding: 'utf8', mode: 0o600, flag: 'wx' });
  } catch (error) {
    if (error && typeof error === 'object' && 'code' in error && error.code === 'EEXIST') {
      throw new Error('.env already exists. It was preserved; edit it directly if required.');
    }
    throw error;
  }

  process.stdout.write('Created .env with independent random secrets. Existing files were not overwritten.\n');
}

main().catch((error) => {
  process.stderr.write(`${error instanceof Error ? error.message : 'Environment initialization failed.'}\n`);
  process.exitCode = 1;
});
