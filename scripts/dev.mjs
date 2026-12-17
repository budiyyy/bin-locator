#!/usr/bin/env node
// Skrip pengembangan lintas platform (docs/tech.md §6.1). Dipanggil oleh `npm run dev*` lewat concurrently.
//
//   node scripts/dev.mjs backend   → go run ./cmd/server di backend/
//   node scripts/dev.mjs android   → tunggu /health, gradlew installDebug, buka aplikasi, tampilkan logcat
//
// .env di root (opsional) dimuat lebih dulu; nilainya diwariskan ke proses anak.

import { spawn } from 'node:child_process';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const isWin = process.platform === 'win32';

if (existsSync(join(root, '.env'))) process.loadEnvFile(join(root, '.env'));

const port = process.env.PORT || '3000';
const healthUrl = `http://localhost:${port}/api/v1/health`;
const appId = process.env.ANDROID_APP_ID || 'id.binlocator';

function fail(msg) {
  console.error(`✖ ${msg}`);
  process.exit(1);
}

function run(cmd, args, opts = {}) {
  return new Promise((resolve, reject) => {
    const child = spawn(cmd, args, { stdio: 'inherit', shell: isWin && cmd.endsWith('.bat'), ...opts });
    child.on('error', reject);
    child.on('exit', (code) => (code === 0 ? resolve() : reject(new Error(`${cmd} ${args.join(' ')} keluar dengan kode ${code}`))));
  });
}

function capture(cmd, args) {
  return new Promise((resolve) => {
    let out = '';
    const child = spawn(cmd, args, { stdio: ['ignore', 'pipe', 'ignore'] });
    child.stdout.on('data', (d) => (out += d));
    child.on('error', () => resolve(''));
    child.on('exit', () => resolve(out.trim()));
  });
}

async function waitForBackend(timeoutMs = 120_000) {
  const start = Date.now();
  process.stdout.write(`Menunggu backend di ${healthUrl} `);
  while (Date.now() - start < timeoutMs) {
    try {
      const res = await fetch(healthUrl);
      if (res.ok) {
        console.log('✔');
        return;
      }
    } catch {
      /* belum siap */
    }
    process.stdout.write('.');
    await new Promise((r) => setTimeout(r, 1000));
  }
  fail(`Backend tidak merespons dalam ${timeoutMs / 1000} detik.`);
}

function findAdb() {
  const exe = isWin ? 'adb.exe' : 'adb';
  for (const sdk of [process.env.ANDROID_HOME, process.env.ANDROID_SDK_ROOT]) {
    if (sdk && existsSync(join(sdk, 'platform-tools', exe))) return join(sdk, 'platform-tools', exe);
  }
  return 'adb'; // cari di PATH
}

async function backend() {
  const dir = join(root, 'backend');
  if (!existsSync(join(dir, 'go.mod'))) fail('backend/go.mod tidak ditemukan.');
  await run('go', ['run', './cmd/server'], { cwd: dir });
}

async function android() {
  const dir = join(root, 'mobile');
  const gradlew = join(dir, isWin ? 'gradlew.bat' : 'gradlew');
  if (!existsSync(gradlew)) {
    fail('mobile/gradlew belum ada. Buat project Android 3 modul dulu (docs/tech.md §4.2).');
  }

  const adb = findAdb();
  const devices = (await capture(adb, ['devices']))
    .split('\n')
    .slice(1)
    .filter((l) => /\tdevice$/.test(l.trim()));
  if (devices.length === 0) {
    fail('Tidak ada emulator/HP yang terhubung (adb devices). Jalankan emulator dulu.');
  }

  await waitForBackend();
  await run(gradlew, ['installDebug'], { cwd: dir });
  await run(adb, ['shell', 'monkey', '-p', appId, '-c', 'android.intent.category.LAUNCHER', '1'], {
    stdio: ['ignore', 'ignore', 'inherit'],
  });

  const pid = await capture(adb, ['shell', 'pidof', '-s', appId]);
  console.log(`✔ Aplikasi ${appId} dibuka. Menampilkan logcat (Ctrl+C untuk berhenti)…`);
  await run(adb, pid ? ['logcat', '--pid', pid] : ['logcat', '-s', 'AndroidRuntime:E', `${appId}:V`]);
}

const tasks = { backend, android };
const name = process.argv[2];
if (!tasks[name]) fail(`Pemakaian: node scripts/dev.mjs <${Object.keys(tasks).join('|')}>`);
tasks[name]().catch((e) => fail(e.message));
