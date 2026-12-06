// Shared mock data and behaviour for the Rift Tablet / Rift Terminal selector mockups (rift-remote-A..E.html).
// Each design calls RR.mount({ id, name, pitch, render(win) }) and draws into the window element with RR's helpers.
const RR = (() => {
  const DYES = [["White","#f0f0f0"],["Orange","#f9801d"],["Magenta","#c74ebd"],["Light Blue","#3ab3da"],["Yellow","#fed83d"],["Lime","#80c71f"],
    ["Pink","#f38baa"],["Gray","#474f52"],["Light Gray","#9d9d97"],["Cyan","#169c9c"],["Purple","#8932b8"],["Blue","#3c44aa"],
    ["Brown","#835432"],["Green","#5e7c16"],["Red","#b02e26"],["Black","#1d1d21"]];
  const TIERS = ["drake", "wyvern", "draconic", "chaotic"];
  const TIER_NAME = ["Drake", "Wyvern", "Draconic", "Chaotic"];
  const SCOPE_NAME = { personal: "Personal", team: "Team", public: "Public" };
  const ME = "RestJack", HERE = "minecraft:overworld";
  // the mock channels: about 8 across tiers and dimensions, one unnamed, one full, one lost (items, no vault)
  const CH = [
    { id: "base",   name: "Base storage",   k: [0, 0, 0],    tier: 3, scope: "personal", owner: ME, used: 214, slots: 360, items: 48210, vaults: 2, dim: HERE, dist: 12 },
    { id: "ore",    name: "Ore processing", k: [1, 15, 1],   tier: 2, scope: "team", team: "Dragonslayers", owner: "Kaiko", used: 131, slots: 135, items: 92400, vaults: 1, dim: HERE, dist: 340 },
    { id: "mobs",   name: "Mob drops",      k: [5, 13, 5],   tier: 1, scope: "personal", owner: ME, used: 47, slots: 90, items: 3912, vaults: 1, dim: HERE, dist: 880 },
    { id: "nether", name: "Nether farm",    k: [14, 14, 1],  tier: 2, scope: "team", team: "Dragonslayers", owner: ME, used: 98, slots: 270, items: 21560, vaults: 2, dim: "minecraft:the_nether", range: true },
    { id: "end",    name: "End loot",       k: [10, 15, 2],  tier: 3, scope: "personal", owner: ME, used: 12, slots: 180, items: 340, vaults: 1, dim: "minecraft:the_end" },
    { id: "trade",  name: "Trade hub",      k: [4, 4, 5],    tier: 0, scope: "public", owner: "Steve", used: 60, slots: 60, items: 7680, vaults: 3, dim: HERE, dist: 2140 },
    { id: "quarry", name: "Quarry overflow",k: [7, 7, 15],   tier: 0, scope: "team", team: "Ironworks", owner: "Moss", used: 58, slots: 60, items: 14900, vaults: 1, dim: HERE, dist: 1500, noAccess: true },
    { id: "pink",   name: "",               k: [6, 6, 9],    tier: 0, scope: "personal", owner: ME, used: 1, slots: 60, items: 1, vaults: 1, dim: HERE, dist: 45 },
    { id: "lostb",  name: "",               k: [11, 11, 11], tier: 3, scope: "personal", owner: ME, used: 3, slots: 180, items: 7, vaults: 0, lost: true },
  ];
  const AGO = { base: "2 min ago", ore: "14 min ago", nether: "1 h ago", pink: "3 h ago" };
  const S = { mode: new URLSearchParams(location.search).get("mode") || "tablet", light: false, q: "", scope: "all", sort: "name", dir: 1,
    pinned: new Set(["base", "ore"]), recent: ["base", "ore", "nether", "pink"], sel: "base", arm: null, view: "list", page: "list" };

  const num = n => n.toLocaleString("en-US");
  const short = n => n >= 1e6 ? (n / 1e6).toFixed(n >= 1e7 ? 0 : 1).replace(/\.0$/, "") + "M" : n >= 1e4 ? Math.round(n / 1e3) + "k" : num(n);
  const plural = (n, one, many) => num(n) + " " + (n === 1 ? one : many);
  const dimName = d => !d ? "" : ({ "minecraft:overworld": "Overworld", "minecraft:the_nether": "The Nether", "minecraft:the_end": "The End" }[d]
    || d.split(":")[1].split("_").map(w => w[0].toUpperCase() + w.slice(1)).join(" "));
  const keyName = c => c.k.map(i => DYES[i][0]).join(" / ");
  const label = c => c.name || keyName(c);
  const esc = s => String(s).replace(/[&<>"]/g, m => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[m]));
  const terminal = () => S.mode === "terminal";

  // what the source (this tablet or this terminal) can do with a channel
  function view(c) {
    const v = Object.assign({}, c);
    v.label = label(c); v.tierName = TIER_NAME[c.tier]; v.tierCls = "t-" + TIERS[c.tier];
    v.who = c.scope === "personal" ? c.owner : c.scope === "team" ? "Team " + c.team : "Public, " + c.owner;
    v.fillF = c.used / c.slots; v.full = c.used >= c.slots;
    v.pinned = S.pinned.has(c.id); v.recent = S.recent.indexOf(c.id); v.ago = AGO[c.id];
    v.otherDim = !c.lost && c.dim !== HERE;
    v.where = c.lost ? "no vault" : v.otherDim ? dimName(c.dim) : num(c.dist) + " m";
    v.whereLong = c.lost ? "No vault left: open to take the items out" : v.otherDim ? dimName(c.dim) : dimName(c.dim) + ", " + num(c.dist) + " blocks away";
    v.why = "";
    if (c.noAccess) { v.why = "No access: you are not in team " + c.team; v.whyShort = "no access"; }
    if (terminal()) {
      v.cost = 0; v.costText = "Free (100 OP/t while open)";
      if (!v.why && v.otherDim) { v.why = "Other dimension: a terminal only opens vaults in its own"; v.whyShort = "other dim"; }
    } else {
      v.cost = v.otherDim ? 80000 : 20000;
      v.costText = num(v.cost) + " OP" + (v.otherDim ? " (x4, other dimension)" : "");
      if (!v.why && v.otherDim && !c.range) { v.why = "Out of reach: a Draconic tablet reaches its own dimension (add a Remote Range card)"; v.whyShort = "out of reach"; }
    }
    v.ok = !v.why;
    return v;
  }
  // the source's own channels: a tablet lists its pairs (+ your lost channels); a terminal your Personal and Team ones
  const all = () => CH.filter(c => !terminal() || c.scope !== "public").map(view);
  const SORTS = { name: (a, b) => a.label.localeCompare(b.label), tier: (a, b) => b.tier - a.tier || a.label.localeCompare(b.label),
    dist: (a, b) => (a.lost - b.lost) || (a.otherDim - b.otherDim) || (a.dist || 0) - (b.dist || 0) || a.label.localeCompare(b.label),
    fill: (a, b) => b.fillF - a.fillF };
  const SORT_NAME = { name: "Name", tier: "Tier", dist: "Distance", fill: "Fill" };
  function matches(v) {
    if (S.scope !== "all" && v.scope !== S.scope) return false;
    const q = S.q.trim().toLowerCase();
    if (!q) return true;
    return [v.label, keyName(v), v.tierName, v.who, dimName(v.dim), v.scope].join(" ").toLowerCase().includes(q);
  }
  function list() {
    const r = all().filter(matches).sort(SORTS[S.sort]);
    if (S.dir < 0) r.reverse();
    return r;
  }
  // grouped: pinned, recent (not pinned), the rest, lost
  function groups() {
    const l = list(), live = l.filter(v => !v.lost);
    const pinned = live.filter(v => v.pinned);
    const recent = live.filter(v => !v.pinned && v.recent >= 0).sort((a, b) => a.recent - b.recent);
    const rest = live.filter(v => !v.pinned && v.recent < 0);
    return [["Pinned", pinned], ["Recent", recent], ["Channels", rest], ["Lost channels (items, no vault)", l.filter(v => v.lost)]].filter(g => g[1].length);
  }
  const counts = () => { const a = all(); return { all: a.length, personal: a.filter(v => v.scope === "personal").length,
    team: a.filter(v => v.scope === "team").length, public: a.filter(v => v.scope === "public").length }; };
  function head() {
    return terminal()
      ? { title: "Rift Terminal", op: 640000, cap: 1000000, line: "640k / 1M OP", line2: "-100 OP/t while open", sub: "Opens are free", pairs: "" }
      : { title: "Draconic Rift Tablet", op: 18400000, cap: 32000000, line: "18.4M / 32M OP", line2: "Open 20k OP, x4 other dim", sub: "", pairs: "8 / 12 paired" };
  }
  const byId = id => all().find(v => v.id === id);

  // ---------- small HTML pieces ----------
  const keys = (c, big) => `<span class="keys${big ? " big" : ""}">${c.k.map(i => `<i style="background:${DYES[i][1]}"></i>`).join("")}</span>`;
  const fill = v => `<div class="fill ${v.tierCls}${v.full ? " full" : ""}"><i style="width:${(v.fillF * 100).toFixed(1)}%"></i></div>`;
  const ebar = () => { const h = head(); return `<div class="ebar"><i style="width:${(h.op / h.cap * 100).toFixed(1)}%"></i></div>`; };
  const star = v => `<button class="ico star${v.pinned ? " on" : ""}" data-act="pin" data-id="${v.id}" data-tip="${v.pinned ? "Unpin" : "Pin to the top"}">${v.pinned ? "★" : "☆"}</button>`;
  const scopeChips = () => { const n = counts();
    return `<span class="chips">${[["all", "All"], ["public", "Public"], ["team", "Team"], ["personal", "Personal"]].map(([k, t]) =>
      `<button data-scope="${k}" class="${S.scope === k ? "on" : ""}" ${n[k] ? "" : `disabled data-tip="${terminal() ? "A terminal lists Personal and Team channels only" : "None"}"`}>${t}<sup>${n[k]}</sup></button>`).join("")}</span>`; };
  const sortSel = () => `<select class="sel" data-sort>${Object.entries(SORT_NAME).map(([k, t]) => `<option value="${k}" ${S.sort === k ? "selected" : ""}>Sort: ${t}</option>`).join("")}</select>`;
  const search = (ph) => `<div class="search"><input data-q placeholder="${ph || "Search name, colour, owner..."}" value="${esc(S.q)}"></div>`;
  // the tooltip lines for a channel (fixes "1 items" and the raw dimension id)
  function tipHtml(v) {
    const l = [`${esc(v.label)}`, `<span class="g">${v.tierName} ${SCOPE_NAME[v.scope]}, ${esc(v.who)}</span>`];
    if (v.name) l.push(`<span class="g">Keys: ${keyName(v)}</span>`);
    l.push(`<span class="g">${plural(v.items, "item", "items")} in ${num(v.used)} / ${num(v.slots)} slots${v.vaults ? ", " + plural(v.vaults, "vault", "vaults") : ""}</span>`);
    l.push(`<span class="g">${esc(v.whereLong)}</span>`);
    if (v.ok) l.push(`<span class="a">Open: ${v.costText}</span>`); else l.push(`<span class="r">${esc(v.why)}</span>`);
    l.push(`<span class="d">Click: open. Right-click: menu.</span>`);
    return l.join("<br>");
  }

  // ---------- actions ----------
  let render = () => {}, toastT;
  function say(msg) { const a = document.querySelector(".actionbar"); a.innerHTML = msg; a.classList.add("show"); clearTimeout(toastT); toastT = setTimeout(() => a.classList.remove("show"), 2600); }
  function open(id) {
    const v = byId(id); if (!v) return;
    if (!v.ok) { say(`<span style="color:#ff5555">${esc(v.why)}</span>`); return; }
    S.recent = [id, ...S.recent.filter(x => x !== id)].slice(0, 5); AGO[id] = "just now";
    S.page = "vault"; S.last = id;
    say(terminal() ? `Opened ${esc(v.label)}` : `Opened ${esc(v.label)} <span style="color:#55ffff">-${num(v.cost)} OP</span>`);
    draw();
  }
  function pin(id) { S.pinned.has(id) ? S.pinned.delete(id) : S.pinned.add(id); draw(); }
  function unpair(id) {
    if (S.arm !== id) { S.arm = id; say(`<span style="color:#ffff55">Click unpair again to remove ${esc(byId(id).label)}</span>`); draw(); return; }
    const i = CH.findIndex(c => c.id === id); say(`Unpaired ${esc(byId(id).label)}`); CH.splice(i, 1); S.arm = null; S.pinned.delete(id);
    if (S.sel === id) S.sel = CH[0].id; draw();
  }
  function rename(id, el) {
    const c = CH.find(x => x.id === id); if (!el) { const n = prompt("Label", c.name); if (n !== null) { c.name = n.trim(); draw(); } return; }
    el.innerHTML = `<input class="renaming" value="${esc(c.name)}" placeholder="${esc(keyName(c))}">`;
    const i = el.querySelector("input"); i.focus(); i.select();
    i.onkeydown = e => { if (e.key === "Enter") { c.name = i.value.trim(); draw(); } if (e.key === "Escape") draw(); e.stopPropagation(); };
    i.onblur = () => draw();
  }
  function menu(e, id) {
    e.preventDefault(); closeMenu();
    const v = byId(id), m = document.createElement("div"); m.className = "ctx";
    const items = [["Open" + (v.ok ? (terminal() ? "" : " (" + short(v.cost) + " OP)") : ""), () => open(id), !v.ok],
      [v.pinned ? "Unpin" : "Pin to the top", () => pin(id)], ["Rename / label", () => rename(id, document.querySelector(`[data-name="${id}"]`))]];
    if (!terminal() && !v.lost) items.push(["Unpair", () => { S.arm = id; unpair(id); }, false, "danger"]);
    m.innerHTML = items.map((it, i) => `<div data-i="${i}" class="${it[2] ? "no" : ""} ${it[3] || ""}">${it[0]}</div>`).join("");
    m.onclick = ev => { const i = ev.target.dataset.i; if (i == null || items[i][2]) return; closeMenu(); items[i][1](); };
    m.style.left = e.clientX + "px"; m.style.top = e.clientY + "px"; document.body.appendChild(m);
  }
  const closeMenu = () => document.querySelectorAll(".ctx").forEach(m => m.remove());

  // ---------- page shell ----------
  let cfg;
  function draw() {
    const w = document.querySelector("#win"); closeMenu();
    w.className = "win" + (terminal() ? " terminal" : "") + (S.light ? " light" : "");
    w.style.cssText = "";
    if (S.page === "closed") { w.style.display = "none"; fit(); return; }
    w.style.display = "";
    if (S.page === "vault") {
      const v = byId(S.last) || view(CH[0]);
      w.innerHTML = `<div class="vaultstub ${v.tierCls}"><div><b>${esc(v.label)}</b> <span class="tc">${v.tierName}</span> ${keys(v)}</div>
        <div class="grid"></div><div class="hint">(the vault screen opens here: items only from afar)</div>
        <div class="hint" style="margin-top:6px">Esc: close. ${terminal() ? "Sneak + right-click the terminal" : "Sneak + right-click the tablet"}: back to the list.</div></div>`;
    } else cfg.render(w);
    w.querySelectorAll(".scroll").forEach(s => { const k = "sc" + (s.dataset.k || ""); s.scrollTop = S[k] || 0; s.onscroll = () => S[k] = s.scrollTop; });
    const q = w.querySelector("[data-q]");
    if (q && S.focusQ) { q.focus(); q.setSelectionRange(q.value.length, q.value.length); }
    fit();
    document.querySelectorAll(".bar [data-mode]").forEach(b => b.classList.toggle("on", b.dataset.mode === S.mode));
    document.querySelector(".bar [data-light]").classList.toggle("on", S.light);
  }
  function fit() {
    const w = document.querySelector("#win"), f = document.querySelector(".fit");
    if (w.style.display === "none") { f.textContent = "Screen closed"; return; }
    const gw = Math.round(w.offsetWidth / 2), gh = Math.round(w.offsetHeight / 2), ok = gw <= 480 && gh <= 270;
    f.textContent = `Window ${gw} x ${gh} GUI px at GUI scale 2 (room: 480 x 270) ${ok ? "fits" : "TOO BIG"}`; f.classList.toggle("bad", !ok);
  }
  function mount(c) {
    cfg = c; render = c.render;
    document.title = `Rift remote mockup ${c.id}: ${c.name}`;
    if (new URLSearchParams(location.search).has("embed")) document.body.classList.add("embed");
    document.body.insertAdjacentHTML("afterbegin", `
<div class="bar"><b>${c.id}. ${c.name}</b>
  <span class="seg2"><button data-mode="tablet">Rift Tablet</button><button data-mode="terminal">Rift Terminal</button></span>
  <span class="seg2"><button data-light>Light skin</button></span>
  <button data-do="rc" title="Plain right-click with the tablet / on the terminal">Right-click</button>
  <button data-do="src" title="Sneak + right-click">Sneak + right-click</button>
  <button data-do="esc">Esc</button>
  <span class="note">Mockup only. Right-click a row for its menu. <a href="rift-remote-compare.html">All five</a></span></div>
<div class="pitch">${c.pitch}</div>
<div class="stage"><div class="screen"><div class="hotbar"></div><div class="center"><div id="win" class="win"></div></div><div class="actionbar"></div></div><div class="fit"></div></div>
<div id="tip"></div>`);
    const bar = document.querySelector(".bar");
    bar.onclick = e => {
      const b = e.target.closest("button"); if (!b) return;
      if (b.dataset.mode) { S.mode = b.dataset.mode; S.scope = "all"; S.page = "list"; }
      if (b.hasAttribute("data-light")) S.light = !S.light;
      if (b.dataset.do === "rc") { if (S.last || S.recent.length) { S.last = S.last || S.recent[0]; S.page = "vault"; const v = byId(S.last);
        say(`Reopened ${esc(v.label)}${terminal() ? "" : ` <span style="color:#55ffff">-${num(v.cost)} OP</span>`}`); } else S.page = "list"; }
      if (b.dataset.do === "src") { S.page = "list"; say(terminal() ? "Rift Terminal: channel list" : "Rift Tablet: channel list"); }
      if (b.dataset.do === "esc") S.page = "closed";
      draw();
    };
    const win = document.querySelector("#win");
    win.addEventListener("click", e => {
      const t = e.target.closest("[data-act],[data-scope],[data-open],[data-pick],[data-dir],[data-view]");
      if (!t) return;
      if (t.dataset.scope) { S.scope = t.dataset.scope; draw(); return; }
      if (t.dataset.dir) { S.dir = -S.dir; draw(); return; }
      if (t.dataset.view) { S.view = t.dataset.view; draw(); return; }
      if (t.dataset.pick) { S.sel = t.dataset.pick; S.arm = null; draw(); return; }
      const id = t.dataset.id || t.dataset.open, a = t.dataset.act || "open";
      e.stopPropagation();
      if (a === "open") open(id); else if (a === "pin") pin(id); else if (a === "unpair") unpair(id);
      else if (a === "rename") rename(id, win.querySelector(`[data-name="${id}"]`));
      else if (a === "sortcol") { const k = t.dataset.k; S.dir = S.sort === k ? -S.dir : 1; S.sort = k; draw(); }
    });
    win.addEventListener("contextmenu", e => { const r = e.target.closest("[data-open],[data-pick]"); if (r) menu(e, r.dataset.open || r.dataset.pick); });
    win.addEventListener("input", e => { if (e.target.matches("[data-q]")) { S.q = e.target.value; S.focusQ = true; draw(); S.focusQ = false; } });
    win.addEventListener("change", e => { if (e.target.matches("[data-sort]")) { S.sort = e.target.value; S.dir = 1; draw(); } });
    document.addEventListener("click", e => { if (!e.target.closest(".ctx")) closeMenu(); });
    document.addEventListener("keydown", e => { if (e.key === "Escape") { S.page = "closed"; draw(); } });
    // tooltips: [data-tip] (plain text) or [data-tipid] (a channel)
    const tip = document.querySelector("#tip");
    document.addEventListener("mousemove", e => {
      const t = e.target.closest("[data-tip],[data-tipid]");
      if (!t || document.querySelector(".ctx")) { tip.style.display = "none"; return; }
      tip.innerHTML = t.dataset.tipid ? tipHtml(byId(t.dataset.tipid)) : esc(t.dataset.tip).replace(/\n/g, "<br>");
      tip.style.display = "block";
      const x = Math.min(e.clientX + 14, innerWidth - tip.offsetWidth - 4), y = Math.min(e.clientY + 14, innerHeight - tip.offsetHeight - 4);
      tip.style.left = x + "px"; tip.style.top = y + "px";
    });
    draw();
  }
  return { S, CH, DYES, TIER_NAME, SCOPE_NAME, num, short, plural, dimName, keyName, esc, terminal, view, all, list, groups, counts, head, byId,
    keys, fill, ebar, star, scopeChips, sortSel, search, tipHtml, SORT_NAME, open, pin, unpair, rename, mount, draw, say };
})();
