// Genera el manual en PDF: manual.md + manual.json + shots/ → <salida> en esta misma carpeta.
// Uso (desde manual/): npm install   y luego   node build-pdf.mjs
// Necesita Microsoft Edge instalado (lo usa para imprimir el PDF).
//
// manual.md: «#» capítulo (empieza página), «##»/«###» secciones, listas, tablas,
//            ![Pie de figura.](shots/x.jpg) y avisos con > [!NOTE] / [!TIP] / [!IMPORTANT] / [!WARNING].
import { readFileSync, writeFileSync, rmSync, existsSync } from 'node:fs';
import { fileURLToPath, pathToFileURL } from 'node:url';
import path from 'node:path';
import { chromium } from 'playwright-core';
import { marked } from 'marked';

const AQUI = path.dirname(fileURLToPath(import.meta.url));
const NARANJA = '#FF8A1F'; // el color de la app
const TINTA = '#1f2328';
const GRIS = '#5b636e';

const AVISOS = {
  NOTE: ['Nota', '#0969da', '#e8f2ff'],
  TIP: ['Consejo', '#1a7f37', '#e6f7ea'],
  IMPORTANT: ['Importante', '#b45309', '#fff3e0'],
  WARNING: ['Atención', '#b42318', '#fdecea'],
};

const slug = t => t.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
const esc = t => String(t).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

/** Ancho y alto de un PNG o un JPEG, leyendo solo la cabecera. */
function medidas(buf) {
  if (buf.readUInt32BE(0) === 0x89504e47) return { w: buf.readUInt32BE(16), h: buf.readUInt32BE(20) };
  let i = 2;
  while (i < buf.length) {
    const marca = buf[i + 1];
    const largo = buf.readUInt16BE(i + 2);
    if (marca >= 0xc0 && marca <= 0xcf && ![0xc4, 0xc8, 0xcc].includes(marca)) {
      return { h: buf.readUInt16BE(i + 5), w: buf.readUInt16BE(i + 7) };
    }
    i += 2 + largo;
  }
  return { w: 1, h: 1 };
}

