#!/usr/bin/env node
/* Draws the wallpaper and the glass panels cut from it, so the bike only has to show
   pictures: bending or blurring live would be slow on the SH-1. Run after changing the
   artwork here or a panel's place in web/style.css. Needs Playwright with Chromium. */
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const ROOT = path.join(__dirname, '..');

const WALL = `<defs><linearGradient id="sky" x1="0" y1="0" x2=".25" y2="1">
<stop offset="0" stop-color="#6db9f2"/><stop offset=".45" stop-color="#c2e4fa"/><stop offset=".8" stop-color="#ffd0a6"/></linearGradient>
<g id="wall"><rect width="1920" height="1080" fill="url(#sky)"/>
<path fill="#a5d8f5" d="M0 520C300 330 560 400 860 560S1500 660 1920 330V1080H0Z"/>
<path fill="#fff" opacity=".75" d="M0 520C300 330 560 400 860 560S1500 660 1920 330V352C1500 690 1160 712 850 590S300 372 0 562Z"/>
<path fill="#7fc2ec" d="M0 720C340 520 700 590 1020 720S1620 770 1920 560V1080H0Z"/>
<path fill="#fff" opacity=".14" d="M0 720C340 520 700 590 1020 720S1620 770 1920 560V576C1620 796 1310 850 1010 740S340 552 0 750Z"/>
<path fill="#5cabdf" d="M0 850C300 880 640 720 1000 830S1600 940 1920 760V1080H0Z"/>
<path fill="#4296d0" d="M0 970C420 860 760 900 1120 960S1700 1010 1920 920V1080H0Z"/></g></defs>`;

// Each panel's place on the 1920 x 1080 screen; keep in step with web/style.css.
const PANELS = { clock: [64, 116, 560, 300], ride: [64, 448, 560, 378], dock: [580, 864, 760, 184] };
const RADIUS = 64, RIM = 16;

const svg = (x, y, w, h, body) =>
  `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="${x} ${y} ${w} ${h}">${WALL}${body}</svg>`;
const scaled = (x, y, w, h, k) =>
  `<use href="#wall" transform="translate(${(x + w / 2) * (1 - k)} ${(y + h / 2) * (1 - k)}) scale(${k})"/>`;
// Glass bends what is behind it: squeezed at the rim, slightly magnified in the middle.
const panel = ([x, y, w, h]) => svg(x, y, w, h, scaled(x, y, w, h, 0.86) +
  `<clipPath id="in"><rect x="${x + RIM}" y="${y + RIM}" width="${w - 2 * RIM}" height="${h - 2 * RIM}" rx="${RADIUS - RIM}"/></clipPath>` +
  `<g clip-path="url(#in)">${scaled(x, y, w, h, 1.06)}</g>`);

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage();
  const save = async (source, file) => {
    const data = await page.evaluate(async s => {
      const img = new Image();
      img.src = 'data:image/svg+xml,' + encodeURIComponent(s);
      await img.decode();
      const c = document.createElement('canvas');
      c.width = img.width; c.height = img.height;
      c.getContext('2d').drawImage(img, 0, 0);
      return c.toDataURL('image/webp', 0.92);
    }, source);
    fs.writeFileSync(path.join(ROOT, file), Buffer.from(data.split(',')[1], 'base64'));
  };
  await save(svg(0, 0, 1920, 1080, '<use href="#wall"/>'), 'web/art/wallpaper.webp');
  for (const [name, box] of Object.entries(PANELS)) await save(panel(box), `web/art/${name}.webp`);
  await browser.close();
  fs.copyFileSync(path.join(ROOT, 'web/art/wallpaper.webp'), path.join(ROOT, 'res/drawable-nodpi/wallpaper.webp'));
})();
