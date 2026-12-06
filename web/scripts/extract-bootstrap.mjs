// Extrait de Bootstrap 5.3.0 (la version chargée par le legacy) le reboot et les seules classes utilisées
// par les vues JSF (§7.6), avec les variables --bs-* de :root remplacées par leurs valeurs.
// Usage : node scripts/extract-bootstrap.mjs <chemin vers bootstrap-5.3.0/dist/css/bootstrap.css>
// Les fichiers produits (src/styles/reboot.css et utilities.css) sont versionnés ; ce script sert à
// les régénérer ou à les auditer, il n'est pas lancé au build.
import { readFileSync, writeFileSync } from 'node:fs';

const source = readFileSync(process.argv[2], 'utf8')
  .replace(/\r\n/g, '\n')
  .replace(/\/\*#.*?\*\//g, '')
  .replace(/^@charset[^;]*;/, '');

/** Découpe une feuille en blocs de premier niveau : { prelude, body } (body brut, @media inclus). */
function blocks(css) {
  const out = [];
  let i = 0;
  while (i < css.length) {
    const open = css.indexOf('{', i);
    if (open < 0) break;
    let depth = 1;
    let j = open + 1;
    while (depth > 0 && j < css.length) {
      if (css[j] === '{') depth++;
      else if (css[j] === '}') depth--;
      j++;
    }
    out.push({
      prelude: css
        .slice(i, open)
        .replace(/\/\*[\s\S]*?\*\//g, '')
        .trim(),
      body: css.slice(open + 1, j - 1),
    });
    i = j;
  }
  return out;
}

const all = blocks(source);

// Variables de :root (thème clair uniquement : le legacy ne pose pas data-bs-theme).
const vars = new Map();
const rootBlock = all.find((b) => b.prelude.startsWith(':root'));
for (const m of rootBlock.body.matchAll(/(--bs-[\w-]+):\s*([^;]+);/g)) vars.set(m[1], m[2].trim());

function resolve(value, depth = 0) {
  if (depth > 10) return value;
  return value.replace(
    /var\((--bs-[\w-]+)(?:,\s*([^()]*(?:\([^()]*\))?[^()]*))?\)/g,
    (whole, name, fallback) => {
      if (vars.has(name)) return resolve(vars.get(name), depth + 1);
      return whole.replace(fallback ?? '', fallback ? resolve(fallback, depth + 1) : '');
    },
  );
}

function format(prelude, body, indent = '') {
  const decls = body
    .split(';')
    .map((d) => d.trim())
    .filter(Boolean)
    .map((d) => `${indent}  ${resolve(d)};`);
  return `${indent}${prelude} {\n${decls.join('\n')}\n${indent}}`;
}

// Reboot et typographie : tout ce qui suit :root jusqu'à .lead (exclu), comme dans bootstrap.css.
const start = all.findIndex((b) => b.prelude === '*,\n*::before,\n*::after');
const end = all.findIndex((b) => b.prelude === '.lead');
const reboot = [];
for (const b of all.slice(start, end)) {
  if (b.prelude.startsWith('@media')) {
    const inner = blocks(b.body).map((r) => format(r.prelude, r.body, '  '));
    reboot.push(`${b.prelude} {\n${inner.join('\n')}\n}`);
  } else if (!b.prelude.startsWith('[data-bs-theme')) {
    reboot.push(format(b.prelude.replace(/\n/g, ' '), b.body));
  }
}

// Classes utilisées par le legacy (relevé des vues JSF et des scripts, §7.6).
const wanted = new Set([
  '.row',
  '.row > *',
  '.col-4',
  '.col-md-4',
  '.col-md-5',
  '.col-md-6',
  '.col-md-7',
  '.col-lg-5',
  '.col-lg-7',
  '.g-0',
  '.g-2',
  '.g-3',
  '.d-flex',
  '.d-none',
  '.flex-column',
  '.align-items-center',
  '.justify-content-between',
  '.gap-2',
  '.gap-4',
  '.h-100',
  '.w-100',
  '.m-0',
  '.mb-1',
  '.mb-2',
  '.mb-3',
  '.mb-4',
  '.mt-2',
  '.mt-3',
  '.mt-4',
  '.ms-1',
  '.ms-2',
  '.ms-3',
  '.me-2',
  '.p-3',
  '.p-4',
  '.px-4',
  '.text-center',
  '.text-secondary',
  '.text-primary',
  '.table-responsive',
  '.spinner-border',
  '.spinner-border-sm',
  '.btn-sm',
  '.badge',
  // Ajout du nouveau web : en-têtes de colonnes vides rendus lisibles par les lecteurs d'écran.
  '.visually-hidden',
  '.visually-hidden:not(caption)',
]);

function pick(list) {
  const out = [];
  for (const b of list) {
    if (b.prelude.startsWith('@keyframes spinner-border')) {
      out.push(`${b.prelude} {${b.body.replace(/\s+/g, ' ')}}`);
    } else if (b.prelude.startsWith('@media')) {
      const inner = pick(blocks(b.body));
      if (inner.length) out.push(`${b.prelude} {\n${inner.map((r) => r.replace(/^/gm, '  ')).join('\n')}\n}`);
    } else if (!b.prelude.startsWith('@')) {
      const selectors = b.prelude
        .split(',')
        .map((s) => s.replace(/\s+/g, ' ').trim())
        .filter((s) => wanted.has(s));
      if (selectors.length) out.push(format(selectors.join(',\n'), b.body));
    }
  }
  return out;
}
const utilities = pick(all.slice(end));

const header = (what) =>
  `/* ${what} extrait de Bootstrap v5.3.0 (MIT, https://getbootstrap.com), la version chargée par le legacy.\n` +
  ` * Généré par scripts/extract-bootstrap.mjs : variables --bs-* de :root remplacées par leurs valeurs.\n` +
  ` * Ne pas modifier à la main. */\n\n`;

writeFileSync('src/styles/reboot.css', header('Reboot et typographie') + reboot.join('\n\n') + '\n');
writeFileSync(
  'src/styles/utilities.css',
  header('Classes utilitaires utilisées par le legacy (§7.6)') + utilities.join('\n\n') + '\n',
);
console.log(`reboot: ${reboot.length} règles, utilities: ${utilities.length} règles`);
