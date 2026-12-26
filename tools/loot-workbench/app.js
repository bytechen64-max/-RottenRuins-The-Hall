'use strict';
// 掉落表工作台前端：三栏（生物 / 掉落池 / 物品选择），无构建步骤。
const $ = id => document.getElementById(id);
const state = {
  token: '', sha: '', entities: [], items: [], helpers: [], missing: [],
  current: null, model: null, pools: [], original: [], history: [], dirty: false,
  target: null,
};
const itemMap = new Map();
const clone = value => JSON.parse(JSON.stringify(value));
const esc = text => String(text ?? '').replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const KIND_LABEL = { material: 'materialDrop', rare: 'rareDrop', helper: 'helper', custom: '自定义池', raw: '原文' };

async function api(path, options) {
  const response = await fetch(path, options);
  const data = await response.json();
  if (!response.ok) throw Error(data.error || response.statusText);
  return data;
}

function setStatus(text, error) {
  $('status').textContent = text;
  $('status').className = error ? 'error' : '';
}

const labelOf = id => (itemMap.has(id) ? itemMap.get(id).name : id);
const percent = value => (value == null ? '—' : (value * 100).toFixed(value < .1 ? 1 : 0) + '%');
const numberText = value => String(+(+value).toFixed(4));

// ------------------------------------------------------------------ 启动 / 列表

async function boot() {
  try {
    const data = await api('/api/state');
    state.token = data.token;
    state.entities = data.entities;
    state.items = data.items;
    state.helpers = data.helpers;
    state.missing = data.missing;
    itemMap.clear();
    data.items.forEach(item => itemMap.set(item.id, item));
    $('file').textContent = data.file;
    $('count').textContent = data.entities.length + ' 个生物 / ' + data.items.length + ' 物品';
    renderEntities();
    renderMissing();
    renderParams();
    renderGrid();
    if (state.entities.length) await select(state.current || state.entities[0].id);
  } catch (error) {
    setStatus(error.message, true);
  }
}

function renderEntities() {
  const query = $('entitySearch').value.trim().toLowerCase();
  const list = $('entityList');
  list.replaceChildren();
  const groups = [
    ['独立声明', state.entities.filter(e => e.declared)],
    ['批量模板', state.entities.filter(e => !e.declared)],
  ];
  for (const [title, rows] of groups) {
    const filtered = rows.filter(e => !query || e.id.includes(query) || e.label.toLowerCase().includes(query));
    if (!filtered.length) continue;
    const head = document.createElement('div');
    head.className = 'group';
    head.textContent = title + ' · ' + filtered.length;
    list.append(head);
    for (const entity of filtered) {
      const button = document.createElement('button');
      button.className = 'entry' + (state.current === entity.id ? ' active' : '');
      const name = document.createElement('b');
      name.textContent = entity.label;
      const id = document.createElement('span');
      id.textContent = entity.id;
      const note = document.createElement('em');
      note.textContent = entity.declared
        ? '掉落池 ' + entity.pools + ' · 第 ' + entity.line + ' 行'
        : '由 ' + entity.batch + '() 赋予';
      button.append(name, id, note);
      button.onclick = () => select(entity.id);
      list.append(button);
    }
  }
}

function renderMissing() {
  const box = $('missing');
  box.replaceChildren();
  if (!state.missing.length) { box.textContent = '无'; return; }
  state.missing.forEach(row => {
    const div = document.createElement('div');
    div.textContent = row.id;
    box.append(div);
  });
}

// ------------------------------------------------------------------ 读取单个生物

async function select(id) {
  try {
    const model = await api('/api/entity?id=' + encodeURIComponent(id));
    state.current = id;
    state.model = model;
    state.sha = model.sha;
    state.pools = model.pools.map(normalizePool);
    state.original = clone(state.pools);
    state.history = [];
    state.target = null;
    state.dirty = false;
    renderEntities();
    renderEntity();
    renderPools();
    renderGenerated();
    renderPickerState();
    setStatus('');
  } catch (error) {
    setStatus(error.message, true);
  }
}

