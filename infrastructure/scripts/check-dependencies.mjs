// Looks up every pinned Maven and npm production package in OSV. Exits with 1 on HIGH or CRITICAL.
import fs from 'node:fs';

const root = new URL('../../', import.meta.url);
const packages = fs.readFileSync(new URL('backend/gradle.lockfile', root), 'utf8').split(/\r?\n/)
  .filter((l) => /^[\w.-]+:[\w.-]+:[\w.-]+=/.test(l) && /(^|[=,])productionRuntimeClasspath/.test(l))
  .map((l) => l.split('=')[0].split(':')).map(([g, n, version]) => ({ package: { ecosystem: 'Maven', name: g + ':' + n }, version }));
const lock = JSON.parse(fs.readFileSync(new URL('frontend/package-lock.json', root), 'utf8'));
for (const [path, item] of Object.entries(lock.packages)) {
  if (path && !item.dev) packages.push({ package: { ecosystem: 'npm', name: path.split('node_modules/').pop() }, version: item.version });
}
const answer = await (await fetch('https://api.osv.dev/v1/querybatch', { method: 'POST', body: JSON.stringify({ queries: packages }) })).json();
let bad = 0;
for (const [i, result] of answer.results.entries()) {
  for (const { id } of result.vulns ?? []) {
    const details = await (await fetch('https://api.osv.dev/v1/vulns/' + id)).json();
    const severity = details.database_specific?.severity ?? 'UNKNOWN';
    if (['HIGH', 'CRITICAL'].includes(severity)) bad++;
    console.log(packages[i].package.name, packages[i].version, id, severity);
  }
}
console.log(packages.length + ' packages checked, ' + bad + ' HIGH or CRITICAL');
process.exit(bad ? 1 : 0);