function html(meta) {
  const md = readFileSync(path.join(AQUI, 'manual.md'), 'utf8');
  const faltan = [];
  const indice = [];
  let figuras = 0;

  const r = new marked.Renderer();
  r.heading = function ({ tokens, depth, text }) {
    const h = this.parser.parseInline(tokens);
    const id = slug(text);
    if (depth <= 2) indice.push({ depth, h, id });
    return `<h${depth} id="${id}">${h}</h${depth}>\n`;
  };
  r.image = ({ href, text }) => {
    const ruta = path.join(AQUI, href);
    if (!existsSync(ruta)) { faltan.push(href); return `<div class="falta">Falta la captura ${esc(href)}</div>`; }
    figuras++;
    const { w, h } = medidas(readFileSync(ruta));
    const clase = h > w * 1.3 ? 'movil' : h > w ? 'movil corta' : '';
    return `<figure class="${clase}"><img src="${pathToFileURL(ruta).href}"><figcaption>Figura ${figuras}. ${esc(text)}</figcaption></figure>`;
  };
  r.blockquote = function ({ tokens }) {
    const cuerpo = this.parser.parse(tokens);
    const m = cuerpo.match(/^<p>\[!(NOTE|TIP|IMPORTANT|WARNING)\]\s*/);
    if (!m) return `<blockquote>${cuerpo}</blockquote>`;
    const [titulo, color, fondo] = AVISOS[m[1]];
    return `<div class="aviso" style="border-color:${color};background:${fondo}"><div class="aviso-t" style="color:${color}">${titulo}</div>${cuerpo.replace(m[0], '<p>')}</div>`;
  };
  // Una figura sola en su párrafo no va dentro de <p>.
  r.paragraph = function ({ tokens }) {
    const h = this.parser.parseInline(tokens);
    return /^<(figure|div class="falta")/.test(h) ? h + '\n' : `<p>${h}</p>\n`;
  };

  // Dos capturas de móvil seguidas, una al lado de la otra: si no, cada una se come media página.
  const figMovil = '<figure class="movil[^"]*">(?:(?!</figure>)[\\s\\S])*</figure>';
  const cuerpo = marked.parse(md, { renderer: r })
    .replace(new RegExp(`(${figMovil})\\s*(${figMovil})`, 'g'), '<div class="pareja">$1$2</div>');
  const toc = indice.map(e => `<li class="n${e.depth}"><a href="#${e.id}">${e.h}</a></li>`).join('');
  const fecha = new Date().toLocaleDateString('es-ES', { day: 'numeric', month: 'long', year: 'numeric' });
  const icono = pathToFileURL(path.join(AQUI, 'icono.svg')).href;

  const pagina = `<!doctype html><html lang="es"><head><meta charset="utf-8"><title>${esc(meta.titulo)}</title><style>
@page { size: A4; margin: 22mm 17mm 18mm; }
body { font-family: 'Segoe UI', Arial, sans-serif; font-size: 10.5pt; color: ${TINTA}; line-height: 1.5; margin: 0; }
.portada { height: 250mm; display: flex; flex-direction: column; justify-content: space-between; break-after: page; }
.portada .marca { display: flex; align-items: center; gap: 5mm; margin-top: 8mm; }
.portada .marca img { width: 22mm; height: 22mm; border-radius: 5mm; border: 0; }
.portada .marca span { font-size: 22pt; font-weight: 700; letter-spacing: .02em; }
.portada .franja { height: 3mm; width: 40mm; background: ${NARANJA}; border-radius: 2mm; margin-bottom: 6mm; }
.portada h1 { font-size: 30pt; line-height: 1.15; margin: 0 0 4mm; color: ${TINTA}; break-before: auto; }
.portada .sub { font-size: 14pt; color: ${GRIS}; }
.portada table { width: auto; font-size: 9.5pt; color: ${GRIS}; }
.portada td { border: 0; padding: 1mm 6mm 1mm 0; }
.indice { break-after: page; } .indice h2 { border: 0; margin-top: 0; }
.indice ul { list-style: none; padding: 0; } .indice li.n1 { font-weight: 600; margin-top: 3mm; } .indice li.n2 { margin-left: 6mm; }
.indice a { color: inherit; text-decoration: none; }
h1 { font-size: 20pt; color: ${TINTA}; margin: 0 0 5mm; padding-left: 4mm; border-left: 2.5mm solid ${NARANJA}; break-before: page; }
h2 { font-size: 13.5pt; margin-top: 7mm; padding-bottom: 1mm; border-bottom: 1px solid #d0d7de; break-after: avoid; }
h3 { font-size: 11.5pt; margin-top: 5mm; break-after: avoid; }
p, li { orphans: 3; widows: 3; } li { margin: 1mm 0; }
table { border-collapse: collapse; width: 100%; margin: 3mm 0; font-size: 9.5pt; }
th, td { border: 1px solid #d0d7de; padding: 3px 6px; vertical-align: top; text-align: left; } th { background: #f3f4f6; }
tr { break-inside: avoid; }
figure { margin: 4mm 0; break-inside: avoid; } img { width: 100%; border: 1px solid #d0d7de; }
figure.movil { text-align: center; } figure.movil img { width: 52mm; border-radius: 3mm; }
figure.movil figcaption { text-align: center; }
.pareja { display: flex; justify-content: center; align-items: flex-start; gap: 10mm; break-inside: avoid; }
.pareja figure { width: 60mm; margin: 3mm 0; }
figcaption { font-size: 9pt; color: ${GRIS}; font-style: italic; margin-top: 1mm; }
.aviso { border-left: 4px solid; border-radius: 4px; padding: 2mm 4mm; margin: 4mm 0; break-inside: avoid; }
.aviso-t { font-weight: 700; font-size: 9.5pt; } .aviso p { margin: 1mm 0; }
.falta { border: 2px dashed #b42318; color: #b42318; padding: 8mm; text-align: center; margin: 4mm 0; }
code { font-family: Consolas, monospace; font-size: 9.5pt; background: #f3f4f6; padding: 0 3px; border-radius: 3px; }
</style></head><body>
<section class="portada">
  <div class="marca"><img src="${icono}"><span>RumboCAST</span></div>
  <div>
    <div class="franja"></div>
    <h1>${esc(meta.titulo)}</h1>
    <div class="sub">${esc(meta.subtitulo)}</div>
  </div>
  <table>
    <tr><td>Versión de la app</td><td>${esc(meta.version)}</td></tr>
    <tr><td>Capturas</td><td>${esc(meta.capturas)}</td></tr>
    <tr><td>Fecha</td><td>${fecha}</td></tr>
  </table>
</section>
<section class="indice"><h2>Contenido</h2><ul>${toc}</ul></section>
${cuerpo}
</body></html>`;
  return { pagina, faltan, figuras };
}

const meta = JSON.parse(readFileSync(path.join(AQUI, 'manual.json'), 'utf8'));
const { pagina, faltan, figuras } = html(meta);
const tmp = path.join(AQUI, '.manual.html');
writeFileSync(tmp, pagina, 'utf8');

const browser = await chromium.launch({ channel: 'msedge', headless: true });
try {
  const page = await browser.newPage();
  await page.goto(pathToFileURL(tmp).href, { waitUntil: 'load' });
  const salida = path.join(AQUI, meta.salida);
  const pie = 'font-family:Segoe UI,Arial;font-size:8pt;color:#5b636e';
  await page.pdf({
    path: salida, format: 'A4', printBackground: true, displayHeaderFooter: true,
    margin: { top: '22mm', bottom: '18mm', left: '17mm', right: '17mm' },
    headerTemplate: `<div style="width:100%;margin:0 17mm;display:flex;justify-content:space-between;${pie};border-bottom:1px solid #d0d7de;padding-bottom:2mm">
      <span style="font-weight:600;color:${NARANJA}">RumboCAST</span><span>${esc(meta.titulo)}</span></div>`,
    footerTemplate: `<div style="width:100%;margin:0 17mm;display:flex;justify-content:space-between;${pie}">
      <span>Versión ${esc(meta.version)}</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>`,
  });
  console.log('PDF:', salida, `(${figuras} figuras${faltan.length ? `, FALTAN ${faltan.length}: ${faltan.join(', ')}` : ''})`);
} finally {
  await browser.close();
  rmSync(tmp, { force: true });
}