function normalizePool(pool) {
  if (pool.kind === 'material') {
    return { kind: 'material', item: pool.item, min: pool.min, max: pool.max };
  }
  if (pool.kind === 'rare') {
    return { kind: 'rare', item: pool.item, chance: pool.chance, boost: pool.boost };
  }
  if (pool.kind === 'helper') {
    return { kind: 'helper', helper: pool.helper, defLine: pool.defLine };
  }
  if (pool.kind === 'custom') {
    return {
      kind: 'custom',
      rolls: { ...pool.rolls },
      conditions: { ...pool.conditions },
      entries: pool.entries.map(entry => ({
        item: entry.item, weight: entry.weight, min: entry.min, max: entry.max,
        looting: entry.looting ? { ...entry.looting } : null,
      })),
    };
  }
  return { kind: 'raw', text: pool.text };
}

function renderEntity() {
  const model = state.model;
  if (!model) return;
  $('entityTitle').textContent = model.label;
  const parts = [model.id, model.const];
  if (model.declared) parts.push('第 ' + model.line + ' 行');
  if (model.batch) parts.push('批量 ' + model.batch + '()');
  if (model.base) parts.push('基底 ' + model.base);
  $('entityMeta').textContent = parts.join('  ·  ');
  const banner = $('banner');
  if (model.declared) {
    banner.hidden = true;
  } else {
    banner.hidden = false;
    banner.textContent = '该生物没有独立语句，掉落来自 ' + model.batch + '() 批量赋予。'
      + '保存时会把它从 ' + model.batch + '() 的 Stream 里摘出来，改为独立语句后再写入掉落池。';
  }
}

// ------------------------------------------------------------------ 掉落池

function renderPools() {
  const box = $('drops');
  box.replaceChildren();
  if (!state.pools.length) {
    const empty = document.createElement('div');
    empty.className = 'empty';
    empty.textContent = '还没有掉落池；右侧点图标即可新建一个。';
    box.append(empty);
    return;
  }
  state.pools.forEach((pool, index) => box.append(poolCard(pool, index)));
}

function poolCard(pool, index) {
  const card = document.createElement('div');
  card.className = 'pool';

  const head = document.createElement('div');
  head.className = 'pool-head';
  const tag = document.createElement('span');
  tag.className = 'tag' + (pool.kind === 'raw' ? ' raw' : pool.kind === 'helper' ? ' helper' : '');
  tag.textContent = KIND_LABEL[pool.kind] || pool.kind;
  const title = document.createElement('b');
  title.textContent = poolTitle(pool);
  const summary = document.createElement('small');
  summary.textContent = poolSummary(pool);
  const remove = document.createElement('button');
  remove.textContent = '删除';
  remove.onclick = () => mutate(() => state.pools.splice(index, 1));
  head.append(tag, title, summary, remove);
  card.append(head);

  const body = document.createElement('div');
  body.className = 'pool-body';
  if (pool.kind === 'material' || pool.kind === 'rare') {
    body.append(itemChip(pool.item, { pool: index, entry: 'item' }));
    body.append(pool.kind === 'material' ? materialFields(pool, index) : rareFields(pool, index));
    const convert = document.createElement('button');
    convert.className = 'ghost';
    convert.textContent = '转为可编辑的显式池';
    convert.title = '显式池可以改投掷次数、触发条件、权重与多条目';
    convert.onclick = () => mutate(() => { state.pools[index] = toCustom(pool); });
    body.append(convert);
  } else if (pool.kind === 'helper') {
    const note = document.createElement('p');
    note.className = 'note';
    note.textContent = '共用 ' + pool.helper + '()' + (pool.defLine ? '（定义在第 ' + pool.defLine + ' 行）' : '')
      + '；改它会影响所有引用该 helper 的生物，所以这里只读。';
    body.append(note);
  } else if (pool.kind === 'custom') {
    body.append(customFields(pool, index));
  } else {
    const pre = document.createElement('pre');
    pre.textContent = pool.text;
    body.append(pre);
  }
  card.append(body);
  return card;
}

