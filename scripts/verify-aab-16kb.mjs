import { spawnSync } from 'node:child_process';

const bundle = process.argv[2];
if (!bundle) throw new Error('Usage: node scripts/verify-aab-16kb.mjs <app.aab>');
const listed = spawnSync('unzip', ['-Z1', bundle], { encoding: 'utf8' });
if (listed.status !== 0) throw new Error(listed.stderr || 'Could not list AAB entries');
const libraries = listed.stdout.split(/\r?\n/).filter((entry) => entry.endsWith('.so'));
if (!libraries.length) {
  console.log('AAB contains no native .so libraries; 16 KB ELF check is not applicable.');
  process.exit(0);
}
const page = 16 * 1024;
let failures = 0;
for (const library of libraries) {
  const extracted = spawnSync('unzip', ['-p', bundle, library], { encoding: 'buffer', maxBuffer: 128 * 1024 * 1024 });
  if (extracted.status !== 0) throw new Error(`Could not read ${library}`);
  const data = extracted.stdout;
  if (data.length < 64 || data[0] !== 0x7f || data.toString('ascii', 1, 4) !== 'ELF' || data[5] !== 1) {
    console.error(`FAIL ${library}: invalid or unsupported ELF header`);
    failures++;
    continue;
  }
  const is64 = data[4] === 2;
  const phoff = Number(is64 ? data.readBigUInt64LE(32) : BigInt(data.readUInt32LE(28)));
  const phentsize = data.readUInt16LE(is64 ? 54 : 42);
  const phnum = data.readUInt16LE(is64 ? 56 : 44);
  let valid = true;
  for (let i = 0; i < phnum; i++) {
    const at = phoff + i * phentsize;
    if (at + phentsize > data.length) { valid = false; break; }
    if (data.readUInt32LE(at) !== 1) continue; // PT_LOAD
    const offset = is64 ? Number(data.readBigUInt64LE(at + 8)) : data.readUInt32LE(at + 4);
    const vaddr = is64 ? Number(data.readBigUInt64LE(at + 16)) : data.readUInt32LE(at + 8);
    const align = is64 ? Number(data.readBigUInt64LE(at + 48)) : data.readUInt32LE(at + 28);
    if (align < page || (offset % page) !== (vaddr % page)) valid = false;
  }
  if (!valid) { console.error(`FAIL ${library}: PT_LOAD segments are not 16 KB aligned`); failures++; }
  else console.log(`PASS ${library}`);
}
if (failures) process.exitCode = 1;
