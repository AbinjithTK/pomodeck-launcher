// Generates a.html, b.html, c.html. Mockups only. Run: node gen.mjs
import { writeFileSync } from 'node:fs';
const G = {
  phone: 'M5 4h4l2 5-2.5 1.5a11 11 0 005 5L15 13l5 2v4a2 2 0 01-2 2A16 16 0 013 6a2 2 0 012-2z',
  msg: 'M4 5h16v11H9l-5 4z', cam: 'M3 8h4l2-3h6l2 3h4v11H3zM12 17a4 4 0 100-8 4 4 0 000 8z',
  music: 'M9 18V6l10-2v12M9 18a3 3 0 11-6 0 3 3 0 016 0zM19 16a3 3 0 11-6 0 3 3 0 016 0z',
  map: 'M12 21s7-6 7-11a7 7 0 10-14 0c0 5 7 11 7 11zM12 12a2 2 0 100-4 2 2 0 000 4z',
  mail: 'M3 6h18v12H3zM3 7l9 7 9-7', cal: 'M4 6h16v14H4zM4 10h16M8 3v4M16 3v4',
  note: 'M6 3h12v18H6zM9 8h6M9 12h6M9 16h3', clock: 'M12 21a9 9 0 100-18 9 9 0 000 18zM12 7v5l3 2',
  shop: 'M5 8h14l-1 12H6zM9 8V6a3 3 0 016 0v2', book: 'M5 4h10a3 3 0 013 3v13H8a3 3 0 01-3-3zM5 17a3 3 0 013-3h10',
  heart: 'M12 20s-8-5-8-11a4.5 4.5 0 018-2.5A4.5 4.5 0 0120 9c0 6-8 11-8 11z',
  gear: 'M12 15a3 3 0 100-6 3 3 0 000 6zM12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1',
  globe: 'M12 21a9 9 0 100-18 9 9 0 000 18zM3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18',
  cloud: 'M7 18a4 4 0 010-8 5 5 0 019.5 1A3.5 3.5 0 0116.5 18z',
  coin: 'M12 21a9 9 0 100-18 9 9 0 000 18zM14.5 9.5C14 8.5 13 8 12 8c-1.5 0-2.5.8-2.5 2s1 1.7 2.5 2 2.5.8 2.5 2-1 2-2.5 2c-1 0-2-.5-2.5-1.5M12 6v2M12 16v2',
  lang: 'M4 5h9M8.5 3v2M6 5c0 4 3 7 6 8M11 5c0 4-3 7-7 8M13 20l4-9 4 9M14.5 17h5',
  quote: 'M5 8h5v5a4 4 0 01-4 4M14 8h5v5a4 4 0 01-4 4', search: 'M11 17a6 6 0 100-12 6 6 0 000 12zM16 16l4 4',
  bell: 'M6 17V11a6 6 0 0112 0v6l2 2H4zM10 21h4', check: 'M5 12l5 5 9-10', back: 'M15 5l-7 7 7 7', x: 'M6 6l12 12M18 6L6 18',
  plus: 'M12 5v14M5 12h14', zone: 'M12 21a9 9 0 100-18 9 9 0 000 18zM3 12h18M12 3v18'
};
const g = (n, s = 28, c = 'currentColor', w = 1.75) => `<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"><path d="${G[n]}"/></svg>`;
const tile = (n, s = 68, r = 22, extra = '') => `<div class="tile" style="width:${s}px;height:${s}px;border-radius:${r}px;${extra}">${g(n, Math.round(s * 0.5), 'var(--tx)')}</div>`;
const pomo = (px, cls = '') => `<svg class="pomo ${cls}" width="${px}" height="${px}" viewBox="0 0 100 100"><ellipse cx="50" cy="95" rx="26" ry="3.5" fill="#000" opacity=".55"/><g class="breath"><path d="M50 14C80 14 92 36 92 58C92 82 74 92 50 92C26 92 8 82 8 58C8 36 20 14 50 14Z" fill="#D03535"/><path d="M50 16c-2-6-1-10 4-13" stroke="#8E2222" stroke-width="5" stroke-linecap="round" fill="none"/><g class="eyes"><ellipse cx="36" cy="54" rx="7" ry="9" fill="#E8EAED"/><ellipse cx="64" cy="54" rx="7" ry="9" fill="#E8EAED"/><g class="look"><circle cx="37" cy="56" r="4" fill="#040507"/><circle cx="65" cy="56" r="4" fill="#040507"/></g></g><path class="mouth" d="M42 72Q50 79 58 72" stroke="#040507" stroke-width="3.5" fill="none" stroke-linecap="round"/></g></svg>`;
const ghost = (px, n) => `<svg class="ghost" width="${px}" height="${px}" viewBox="0 0 60 64"><g class="gf"><path class="hem" fill="#F4F5F7" d="M6 30C6 4 54 4 54 30L54 54Q48 62 42 54Q36 62 30 54Q24 62 18 54Q12 62 6 54Z"/><g class="geyes"><ellipse cx="22" cy="27" rx="3.4" ry="4.6" fill="#1A1320"/><ellipse cx="38" cy="27" rx="3.4" ry="4.6" fill="#1A1320"/></g><svg x="22" y="35" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#1A1320" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="${G[n]}"/></svg></g></svg>`;
const ghostTile = (n, s = 68, r = 22, label = '') => `<div class="tile haunt" style="width:${s}px;height:${s}px;border-radius:${r}px">${ghost(Math.round(s * 0.86), n)}<span class="gbadge">ghost</span></div>`;
const status = () => `<div class="sb"><span>9:41</span><span>5G &nbsp;82%</span></div>`;
const dots = (n, cur, last = 'bell', bottom = 8) => `<div class="dots" style="bottom:${bottom}px">${Array.from({ length: n }, (_, i) => i === n - 1 && last ? `<i class="bellp ${i === cur ? 'on' : ''}">${g('bell', 12, i === cur ? '#E8EAED' : '#8B95A5', 2.2)}</i>` : `<i class="${i === cur ? 'on' : ''}"></i>`).join('')}</div>`;
const chip = (t, c = 'var(--gr)') => `<span class="chip"><b style="background:${c}"></b>${t}</span>`;
const btn = (t, k = 'pri', extra = '') => `<span class="btn ${k}" style="${extra}">${t}</span>`;
const lab = (t, mu = false) => `<div class="lab ${mu ? 'mu' : ''}">${t}</div>`;
const cell = (n, name, o = {}) => `<div class="cell" style="width:${o.w || 93}px">${o.ghost ? ghostTile(n, o.s || 68, o.r || 22) : tile(n, o.s || 68, o.r || 22)}<div class="lab" style="font-size:${o.fs || 13}px">${name}</div></div>`;