function poolTitle(pool) {
  if (pool.kind === 'material' || pool.kind === 'rare') return labelOf(pool.item);
  if (pool.kind === 'helper') return pool.helper + '()';
  if (pool.kind === 'custom') {
    return pool.entries.length === 1 ? labelOf(pool.entries[0].item) : '自定义池 · ' + pool.entries.length + ' 条目';
  }
  return '未识别的掉落池';
}

function poolSummary(pool) {
  if (pool.kind === 'material') return '1 次投掷 · 数量 ' + pool.min + '–' + pool.max;
  if (pool.kind === 'rare') {
    return pool.chance == null ? '默认 25% + 每级抢夺 5%' : percent(pool.chance) + ' + 每级 ' + percent(pool.boost);
  }
  if (pool.kind === 'helper') return '复用文件里的 builder';
  if (pool.kind === 'custom') {
    const rolls = pool.rolls.type === 'constant' ? pool.rolls.min + ' 次' : pool.rolls.min + '–' + pool.rolls.max + ' 次';
    const bits = ['投掷 ' + rolls];
    if (pool.conditions.killedByPlayer) bits.push('仅玩家击杀');
    if (pool.conditions.chance != null) bits.push(percent(pool.conditions.chance));
    if (pool.conditions.lootingBoost) bits.push('抢夺 +' + percent(pool.conditions.lootingBoost) + '/级');
    return bits.join(' · ');
  }
  return pool.text.slice(0, 48);
}

function toCustom(pool) {
  const base = {
    kind: 'custom',
    rolls: { type: 'constant', min: 1, max: 1 },
    conditions: { killedByPlayer: false, chance: null, lootingBoost: 0 },
    entries: [],
  };
  if (pool.kind === 'material') {
    base.entries = [{ item: pool.item, weight: 1, min: pool.min, max: pool.max,
      looting: { type: 'uniform', min: 0, max: 1 } }];
  } else if (pool.kind === 'rare') {
    base.entries = [{ item: pool.item, weight: 1, min: 1, max: 1, looting: null }];
    base.conditions.chance = pool.chance == null ? 0.25 : pool.chance;
    base.conditions.lootingBoost = pool.boost == null ? 0.05 : pool.boost;
  }
  return base;
}

function materialFields(pool, index) {
  const row = document.createElement('div');
  row.className = 'inline';
  row.append(numberField('min', pool.min, 1, 0, 64, value => { state.pools[index].min = value; }),
    numberField('max', pool.max, 1, 0, 64, value => { state.pools[index].max = value; }));
  return row;
}

function rareFields(pool, index) {
  const row = document.createElement('div');
  row.className = 'inline';
  const chance = numberField('概率', pool.chance == null ? 0.25 : pool.chance, .01, 0, 1,
    value => { state.pools[index].chance = value; state.pools[index].boost = state.pools[index].boost ?? 0.05; });
  const boost = numberField('抢夺加成', pool.boost == null ? 0.05 : pool.boost, .01, 0, 1,
    value => { state.pools[index].boost = value; state.pools[index].chance = state.pools[index].chance ?? 0.25; });
  row.append(chance, boost);
  return row;
}

