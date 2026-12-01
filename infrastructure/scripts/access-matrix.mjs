// Rebuilds docs/access-matrix-ru.md from the controllers. "--check" fails when the file is out of date.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../../', import.meta.url));
const rows = [];
for (const file of fs.readdirSync(path.join(root, 'backend/src/main/java'), { recursive: true }).map(String).filter((f) => f.endsWith('Controller.java'))) {
  const text = fs.readFileSync(path.join(root, 'backend/src/main/java', file), 'utf8');
  const head = text.slice(0, text.search(/public class/));
  const base = head.match(/@RequestMapping\("([^"]+)"\)/)?.[1] ?? '';
  const fallback = head.match(/@PreAuthorize\("(.+?)"\)\s/)?.[1];
  for (const m of text.matchAll(/@(Get|Post|Put|Patch|Delete)Mapping(?:\(([^)]*)\))?([\s\S]*?)public /g)) {
    const rule = m[3].match(/@PreAuthorize\("(.+?)"\)\s/)?.[1] ?? fallback ?? 'НЕТ ПРАВИЛА';
    rows.push('| ' + m[1].toUpperCase() + ' | `' + base + (m[2]?.match(/"([^"]*)"/)?.[1] ?? '') + '` | `' + rule + '` |');
  }
}
rows.sort();
const target = path.join(root, 'docs/access-matrix-ru.md');
const body = '# Правила доступа HTTP API\n\nФайл создаёт infrastructure/scripts/access-matrix.mjs из кода, вручную его не правят. Владелец записи, отдел и секрет анонимного обращения дополнительно проверяются в приложении, см. docs/security.md.\n\n| HTTP | Маршрут | Правило |\n|---|---|---|\n' + rows.join('\n') + '\n';
if (process.argv.includes('--check')) {
  if (fs.readFileSync(target, 'utf8').replace(/\r\n/g, '\n') !== body) { console.error('docs/access-matrix-ru.md is out of date'); process.exit(1); }
} else fs.writeFileSync(target, body);
console.log(rows.length + ' endpoints');
