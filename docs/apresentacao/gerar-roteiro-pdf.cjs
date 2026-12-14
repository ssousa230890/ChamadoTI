'use strict';
const fs = require('node:fs');
const path = require('node:path');
const { chromium } = require('../../.tools/browser/node_modules/playwright');
const escape = text => text.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
const inline = text => escape(text).replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>').replace(/`(.*?)`/g, '<code>$1</code>');

(async () => {
  const source = fs.readFileSync(path.join(__dirname, 'ROTEIRO_5_MINUTOS.md'), 'utf8').replace(/^\uFEFF/, '');
  const sections = source.split(/^## /m).slice(1);
  const pages = sections.map(section => {
    const [title, ...lines] = section.trim().split(/\r?\n/);
    const paragraphs = lines.join('\n').trim().split(/\n\s*\n/).map(block => {
      if (block.startsWith('- ')) return '<ul>' + block.split('\n').map(item => '<li>' + inline(item.replace(/^- /, '')) + '</li>').join('') + '</ul>';
      return '<p' + (block.startsWith('**') ? ' class="cue"' : '') + '>' + inline(block) + '</p>';
    }).join('');
    return '<section><div class="brand">CHAMADOTI · ROTEIRO DE APOIO · 5 MINUTOS</div><h1>' + inline(title) + '</h1>' + paragraphs + '</section>';
  }).join('');
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  try {
    const page = await browser.newPage();
    await page.setContent(`<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><title>ChamadoTI — Roteiro de apresentação</title><style>
      @page { size: 130mm 210mm; margin: 12mm; }
      * { box-sizing: border-box; }
      body { margin: 0; color: #0f172a; background: white; font: 14pt/1.5 'Segoe UI', Arial, sans-serif; }
      section { break-before: page; } section:first-child { break-before: auto; }
      .brand { font-size: 8pt; color: #475569; letter-spacing: .5px; }
      h1 { font-size: 20pt; line-height: 1.2; margin: 12pt 0 18pt; color: #1d4ed8; }
      p { margin: 0 0 14pt; orphans: 3; widows: 3; }
      .cue { font-size: 11pt; background: #f1f5f9; border-left: 3px solid #2563eb; padding: 10pt; break-inside: avoid; }
      ul { padding-left: 17pt; margin: 0; } li { margin-bottom: 13pt; break-inside: avoid; }
      code { font-size: .87em; overflow-wrap: anywhere; } p:last-child { overflow-wrap: anywhere; }
    </style></head><body>${pages}</body></html>`);
    await page.evaluate(() => document.fonts.ready);
    const output = path.join(__dirname, 'ChamadoTI_Roteiro_5_Minutos.pdf');
    await page.pdf({ path: output, printBackground: true, preferCSSPageSize: true, tagged: true });
    console.log('PDF gerado: ' + output);
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