function customFields(pool, index) {
  const wrap = document.createElement('div');
  wrap.className = 'custom';

  const rolls = document.createElement('div');
  rolls.className = 'row';
  const label = document.createElement('span');
  label.className = 'row-label';
  label.textContent = '投掷次数';
  const type = document.createElement('select');
  [['constant', '固定'], ['uniform', '区间']].forEach(([value, text]) => {
    const option = document.createElement('option');
    option.value = value;
    option.textContent = text;
    type.append(option);
  });
  type.value = pool.rolls.type;
  type.onchange = () => mutate(() => {
    const target = state.pools[index].rolls;
    target.type = type.value;
    if (type.value === 'uniform' && target.max === target.min) target.max = target.min + 1;
  });
  rolls.append(label, type);
  rolls.append(numberField('最少', pool.rolls.min, 1, 0, 16, value => {
    state.pools[index].rolls.min = value;
    if (state.pools[index].rolls.max < value) state.pools[index].rolls.max = value;
  }));
  if (pool.rolls.type === 'uniform') {
    rolls.append(numberField('最多', pool.rolls.max, 1, 0, 16, value => {
      state.pools[index].rolls.max = value;
      if (value < state.pools[index].rolls.min) state.pools[index].rolls.min = value;
    }));
  }
  wrap.append(rolls);

  const conds = document.createElement('div');
  conds.className = 'row';
  const condLabel = document.createElement('span');
  condLabel.className = 'row-label';
  condLabel.textContent = '触发条件';
  const killer = document.createElement('label');
  killer.className = 'check';
  const killerBox = document.createElement('input');
  killerBox.type = 'checkbox';
  killerBox.checked = !!pool.conditions.killedByPlayer;
  killerBox.onchange = () => mutate(() => { state.pools[index].conditions.killedByPlayer = killerBox.checked; });
  killer.append(killerBox, document.createTextNode('仅玩家击杀'));
  const chanceBox = document.createElement('input');
  chanceBox.type = 'checkbox';
  chanceBox.checked = pool.conditions.chance != null;
  const chance = numberField('概率', pool.conditions.chance ?? 0.25, .01, 0, 1,
    value => { state.pools[index].conditions.chance = value; });
  chanceBox.onchange = () => mutate(() => {
    state.pools[index].conditions.chance = chanceBox.checked ? 0.25 : null;
  });
  chance.hidden = !chanceBox.checked;
  const chanceWrap = document.createElement('label');
  chanceWrap.className = 'check';
  chanceWrap.append(chanceBox, document.createTextNode('概率'));
  conds.append(condLabel, killer, chanceWrap, chance);
  conds.append(numberField('抢夺 +/级', pool.conditions.lootingBoost, .01, 0, 1,
    value => { state.pools[index].conditions.lootingBoost = value; }));
  wrap.append(conds);

  const table = document.createElement('div');
  table.className = 'entries';
  pool.entries.forEach((entry, position) => table.append(entryRow(entry, index, position)));
  wrap.append(table);

  const add = document.createElement('button');
  add.className = 'ghost';
  add.textContent = '＋ 条目';
  add.onclick = () => {
    state.target = { pool: index, entry: 'new' };
    renderPools();
    renderPickerState();
  };
  wrap.append(add);
  if (state.target && state.target.pool === index && state.target.entry === 'new') {
    const hint = document.createElement('p');
    hint.className = 'note';
    hint.textContent = '在右侧点一个物品，把它作为这个池的新条目。';
    wrap.append(hint);
  }
  return wrap;
}

function entryRow(entry, index, position) {
  const row = document.createElement('div');
  row.className = 'entry-row';
  row.append(itemChip(entry.item, { pool: index, entry: position }, 28));
  row.append(numberField('权重', entry.weight, 1, 1, 64, value => {
    state.pools[index].entries[position].weight = value;
  }));
  row.append(numberField('最少', entry.min, 1, 0, 64, value => {
    state.pools[index].entries[position].min = value;
    const target = state.pools[index].entries[position];
    if (target.max < value) target.max = value;
  }));
  row.append(numberField('最多', entry.max, 1, 0, 64, value => {
    state.pools[index].entries[position].max = value;
    const target = state.pools[index].entries[position];
    if (target.min > value) target.min = value;
  }));

  const looting = document.createElement('select');
  [['none', '不吃抢夺'], ['constant', '固定倍数'], ['uniform', '区间倍数']].forEach(([value, text]) => {
    const option = document.createElement('option');
    option.value = value;
    option.textContent = text;
    looting.append(option);
  });
  looting.value = entry.looting ? entry.looting.type : 'none';
  looting.onchange = () => mutate(() => {
    const target = state.pools[index].entries[position];
    if (looting.value === 'none') target.looting = null;
    else if (looting.value === 'constant') target.looting = { type: 'constant', min: 0.5, max: 0.5 };
    else target.looting = { type: 'uniform', min: 0, max: 1 };
  });
  row.append(looting);
  if (entry.looting) {
    row.append(numberField('倍数', entry.looting.min, .1, 0, 8, value => {
      const target = state.pools[index].entries[position].looting;
      target.min = value;
      if (target.type === 'constant' || target.max < value) target.max = value;
    }));
    if (entry.looting.type === 'uniform') {
      row.append(numberField('到', entry.looting.max, .1, 0, 8, value => {
        const target = state.pools[index].entries[position].looting;
        target.max = value;
        if (value < target.min) target.min = value;
      }));
    }
  }

  const remove = document.createElement('button');
  remove.textContent = '删除';
  remove.onclick = () => mutate(() => { state.pools[index].entries.splice(position, 1); });
  row.append(remove);
  return row;
}

