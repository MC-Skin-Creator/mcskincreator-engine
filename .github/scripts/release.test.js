// MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE)
'use strict';
// node --test .github/scripts/*.test.js

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.join(__dirname, '..', '..');

function inTemporaryFolder(work) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'release-'));
  try {
    return work(dir);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
}

// A repository tagged `from`, then the given commit messages; prints the next version.
function nextVersion(messages, from = 'v0.2.0', otherTags = []) {
  return inTemporaryFolder(dir => {
    const git = (...a) => execFileSync('git', a, { cwd: dir, stdio: 'pipe' });
    git('init', '-q');
    git('config', 'user.name', 'test');
    git('config', 'user.email', 'test@example.com');
    git('config', 'commit.gpgsign', 'false');
    git('commit', '-q', '--allow-empty', '-m', 'feat!: everything already published');
    for (const tag of [from, ...otherTags].filter(Boolean)) git('tag', tag);
    for (const message of messages) git('commit', '-q', '--allow-empty', '-m', message);
    return execFileSync('bash', [path.join(__dirname, 'next-version.sh')], { cwd: dir, stdio: 'pipe' })
      .toString().trim();
  });
}

test('a feature is a minor, a fix or a faster engine a patch', () => {
  assert.strictEqual(nextVersion(['feat: draw skins at random']), '0.3.0');
  assert.strictEqual(nextVersion(['feat(random): lend the capes']), '0.3.0');
  assert.strictEqual(nextVersion(['fix: keep the order of the colours']), '0.2.1');
  assert.strictEqual(nextVersion(['perf(engine): decode a zone map once']), '0.2.1');
});

test('the most important commit decides, wherever it is', () => {
  assert.strictEqual(nextVersion(['fix: one', 'feat: two', 'docs: three']), '0.3.0');
});

test('a break is a minor below 1.0.0 and a major above', () => {
  assert.strictEqual(nextVersion(['refactor!: rename PresetSource']), '0.3.0');
  assert.strictEqual(nextVersion(['feat(api)!: rename PresetSource'], 'v1.4.2'), '2.0.0');
  assert.strictEqual(nextVersion(['feat: rename\n\nBREAKING CHANGE: PresetSource is gone'], 'v1.4.2'), '2.0.0');
});

test('what changes nothing for a consumer releases nothing', () => {
  assert.strictEqual(nextVersion([]), '');
  assert.strictEqual(nextVersion([
    'docs: feat: is a type', 'chore: release v0.2.0', 'ci: publish on a merge', 'test: add a vector',
    'refactor: split Wardrobe', 'build: raise JUnit', 'Merge pull request #15 from MC-Skin-Creator/develop'
  ]), '');
});

test('the last tag is the highest version, not the last in the alphabet', () => {
  assert.strictEqual(nextVersion(['fix: one'], 'v0.10.0', ['v0.9.0', 'v0.11.0-rc.1']), '0.10.1');
});

test('without a tag there is no number to hand out', () => {
  assert.throws(() => nextVersion(['feat: one'], null), /shallow checkout/);
});

// The repository's own pom and README, given `version`.
function versioned(version, edit = text => text) {
  return inTemporaryFolder(dir => {
    for (const file of ['pom.xml', 'README.md']) {
      fs.writeFileSync(path.join(dir, file), edit(fs.readFileSync(path.join(ROOT, file), 'utf8')));
    }
    execFileSync('bash', [path.join(__dirname, 'set-version.sh'), version], { cwd: dir, stdio: 'pipe' });
    return ['pom.xml', 'README.md'].map(file => fs.readFileSync(path.join(dir, file), 'utf8'));
  });
}

test('the version is written in the pom and in every snippet of the README, and nowhere else', () => {
  const [pom, readme] = versioned('7.8.9');
  assert.match(pom, /<artifactId>mcsc-engine<\/artifactId>\n  <version>7\.8\.9<\/version>/);
  assert.strictEqual(pom.split('7.8.9').length - 1, 1);
  assert.match(readme, /<artifactId>mcsc-engine<\/artifactId>\n  <version>7\.8\.9<\/version>/);
  assert.match(readme, /implementation 'fr\.clixmods\.mcsc:mcsc-engine:7\.8\.9'/);
  assert.match(readme, /include +'fr\.clixmods\.mcsc:mcsc-engine:7\.8\.9'/);
  assert.strictEqual(readme.split('7.8.9').length - 1, 3);
});

test('a pom it cannot write, or a number that is none, is refused', () => {
  assert.throws(() => versioned('7.8.9', text => text.replaceAll('<artifactId>mcsc-engine', '<artifactId>other')),
    /the pom does not say 7\.8\.9/);
  for (const wrong of ['', 'v1.0.0', '1.0', '1.0.0-SNAPSHOT', '1.0.0|e id']) {
    assert.throws(() => versioned(wrong), /not a version/);
  }
});
