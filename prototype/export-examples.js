#!/usr/bin/env node
'use strict';
/*
 * Exports the samples of prototype/index.html (SAMPLES) to examples/, so they can be opened in the IDE.
 *
 *   node prototype/export-examples.js                      export; keep files that were edited by hand
 *   node prototype/export-examples.js --overwrite <file>   also overwrite these files (repeat for several)
 *
 * A file is written if it is missing, or if it equals the sample in the working tree or in any committed version of
 * prototype/index.html (then it is only outdated). A file that matches no version was edited by hand: it is kept and
 * reported, so that the user can decide to copy the edit into the prototype or to overwrite it. Run from the
 * repository root. examples/ is not tracked by git; files there without a sample (e.g. showcase.php) are not touched.
 */
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

/** Sample name -> file in examples/. A new sample needs an entry here. */
const FILES = {
  'Main sample': 'php/main.php',
  'Overlaps: good code style': 'php/overlaps-good-style.php',
  'Overlaps: poor code style': 'php/overlaps-poor-style.php',
  'Blocks that always run': 'php/blocks-that-always-run.php',
  'Multi-line parameters and conditions': 'php/multi-line-parameters-and-conditions.php',
  'Loops': 'php/loops.php',
  'Switch and match': 'php/switch-and-match.php',
  'Missing tags (while typing)': 'php/missing-tags.php',
  'Ternaries': 'php/ternaries.php',
  'Twig: Drupal template': 'twig/drupal-template.html.twig',
  'Twig: other tags': 'twig/other-tags.html.twig',
  'Twig: missing tags': 'twig/missing-tags.html.twig',
  'Twig: ternaries': 'twig/ternaries.html.twig',
  'JavaScript: main sample': 'javascript/main.js',
  'JavaScript: nested classes': 'javascript/nested-classes.js',
  'JavaScript: TypeScript': 'javascript/main.ts',
  'JavaScript: loops': 'javascript/loops.js',
  'JavaScript: nested closures': 'javascript/nested-closures.js',
  'JavaScript: ternaries': 'javascript/ternaries.js',
  'One line': 'php/one-line.php',
  'Twig: one line': 'twig/one-line.html.twig',
  'JavaScript: one line': 'javascript/one-line.js',
};

const PROTOTYPE = 'prototype/index.html';

/** The SAMPLES object of a version of the prototype's HTML, or null if it can't be read. */
function samplesOf(html) {
  const js = html.slice(html.indexOf('<script>') + 8, html.lastIndexOf('</script>'));
  const a = js.indexOf('const SAMPLE = `');
  const b = js.indexOf('\nconst isTwig');
  if (a < 0 || b < 0) {
    return null;
  }
  try {
    return new Function(js.slice(a, b) + '\nreturn SAMPLES;')();
  } catch (e) {
    return null;
  }
}

const overwrite = new Set();
const args = process.argv.slice(2);
for (let i = 0; i < args.length; i++) {
  if (args[i] === '--overwrite' && args[i + 1]) {
    overwrite.add(path.normalize(args[++i]));
  } else {
    console.error('Unknown argument: ' + args[i]);
    process.exit(2);
  }
}

const current = samplesOf(fs.readFileSync(PROTOTYPE, 'utf8'));
if (!current) {
  console.error('Could not read SAMPLES from ' + PROTOTYPE);
  process.exit(1);
}
const unmapped = Object.keys(current).filter(name => !(name in FILES));
if (unmapped.length) {
  console.error('Samples without a file in FILES (add them to ' + path.basename(__filename) + '): ' + unmapped.join(', '));
  process.exit(1);
}

// Earlier versions of each sample, loaded only when a file differs from the current one.
let history = null;
function knownVersions(name) {
  if (!history) {
    history = [];
    const commits = execFileSync('git', ['log', '--format=%H', '--', PROTOTYPE]).toString().trim().split('\n');
    for (const c of commits.filter(Boolean)) {
      const s = samplesOf(execFileSync('git', ['show', c + ':' + PROTOTYPE], { maxBuffer: 64 << 20 }).toString());
      if (s) {
        history.push(s);
      }
    }
  }
  return history.map(s => s[name]).filter(t => t !== undefined);
}

const kept = [];
let written = 0;
for (const [name, rel] of Object.entries(FILES)) {
  if (!(name in current)) {
    console.error('No sample "' + name + '" in ' + PROTOTYPE + ': remove it from FILES');
    process.exit(1);
  }
  const file = path.join('examples', rel);
  const text = current[name];
  const old = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : null;
  if (old === text) {
    continue;
  }
  if (old !== null && !overwrite.has(path.normalize(file)) && !knownVersions(name).includes(old)) {
    kept.push(file + '  (sample "' + name + '")');
    continue;
  }
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, text);
  console.log((old === null ? 'created ' : 'updated ') + file);
  written++;
}
console.log(written + ' file(s) written.');
if (kept.length) {
  console.log('Edited by hand, kept (copy the edit into the prototype, or rerun with --overwrite <file>):');
  kept.forEach(k => console.log('  ' + k));
  process.exit(3);
}