function itemChip(itemId, target, size = 36) {
  const button = document.createElement('button');
  button.className = 'chip';
  if (state.target && state.target.pool === target.pool && state.target.entry === target.entry) {
    button.classList.add('target');
  }
  button.title = labelOf(itemId) + '\n点一下再选右侧物品即可替换';
  const icon = itemIcon(itemId, size);
  const text = document.createElement('span');
  text.textContent = labelOf(itemId);
  button.append(icon, text);
  button.onclick = () => {
    state.target = target;
    renderPools();
    renderPickerState();
  };
  return button;
}

function itemIcon(id, size) {
  const item = itemMap.get(id);
  if (!item || !item.icon) {
    const placeholder = document.createElement('span');
    placeholder.className = 'noicon';
    placeholder.textContent = '?';
    return placeholder;
  }
  const img = document.createElement('img');
  img.src = '/api/icon?id=' + encodeURIComponent(id);
  img.width = size;
  img.height = size;
  img.alt = '';
  img.loading = 'lazy';
  img.onerror = () => { img.replaceWith(Object.assign(document.createElement('span'), { className: 'noicon', textContent: '?' })); };
  return img;
}

function numberField(label, value, step, min, max, onChange) {
  const wrap = document.createElement('label');
  wrap.className = 'num';
  wrap.textContent = label;
  const input = document.createElement('input');
  input.type = 'number';
  input.step = step;
  input.min = min;
  input.max = max;
  input.value = value == null ? '' : numberText(value);
  input.onchange = () => {
    const parsed = Number(input.value);
    if (!Number.isFinite(parsed) || parsed < min || parsed > max) {
      renderPools();
      setStatus('数值超出允许范围', true);
      return;
    }
    mutate(() => onChange(parsed));
  };
  wrap.append(input);
  return wrap;
}

function mutate(action) {
  state.history.push(clone(state.pools));
  if (state.history.length > 60) state.history.shift();
  action();
  state.dirty = JSON.stringify(state.pools) !== JSON.stringify(state.original);
  renderPools();
  renderPickerState();
  setStatus(state.dirty ? '有未保存的更改' : '');
}

// ------------------------------------------------------------------ 物品选择器

function currentKind() { return $('kind').value; }

function renderParams() {
  const box = $('params');
  box.replaceChildren();
  if (currentKind() === 'helper') {
    const wrap = document.createElement('label');
    wrap.className = 'wide';
    wrap.textContent = '选择本文件里的无参 helper';
    const select = document.createElement('select');
    state.helpers.filter(helper => helper.params === 0).forEach(helper => {
      const option = document.createElement('option');
      option.value = helper.name;
      option.textContent = helper.name + '()';
      select.append(option);
    });
    wrap.append(select);
    box.append(wrap);
    $('itemGrid').hidden = true;
    const add = document.createElement('button');
    add.textContent = '添加 helper 池';
    add.onclick = () => {
      if (!select.value) return;
      mutate(() => state.pools.push({ kind: 'helper', helper: select.value }));
    };
    box.append(add);
    return;
  }
  $('itemGrid').hidden = false;
  const material = currentKind() === 'material';
  const field = (label, key, value, step, min, max) => {
    const wrap = document.createElement('label');
    wrap.textContent = label;
    const input = document.createElement('input');
    input.type = 'number';
    input.step = step;
    input.min = min;
    input.max = max;
    input.value = value;
    input.id = 'param-' + key;
    wrap.append(input);
    return wrap;
  };
  if (material) {
    box.append(field('min', 'min', 0, 1, 0, 64), field('max', 'max', 2, 1, 0, 64));
  } else if (currentKind() === 'rare') {
    box.append(field('概率', 'chance', 0.25, .01, 0, 1), field('抢夺加成', 'boost', 0.05, .01, 0, 1));
  } else {
    box.append(field('投掷', 'rolls', 1, 1, 0, 16), field('概率', 'chance', 0.25, .01, 0, 1));
  }
}

