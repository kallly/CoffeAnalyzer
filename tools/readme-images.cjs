#!/usr/bin/env node
// Refait docs/images/ (visuels du README) à partir de docs/captures. Lancer tools/captures.sh avant. Demande Playwright.
const { chromium } = require('playwright'), fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..'), out = path.join(root, 'docs/images');
const data = (f, t) => `data:${t};base64,${fs.readFileSync(path.join(root, f)).toString('base64')}`;
const font = n => data(`android/app/src/main/res/font/${n}`, 'font/ttf');
const phone = (n, cls = '') => `<div class="phone ${cls}"><div><img src="${data(`docs/captures/${n}.png`, 'image/png')}"></div></div>`;
const css = `
@font-face{font-family:Titre;src:url(${font('bricolage_700.ttf')});font-weight:700}
@font-face{font-family:Texte;src:url(${font('figtree_400.ttf')});font-weight:600}
*{box-sizing:border-box;margin:0}body{background:transparent;font-family:Texte}
#v{width:1600px;border-radius:36px;overflow:hidden;position:relative;color:#2A1A12;background:linear-gradient(135deg,#F6F0E4,#EAD9C3)}
#v.nuit{background:linear-gradient(135deg,#3A2A20,#17100C);color:#F6EDE2}
h1{font:800 92px/1 Titre;letter-spacing:-3px}p{font:500 34px/1.4 Texte}
.phone{background:#1B1310;padding:11px;border-radius:52px;box-shadow:0 26px 60px rgba(50,25,10,.32);flex:none}
.nuit .phone{background:#5A473A;box-shadow:0 26px 60px rgba(0,0,0,.5)}
.phone>div{background:#17110E;border-radius:42px;overflow:hidden;height:100%}.phone img{width:100%;display:block}
.row{display:flex;justify-content:center;gap:56px;padding:60px 60px 0;height:850px}.row .phone{width:400px;height:910px}
.row figure{display:flex;flex-direction:column;align-items:center;gap:26px;flex:none}
figcaption{font:700 34px/1.1 Titre;text-align:center}
#v.hero{height:760px}.txt{position:absolute;left:80px;top:150px;width:700px}.txt p{margin-top:28px;max-width:600px}
.txt b{display:inline-block;margin-top:34px;background:#A8442A;color:#fff;font:700 28px Texte;padding:16px 28px;border-radius:18px}
.hero .phone{position:absolute;width:330px;height:752px}.hero .a{left:820px;top:130px;transform:rotate(-7deg)}.hero .c{left:1230px;top:130px;transform:rotate(7deg)}.hero .b{left:1025px;top:50px}`;
const row = (cls, ...l) => `<div id="v" class="${cls}"><div class="row">${l.map(([n, t]) => `<figure><figcaption>${t}</figcaption>${phone(n)}</figure>`).join('')}</div></div>`;
const pages = {
  banniere: `<div id="v" class="hero"><div class="txt"><h1>Coffee<br>Analyzer</h1><p>Note tes cafés. Comprends ce qui les rend bons. Refais le meilleur.</p><b>Android · gratuit · hors ligne</b></div>${phone('prep-chemex', 'a')}${phone('analyse-gout-nuit', 'c')}${phone('home', 'b')}</div>`,
  noter: row('', ['prep-chemex', 'Prépare'], ['pendant-expresso', 'Mesure'], ['fiche-cafe-habitude', 'Goûte et compare']),
  comprendre: row('nuit', ['analyse-gout-nuit', 'Vise un goût'], ['analyse-leviers-nuit', 'Trouve les leviers'], ['analyse-essayer-nuit', 'Essaie autre chose']),
  themes: row('', ['prep-chemex', 'Carnet'], ['prep-chemex-labo', 'Labo'], ['prep-chemex-nuit', 'Nuit']),
  serveur: row('nuit', ['serveur-recette-nuit', 'Une recette calculée'], ['serveur-courbes-nuit', 'Des courbes par réglage']),
};
(async () => {
  fs.mkdirSync(out, { recursive: true });
  const b = await chromium.launch(), p = await b.newPage({ viewport: { width: 1600, height: 900 } });
  for (const [n, html] of Object.entries(pages)) {
    await p.setContent(`<style>${css}</style>${html}`);
    await p.evaluate(() => document.fonts.ready);
    await p.locator('#v').screenshot({ path: path.join(out, `${n}.png`), omitBackground: true });
  }
  await b.close();
})();