const CSS = `
:root{--bg:#040507;--s1:#0C1017;--s2:#141922;--sep:#1C212A;--tx:#E8EAED;--mu:#8B95A5;--gr:#05EC8C;--rd:#D03535;--bl:#3C82E6;--out:cubic-bezier(.23,1,.32,1);--sine:cubic-bezier(.45,0,.55,1);--fos:cubic-bezier(.4,0,.2,1)}
*{box-sizing:border-box;margin:0;padding:0}
body{background:#000;color:var(--tx);font-family:"Mona Sans","Segoe UI",Inter,Arial,sans-serif;width:1300px;height:945px;overflow:hidden}
.hd{display:grid;grid-template-columns:repeat(3,412px);gap:16px;padding:0 8px;height:30px;align-items:center;font-size:12px;font-weight:600;color:var(--mu);letter-spacing:.01em}
.hd b{color:var(--tx)} .hd i{font-style:normal;color:#e9b44c}
.row{display:grid;grid-template-columns:repeat(3,412px);gap:16px;padding:0 8px}
.ph{width:412px;height:915px;background:var(--bg);border:1px solid var(--sep);border-radius:28px;overflow:hidden;position:relative}
.sb{position:absolute;top:0;left:0;right:0;height:30px;padding:8px 22px 0;display:flex;justify-content:space-between;font-size:12px;font-weight:600;color:var(--tx)}
.abs{position:absolute!important}.serif{font-family:"Instrument Serif",Georgia,serif;font-weight:400}.mono{font-family:"JetBrains Mono",Consolas,monospace}
.tile{background:var(--s2);border:1px solid var(--sep);display:grid;place-items:center;position:relative;flex:none}
.cell{display:flex;flex-direction:column;align-items:center;gap:7px}
.lab{font-size:13px;font-weight:500;color:rgba(232,234,237,.88);text-align:center;white-space:nowrap}.lab.mu{color:var(--mu)}
.card{background:var(--s1);border:1px solid var(--sep);border-radius:28px}
.btn{display:inline-flex;align-items:center;justify-content:center;height:44px;padding:0 20px;border-radius:22px;font-size:15px;font-weight:600;white-space:nowrap}
.btn.pri{background:var(--gr);color:#040507}.btn.sec{background:var(--s2);color:var(--tx);border:1px solid var(--sep)}.btn.ghostb{color:var(--mu)}
.chip{display:inline-flex;align-items:center;gap:6px;height:24px;padding:0 10px;border-radius:12px;background:var(--s2);font:500 11px "JetBrains Mono",Consolas,monospace;color:var(--mu)}
.chip b{width:7px;height:7px;border-radius:50%}
.dots{position:absolute;left:0;right:0;display:flex;justify-content:center;align-items:center;gap:9px;height:20px}
.dots i{width:7px;height:7px;border-radius:50%;background:rgba(139,149,165,.4)}.dots i.on{background:var(--tx)}
.dots i.bellp{width:auto;height:auto;background:none;display:grid;place-items:center}
.dock{position:absolute;left:14px;right:14px;bottom:14px;background:var(--s1);border:1px solid var(--sep);border-radius:34px;display:flex;justify-content:space-around;align-items:center}
.bubble{position:relative;background:var(--s2);border-radius:22px 22px 22px 6px;padding:14px 16px;font-size:16px;line-height:23px}
.wg{background:var(--s1);border:1px solid var(--sep);border-radius:26px;position:absolute}
.ring{border-radius:50%;display:grid;place-items:center}
.tag{font:500 11px "JetBrains Mono",Consolas,monospace;color:var(--mu)}
.cnt{min-width:34px;height:34px;padding:0 10px;border-radius:17px;background:var(--s2);display:grid;place-items:center;font-size:16px;font-weight:700}
/* Pomo motion. Idle is nearly still: 1.2 percent breath over 5 s, blink, rare glance. */
.pomo{overflow:visible;display:block;flex:none}
.pomo .breath{transform-box:view-box;transform-origin:50px 92px;animation:breath 5s var(--sine) infinite}
.pomo .eyes{transform-box:fill-box;transform-origin:center;animation:blink 6.4s var(--fos) infinite}
.pomo .look{animation:look 11s var(--fos) infinite}
.pomo .mouth{transform-box:fill-box;transform-origin:center}
.pomo.talk{animation:sway 1.4s var(--sine) infinite}.pomo.talk .mouth{animation:talk 1.1s var(--sine) infinite}
.pomo.notice{animation:notice 12s var(--fos) infinite}
@keyframes breath{0%,100%{transform:scale(1)}50%{transform:scale(1.012)}}
@keyframes blink{0%,93%,100%{transform:scaleY(1)}95.5%{transform:scaleY(.08)}}
@keyframes look{0%,28%,100%{transform:translate(0,0)}34%,50%{transform:translate(3px,-1px)}56%,76%{transform:translate(0,0)}82%,92%{transform:translate(-3px,1px)}}
@keyframes sway{0%,100%{transform:rotate(-1.5deg) translateY(0)}50%{transform:rotate(1.5deg) translateY(-1px)}}
@keyframes talk{0%,100%{transform:scaleY(.7)}50%{transform:scaleY(1.5)}}
@keyframes notice{0%,8%,100%{transform:rotate(0) translateX(0)}12%,22%{transform:rotate(4deg) translateX(2px)}30%{transform:rotate(0) translateX(0)}}
/* Ghost: float, hem ripples, blink, and a soft ring so haunted apps are findable without colour. */
.ghost{overflow:visible;display:block}.ghost .gf{animation:gfloat 3.4s var(--sine) infinite}
.ghost .hem{animation:hem 1.8s var(--sine) infinite alternate}
.ghost .geyes{transform-box:fill-box;transform-origin:center;animation:blink 5.2s var(--fos) infinite 1.1s}
@keyframes gfloat{0%,100%{transform:translateY(1px)}50%{transform:translateY(-2px)}}
@keyframes hem{from{d:path("M6 30C6 4 54 4 54 30L54 54Q48 62 42 54Q36 62 30 54Q24 62 18 54Q12 62 6 54Z")}to{d:path("M6 30C6 4 54 4 54 30L54 54Q48 48 42 54Q36 48 30 54Q24 48 18 54Q12 48 6 54Z")}}
.haunt::after{content:"";position:absolute;inset:-1px;border-radius:inherit;border:2px solid var(--mu);opacity:0;animation:ring 4.2s var(--out) infinite}
@keyframes ring{0%,70%{transform:scale(1);opacity:0}72%{opacity:.5}100%{transform:scale(1.22);opacity:0}}
.gbadge{position:absolute;right:-4px;top:-6px;font:600 9px "JetBrains Mono",Consolas,monospace;background:var(--s1);border:1px solid var(--sep);color:var(--mu);padding:2px 5px;border-radius:8px}
.press{animation:press 7s var(--out) infinite}
@keyframes press{0%,60%,100%{transform:scale(1)}63%{transform:scale(.94)}68%{transform:scale(1)}}
@media (prefers-reduced-motion:reduce){*,*::after{animation:none!important;transition:none!important}}
`;
const page = (title, dirName, cols, body) => `<!doctype html><html lang="en"><head><meta charset="utf-8"><title>${title}</title><style>${CSS}${body.css || ''}</style></head><body>
<div class="hd"><span><i>MOCKUP, not the running app.</i> <b>${dirName}</b> Home</span><span>Digest (last pager page)</span><span>API store</span></div>
<div class="row">${cols.map(c => `<div class="ph">${status()}${c}</div>`).join('')}</div></body></html>`;