function renderPickerState() {
  const hint = $('pickerHint');
  if (!state.target) {
    hint.textContent = state.pools.length
      ? '点图标新建掉落池；点左侧物品图标可替换它。'
      : '点图标新建掉落池。';
    return;
  }
  const pool = state.pools[state.target.pool];
  const what = state.target.entry === 'new' ? '新条目'
    : state.target.entry === 'item' ? (pool ? labelOf(pool.item) : '物品')
    : pool && pool.entries[state.target.entry] ? labelOf(pool.entries[state.target.entry].item) : '物品';
  hint.innerHTML = '正在替换：<b>' + esc(what) + '</b>　<button id="cancelTarget" class="ghost">取消</button>';
  const cancel = $('cancelTarget');
  if (cancel) cancel.onclick = () => { state.target = null; renderPools(); renderPickerState(); };
}

function renderGrid() {
  const query = $('itemSearch').value.trim().toLowerCase();
  const grid = $('itemGrid');
  grid.replaceChildren();
  const rows = state.items.filter(item => !query || item.id.includes(query) || item.name.toLowerCase().includes(query));
  if (!rows.length) {
    const empty = document.createElement('div');
    empty.className = 'empty';
    empty.textContent = '没有匹配的物品';
    grid.append(empty);
    return;
  }
  for (const item of rows) {
    const cell = document.createElement('button');
    cell.className = 'cell';
    cell.title = item.name + '\n' + item.id + '\n' + item.const;
    const icon = itemIcon(item.id, 30);
    const name = document.createElement('span');
    name.textContent = item.name;
    cell.append(icon, name);
    cell.onclick = () => addItem(item.id);
    grid.append(cell);
  }
}

function addItem(itemId) {
  if (!state.current) return;
  if (state.target) {
    const { pool, entry } = state.target;
    mutate(() => {
      if (entry === 'item') state.pools[pool].item = itemId;
      else if (entry === 'new') state.pools[pool].entries.push(defaultEntry(itemId));
      else state.pools[pool].entries[entry].item = itemId;
    });
    state.target = null;
    renderPools();
    renderPickerState();
    setStatus('已替换为 ' + labelOf(itemId) + '，记得保存');
    return;
  }
  const kind = currentKind();
  if (kind === 'material') {
    const min = Math.max(0, Math.min(64, Number($('param-min').value || 0)));
    const max = Math.max(min, Math.min(64, Number($('param-max').value || 1)));
    mutate(() => state.pools.push({ kind: 'material', item: itemId, min, max }));
  } else if (kind === 'rare') {
    const chance = Math.max(0, Math.min(1, Number($('param-chance').value || 0)));
    const boost = Math.max(0, Math.min(1, Number($('param-boost').value || 0)));
    mutate(() => state.pools.push({ kind: 'rare', item: itemId, chance, boost }));
  } else {
    const rolls = Math.max(1, Math.min(16, Number($('param-rolls').value || 1)));
    const chance = Math.max(0, Math.min(1, Number($('param-chance').value || 0)));
    mutate(() => state.pools.push({
      kind: 'custom',
      rolls: { type: 'constant', min: rolls, max: rolls },
      conditions: { killedByPlayer: false, chance, lootingBoost: 0 },
      entries: [defaultEntry(itemId)],
    }));
  }
  setStatus('已加入 ' + labelOf(itemId) + '，记得保存');
}

function defaultEntry(itemId) {
  return { item: itemId, weight: 1, min: 1, max: 1, looting: null };
}

// ------------------------------------------------------------------ 产物概率

function renderGenerated() {
  const generated = state.model?.generated;
  const box = $('genTable');
  box.replaceChildren();
  $('genSource').textContent = generated?.source || '';
  if (!generated || !generated.present) {
    box.textContent = generated?.error || '还没有生成产物；先运行 runData。';
    return;
  }
  if (!generated.rows.length) {
    box.textContent = '产物里没有可估算的条目。';
    return;
  }
  const table = document.createElement('table');
  table.innerHTML = '<thead><tr><th>物品</th><th>期望 0</th><th>期望 I</th><th>期望 II</th><th>期望 III</th>'
    + '<th>≥1 (0)</th><th>≥1 (III)</th></tr></thead>';
  const tbody = document.createElement('tbody');
  const fmt = value => (value >= 100 ? value.toFixed(0) : value.toFixed(value < 10 ? 2 : 1));
  for (const row of generated.rows) {
    const tr = document.createElement('tr');
    tr.innerHTML = '<td>' + esc(itemMap.has(row.id) ? labelOf(row.id) : row.id) + '</td>'
      + row.expected.map(value => '<td>' + fmt(value) + '</td>').join('')
      + '<td>' + percent(row.once[0]) + '</td><td>' + percent(row.once[3]) + '</td>';
    tbody.append(tr);
  }
  table.append(tbody);
  box.append(table);
  const sourceIds = new Set();
  state.pools.forEach(pool => {
    if (pool.item) sourceIds.add(pool.item);
    if (pool.entries) pool.entries.forEach(entry => sourceIds.add(entry.item));
  });
  const rowsIds = new Set(generated.rows.map(row => row.id));
  const extra = [...rowsIds].filter(id => !sourceIds.has(id));
  const missing = [...sourceIds].filter(id => itemMap.has(id) && !rowsIds.has(id));
  const notes = [];
  if (extra.length) notes.push('产物里有 ' + extra.length + ' 项源码未声明（产物可能过期）');
  if (missing.length) notes.push(missing.length + ' 项尚未出现在产物里');
  if (generated.partial) notes.push('含无法静态估算的条件，数值偏保守');
  if (notes.length) {
    const note = document.createElement('p');
    note.className = 'hint';
    note.textContent = notes.join('；');
    box.append(note);
  }
}

// ------------------------------------------------------------------ 保存

async function save() {
  if (!state.current) return;
  $('save').disabled = true;
  setStatus('正在写回…');
  try {
    const result = await api('/api/save', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Workbench-Token': state.token },
      body: JSON.stringify({ id: state.current, pools: state.pools, sha: state.sha }),
    });
    state.model = result.entity;
    state.sha = result.sha;
    state.pools = result.entity.pools.map(normalizePool);
    state.original = clone(state.pools);
    state.history = [];
    state.target = null;
    state.dirty = false;
    renderEntity();
    renderPools();
    renderGenerated();
    renderPickerState();
    const data = await api('/api/state');
    state.entities = data.entities;
    state.missing = data.missing;
    renderEntities();
    renderMissing();
    setStatus('已写回 ' + result.entity.file + '（共 ' + result.lines + ' 行）。下一步：gradlew.bat runData --offline --console=plain');
  } catch (error) {
    setStatus(error.message, true);
    if (error.message.includes('已被改动')) await boot();
  } finally {
    $('save').disabled = false;
  }
}

// ------------------------------------------------------------------ 事件绑定

$('entitySearch').oninput = renderEntities;
$('itemSearch').oninput = renderGrid;
$('kind').onchange = () => { renderParams(); renderGrid(); };
$('save').onclick = save;
$('reload').onclick = boot;
$('undo').onclick = () => {
  if (!state.history.length) { setStatus('没有可撤销的步骤'); return; }
  state.pools = state.history.pop();
  state.dirty = JSON.stringify(state.pools) !== JSON.stringify(state.original);
  state.target = null;
  renderPools();
  renderPickerState();
  setStatus(state.dirty ? '有未保存的更改' : '已回到已保存状态');
};
$('reset').onclick = () => {
  state.pools = clone(state.original);
  state.history = [];
  state.target = null;
  state.dirty = false;
  renderPools();
  renderPickerState();
  setStatus('已重置为文件中的现状');
};
window.addEventListener('beforeunload', event => {
  if (state.dirty) {
    event.preventDefault();
    event.returnValue = '';
  }
});

renderParams();
renderGrid();
boot();