const apps = [['phone', 'Phone'], ['msg', 'Messages'], ['cam', 'Camera'], ['music', 'Music'], ['map', 'Maps'], ['mail', 'Mail'], ['cal', 'Calendar'], ['note', 'Notes'], ['clock', 'Clock'], ['shop', 'Shop'], ['book', 'Books'], ['heart', 'Health']];
const groups = [
  ['msg', 'Messages', 5, 'Two people asked if Friday still works. One sent photos from the trip.'],
  ['mail', 'Mail', 12, 'Mostly receipts and newsletters. One note from school needs a reply.'],
  ['cal', 'Calendar', 2, 'Dentist moved to 4:30 today. Team call starts in 20 minutes.'],
  ['shop', 'Shop', 1, 'Your parcel is out for delivery.']
];
const apis = [
  ['cloud', 'Weather', 'Today and the next 5 days for a place.'],
  ['coin', 'Currency', 'Convert money at today\u2019s rate.'],
  ['lang', 'Translate', 'Turn a phrase into another language.'],
  ['zone', 'Time zones', 'What time is it in another city.'],
  ['quote', 'Quotes', 'One short line to start the day.']
];
const dockA = (n, s) => `<div class="dock" style="height:${s + 24}px">${[['phone', 'Phone'], ['msg', 'Messages'], ['globe', 'Web'], ['cam', 'Camera']].slice(0, n).map(([i, t]) => `<div class="cell" style="gap:3px">${tile(i, s, Math.round(s * .32), 'background:var(--s2)')}</div>`).join('')}</div>`;

/* ---------- A: Stage ---------- */
const A = {
  home: `
<div class="abs" style="top:30px;left:24px"><div class="serif" style="font-size:52px;line-height:54px">9:41</div><div style="font-size:14px;color:var(--mu);margin-top:2px">Monday 30 November</div></div>
<div class="abs tag" style="top:46px;right:22px">hold to hide</div>
<div class="abs card" style="top:128px;left:16px;right:16px;height:152px;padding:16px;display:flex;gap:14px;align-items:flex-end">
  <div style="width:92px;flex:none;padding-bottom:2px">${pomo(92, 'notice')}</div>
  <div style="flex:1"><div class="bubble" style="font-size:15px;line-height:21px;padding:11px 14px">Your call is in 20 minutes. Want a 15 minute focus first?</div>
  <div style="display:flex;gap:8px;margin-top:10px">${btn('Start focus', 'pri', 'height:40px')}${btn('Not now', 'sec', 'height:40px')}</div></div>
</div>
<div class="wg" style="top:292px;left:16px;width:182px;height:116px;padding:14px">
  <div style="display:flex;align-items:center;gap:8px;margin-bottom:8px">${g('note', 20, 'var(--mu)')}<span style="font-size:14px;color:var(--mu);font-weight:600">Tasks</span></div>
  <div style="font-size:16px;line-height:24px"><div style="display:flex;gap:9px;align-items:center"><span style="width:16px;height:16px;border-radius:8px;border:2px solid var(--gr)"></span>Call back Sam</div><div style="display:flex;gap:9px;align-items:center;color:var(--mu)"><span style="width:16px;height:16px;border-radius:8px;border:2px solid var(--sep)"></span>Buy milk</div></div></div>
<div class="wg" style="top:292px;right:16px;width:182px;height:116px;padding:14px;display:flex;gap:12px;align-items:center">
  <div class="ring" style="width:72px;height:72px;background:conic-gradient(var(--gr) 0 64%,var(--s2) 64% 100%)"><div class="ring" style="width:58px;height:58px;background:var(--s1);font-size:17px;font-weight:700">16m</div></div>
  <div style="font-size:15px;line-height:20px;font-weight:600">Focus<div style="font-size:12px;color:var(--mu);font-weight:500">left today</div></div></div>
<div class="abs" style="top:422px;left:16px;right:16px;display:grid;grid-template-columns:repeat(4,1fr);row-gap:10px;justify-items:center">
${apps.map(([n, t]) => cell(n, t, { w: 90, s: 70, r: 23, fs: 13, ghost: t === 'Notes' })).join('')}</div>
${dots(5, 0, 'bell', 126)}${dockA(4, 70)}`,
  digest: `
<div class="abs" style="top:40px;left:20px;right:20px"><div class="serif" style="font-size:38px;line-height:42px">Notifications</div>
<div style="display:flex;gap:12px;align-items:center;margin-top:12px">${pomo(56, 'talk')}<div style="font-size:16px;line-height:22px">Mostly quiet. Two people need an answer today.</div></div>
<div style="margin-top:8px">${chip('Summarised on this device')}</div></div>
<div class="abs" style="top:214px;left:16px;right:16px;display:flex;flex-direction:column;gap:10px">
${groups.slice(0, 1).map(([i, n, c, s]) => `<div class="card" style="padding:14px 16px;border-radius:26px"><div style="display:flex;align-items:center;gap:14px">${tile(i, 56, 18)}<div style="flex:1;font-size:20px;font-weight:600">${n}</div><div class="cnt">${c}</div></div><div style="font-size:15px;line-height:21px;margin:10px 0 10px;color:var(--tx)">${s}</div><div style="display:flex;gap:8px">${btn('Open', 'sec', 'height:38px;font-size:14px')}${btn('Clear', 'ghostb', 'height:38px;font-size:14px')}</div></div>`).join('')}
${groups.slice(1).map(([i, n, c, s]) => `<div class="card" style="padding:12px 16px;border-radius:26px;display:flex;align-items:center;gap:14px">${tile(i, 52, 17)}<div style="flex:1;min-width:0;font-size:19px;font-weight:600">${n}<div style="font-size:14px;color:var(--mu);font-weight:400;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${s}</div></div><div class="cnt">${c}</div></div>`).join('')}
<div style="display:flex;gap:10px;margin-top:2px">${btn('Clear all', 'sec', 'flex:1;height:48px')}<span class="tag" style="align-self:center;flex:1;text-align:right">Nothing leaves your phone</span></div></div>
${dots(5, 4, 'bell', 14)}`,
  store: `
<div class="abs" style="top:40px;left:20px;right:20px"><div style="display:flex;align-items:center;gap:10px"><div class="serif" style="font-size:38px;line-height:42px;flex:1">API store</div></div>
<div class="tile" style="width:100%;height:46px;border-radius:23px;margin-top:10px;justify-content:flex-start;display:flex;gap:10px;padding:0 16px;font-size:15px;color:var(--mu)">${g('search', 20, 'var(--mu)')}Search a service</div></div>
<div class="abs" style="top:152px;left:16px;right:16px;display:grid;grid-template-columns:1fr 1fr;gap:10px">
${apis.slice(0, 4).map(([i, n, l], k) => `<div class="card" style="padding:12px;border-radius:26px;${k === 0 ? 'border-color:rgba(5,236,140,.4)' : ''}">${tile(i, 56, 19)}<div style="font-size:19px;font-weight:600;margin-top:8px">${n}</div><div style="font-size:13px;line-height:18px;color:var(--mu);margin:2px 0 8px;height:18px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${l}</div>${btn(k === 1 ? 'Added' : 'Add', k === 1 ? 'sec' : 'pri', 'height:38px;font-size:14px;width:100%')}</div>`).join('')}</div>
<div class="abs card" style="top:562px;left:16px;right:16px;height:324px;padding:16px;border-radius:28px">
<div style="display:flex;align-items:center;gap:12px">${tile('cloud', 52, 18)}<div style="flex:1"><div style="font-size:20px;font-weight:600">Weather docs</div><div style="font-size:13px;color:var(--mu)">Needs no account</div></div></div>
<div style="margin-top:12px;font-size:13px;color:var(--mu)">Source host</div><div class="mono" style="font-size:14px;margin-top:4px;background:var(--s2);border-radius:12px;padding:9px 12px">weather.example.net</div>
<div style="margin-top:12px;font-size:13px;color:var(--mu)">Try it</div>
<div style="display:flex;gap:8px;margin-top:4px"><div class="tile" style="flex:1;height:44px;border-radius:22px;justify-content:flex-start;display:flex;padding:0 16px;font-size:15px">Kochi</div>${btn('Try it', 'sec')}</div>
<div style="margin-top:10px;background:var(--s2);border-radius:16px;padding:11px 14px;font-size:15px;line-height:21px">31 degrees, light rain until 6.</div>
<div style="display:flex;gap:10px;margin-top:12px">${btn('Add', 'pri', 'flex:1')}${btn('Close', 'sec')}</div></div>`
};

/* ---------- B: Thumb Deck ---------- */
const B = {
  home: `
<div class="abs" style="top:44px;left:24px;width:236px"><div class="serif" style="font-size:36px;line-height:40px">Rain at six. Take the umbrella?</div>
<div style="display:flex;gap:8px;margin-top:14px">${btn('Remind me', 'pri', 'height:42px')}${btn('No', 'sec', 'height:42px')}</div></div>
<div class="abs" style="top:56px;right:10px;width:140px">${pomo(140, 'notice')}</div>
<div class="wg" style="top:262px;left:16px;right:16px;height:116px;padding:16px;display:flex;align-items:center;gap:16px">${tile('cal', 76, 24)}<div style="flex:1"><div style="font-size:13px;color:var(--mu);font-weight:600">NEXT UP, 10:00</div><div style="font-size:22px;font-weight:600;line-height:28px">Team call</div><div style="font-size:14px;color:var(--mu)">Room 4, 25 min</div></div>${btn('Join', 'sec')}</div>
<div class="abs" style="top:396px;left:16px;right:16px;display:grid;grid-template-columns:repeat(3,1fr);row-gap:10px;justify-items:center">
${apps.slice(0, 9).map(([n, t]) => cell(n, t, { w: 120, s: 84, r: 28, fs: 16, ghost: t === 'Calendar' ? false : t === 'Notes' })).join('')}</div>
<div class="abs" style="top:772px;left:0;right:0;display:flex;flex-direction:column;align-items:center;gap:6px"><div style="width:44px;height:5px;border-radius:3px;background:var(--sep)"></div><div class="tag">Pull up for Pomo and notifications</div></div>
${dockA(4, 74)}`,
  digest: `
<div class="abs" style="top:34px;left:0;right:0;height:120px;opacity:.5"><div class="abs" style="left:24px;top:20px">${pomo(84, 'talk')}</div></div>
<div class="abs" style="top:112px;left:0;right:0;bottom:0;background:var(--s1);border:1px solid var(--sep);border-radius:36px 36px 0 0;padding:12px 18px">
<div style="width:44px;height:5px;border-radius:3px;background:var(--sep);margin:0 auto 14px"></div>
<div class="serif" style="font-size:36px;line-height:40px">Today, on your phone</div>
<div style="font-size:16px;line-height:23px;margin:8px 0 8px;color:var(--tx)">Two people need an answer. Everything else can wait until tonight.</div>${chip('Summarised on this device')}
<div style="display:flex;flex-direction:column;gap:10px;margin-top:14px">
${groups.map(([i, n, c, s], k) => `<div style="background:var(--s2);border-radius:26px;padding:14px;display:flex;gap:14px;align-items:center;${k === 0 ? 'outline:1px solid rgba(5,236,140,.35)' : ''}">${tile(i, 64, 22, 'background:var(--bg)')}<div style="flex:1"><div style="font-size:20px;font-weight:600">${n}</div><div style="font-size:15px;line-height:20px;color:${k === 0 ? 'var(--tx)' : 'var(--mu)'};${k > 0 ? 'white-space:nowrap;overflow:hidden;text-overflow:ellipsis;max-width:208px' : ''}">${s}</div></div><div class="cnt" style="background:var(--bg)">${c}</div></div>`).join('')}
</div><div style="display:flex;gap:10px;margin-top:14px">${btn('Open Messages', 'pri', 'flex:1;height:52px')}${btn('Clear all', 'sec', 'height:52px')}</div></div>`,
  store: `
<div class="abs" style="top:40px;left:16px;right:16px;display:flex;align-items:center;gap:12px"><div class="tile" style="width:48px;height:48px;border-radius:24px">${g('back', 24, 'var(--tx)')}</div><div class="serif" style="font-size:38px;line-height:42px;flex:1">API store</div><div class="tile" style="width:48px;height:48px;border-radius:24px">${g('search', 24, 'var(--tx)')}</div></div>
<div class="abs" style="top:106px;left:16px;right:16px;display:flex;flex-direction:column;gap:10px">
<div class="card" style="padding:16px;border-radius:30px;border-color:rgba(5,236,140,.4)"><div style="display:flex;gap:16px;align-items:center">${tile('cloud', 96, 30)}<div style="flex:1"><div style="font-size:26px;font-weight:600">Weather</div><div style="font-size:15px;line-height:21px;color:var(--mu)">Today and the next 5 days for a place.</div></div></div>
<div style="margin-top:14px;font-size:13px;color:var(--mu)">Source host</div><div class="mono" style="font-size:14px;margin-top:4px;background:var(--s2);border-radius:12px;padding:9px 12px">weather.example.net</div>
<div style="display:flex;gap:8px;margin-top:12px"><div class="tile" style="flex:1;height:48px;border-radius:24px;display:flex;justify-content:flex-start;padding:0 16px;font-size:16px">Kochi</div>${btn('Try it', 'sec', 'height:48px')}</div>
<div style="margin-top:10px;background:var(--s2);border-radius:16px;padding:12px 14px;font-size:16px">31 degrees, light rain until 6.</div>
<div style="display:flex;gap:10px;margin-top:12px">${btn('Add to Pomo', 'pri', 'flex:1;height:52px')}</div></div>
${apis.slice(1, 4).map(([i, n, l], k) => `<div class="card" style="padding:14px 16px;border-radius:28px;display:flex;gap:16px;align-items:center">${tile(i, 76, 26)}<div style="flex:1"><div style="font-size:22px;font-weight:600">${n}</div><div style="font-size:14px;line-height:19px;color:var(--mu)">${l}</div></div>${btn(k === 0 ? 'Added' : 'Add', k === 0 ? 'sec' : 'pri', 'height:42px')}</div>`).join('')}</div>`
};

/* ---------- C: Index (big text list) ---------- */
const rows = [['note', 'Notes', 1], ['phone', 'Phone'], ['cam', 'Camera'], ['clock', 'Clock'], ['cal', 'Calendar'], ['mail', 'Mail']];
const C = {
  home: `
<div class="abs tag" style="top:40px;left:24px">Mon 30 Nov</div>
<div class="tile abs" style="top:62px;left:16px;right:60px;height:52px;border-radius:26px;justify-content:flex-start;display:flex;gap:10px;padding:0 18px;font-size:17px;color:var(--mu)">${g('search', 22, 'var(--mu)')}Find an app</div>
<div class="abs card" style="top:128px;left:16px;right:16px;height:112px;padding:14px 16px;display:flex;gap:14px;align-items:center;border-radius:28px"><div style="width:76px;flex:none">${pomo(76, 'talk')}</div><div style="flex:1"><div style="font-size:17px;line-height:23px">You usually open Maps now. Open it?</div><div style="display:flex;gap:8px;margin-top:8px">${btn('Open Maps', 'pri', 'height:36px;font-size:14px;padding:0 16px')}${btn('Not now', 'ghostb', 'height:36px;font-size:14px;padding:0 6px')}</div></div></div>
<div class="wg" style="top:252px;left:16px;right:16px;height:92px;padding:14px 16px;display:flex;align-items:center;gap:14px"><div class="ring" style="width:60px;height:60px;background:conic-gradient(var(--gr) 0 64%,var(--s2) 64% 100%)"><div class="ring" style="width:46px;height:46px;background:var(--s1);font-size:14px;font-weight:700">16m</div></div><div style="flex:1;font-size:20px;font-weight:600">Focus left today</div>${btn('Start', 'sec', 'height:40px')}</div>
<div class="abs" style="top:358px;left:16px;right:54px;display:flex;flex-direction:column">
${rows.slice(0, 5).map(([n, t, gh], k) => `<div style="height:74px;display:flex;align-items:center;gap:16px;border-bottom:1px solid var(--sep)">${gh ? ghostTile(n, 56, 18) : tile(n, 56, 18)}<div style="flex:1"><div style="font-size:28px;line-height:32px;font-weight:500">${t}</div>${gh ? '<div style="font-size:13px;color:var(--mu)">Haunted. Tap 3 times to open.</div>' : ''}</div></div>`).join('')}</div>
<div class="abs" style="top:120px;right:10px;bottom:150px;width:30px;display:flex;flex-direction:column;justify-content:space-between;align-items:center;font-size:12px;font-weight:700;color:var(--mu)">${['A', 'B', 'C', 'F', 'H', 'M', 'N', 'P', 'S', 'W'].map(l => `<span>${l}</span>`).join('')}</div>
<div class="dock" style="height:92px;padding:0 8px">${[['phone', 'Phone'], ['msg', 'Messages'], ['globe', 'Web'], ['cam', 'Camera']].map(([i, t]) => `<div class="cell" style="gap:3px">${tile(i, 62, 20)}</div>`).join('')}</div>`,
  digest: `
<div class="abs" style="top:40px;left:24px;right:24px"><div class="serif" style="font-size:42px;line-height:44px">Since morning</div>
<div style="font-size:17px;line-height:24px;margin-top:8px">Two people need an answer. The rest can wait.</div><div style="margin-top:10px">${chip('Summarised on this device')}</div></div>
<div class="abs" style="top:190px;left:24px;right:16px;bottom:30px"><div class="abs" style="left:27px;top:6px;bottom:0;width:2px;background:var(--sep)"></div>
${groups.map(([i, n, c, s], k) => `<div style="position:relative;display:flex;gap:16px;margin-bottom:${k === 3 ? 0 : 18}px"><div style="width:56px;flex:none;position:relative;z-index:1">${tile(i, 56, 18)}</div><div style="flex:1;padding-top:2px"><div style="display:flex;align-items:baseline;gap:10px"><span class="serif" style="font-size:44px;line-height:44px">${c}</span><span style="font-size:20px;font-weight:600">${n}</span></div><div style="font-size:16px;line-height:22px;color:${k < 2 ? 'var(--tx)' : 'var(--mu)'};margin-top:4px">${s}</div></div></div>`).join('')}
<div style="display:flex;gap:10px;margin-top:22px">${btn('Clear all', 'sec', 'height:52px;flex:1')}${btn('Close', 'ghostb', 'height:52px')}</div></div>
${dots(5, 4, 'bell', 14)}`,
  store: `
<div class="abs" style="top:40px;left:24px;right:24px;display:flex;align-items:center"><div class="serif" style="font-size:38px;flex:1">API store</div><span class="tag">1 of 5</span></div>
<div class="abs" style="top:100px;left:16px;width:350px;height:420px;display:flex;flex-direction:column;align-items:center;padding:26px 20px" >
<div class="card abs" style="inset:0;border-radius:36px"></div>
<div style="position:relative;display:flex;flex-direction:column;align-items:center;width:100%">${tile('cloud', 132, 40)}<div class="serif" style="font-size:42px;line-height:46px;margin-top:16px">Weather</div><div style="font-size:18px;line-height:25px;color:var(--mu);text-align:center;margin-top:4px">Today and the next 5 days for a place.</div>
<div style="display:flex;gap:10px;margin-top:20px;width:100%">${btn('Try it', 'sec', 'height:56px;flex:1;font-size:17px')}${btn('Add', 'pri', 'height:56px;flex:1;font-size:17px')}</div></div></div>
<div class="card abs" style="top:116px;left:376px;width:60px;height:388px;border-radius:30px;opacity:.7"></div>
<div class="dots" style="top:528px">${[1, 1, 1, 1, 1].map((_, i) => `<i class="${i === 0 ? 'on' : ''}"></i>`).join('')}</div>
<div class="abs card" style="top:566px;left:16px;right:16px;height:318px;padding:16px;border-radius:28px"><div style="font-size:20px;font-weight:600">Docs</div>
<div style="margin-top:10px;font-size:13px;color:var(--mu)">Source host</div><div class="mono" style="font-size:14px;margin-top:4px;background:var(--s2);border-radius:12px;padding:9px 12px">weather.example.net</div>
<div style="font-size:16px;line-height:23px;margin-top:12px">Send a place name. Get the weather back as plain text. No account.</div>
<div style="display:flex;gap:8px;margin-top:12px"><div class="tile" style="flex:1;height:48px;border-radius:24px;display:flex;justify-content:flex-start;padding:0 16px;font-size:16px">Kochi</div>${btn('Try it', 'sec', 'height:48px')}</div>
<div style="margin-top:10px;background:var(--s2);border-radius:16px;padding:12px 14px;font-size:16px">31 degrees, light rain until 6.</div></div>`
};

const out = (f, t, d, o) => writeFileSync(new URL(f, import.meta.url), page(t, d, [o.home, o.digest, o.store], {}));
out('a.html', 'PomoDeck v17 A', 'A. Stage:', A);
out('b.html', 'PomoDeck v17 B', 'B. Thumb Deck:', B);
out('c.html', 'PomoDeck v17 C', 'C. Index:', C);
console.log('ok');
