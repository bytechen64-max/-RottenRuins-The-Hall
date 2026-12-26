"""Rotten Ruins 掉落表可视化编辑器。

离线、只监听回环地址的工具服务：解析 datagen 的 LootTableData.java、扫描注册表得到
物品常量与图标，让浏览器上按图标挑选并写回 Java 源码。

写回范围被刻意收紧：
- 只重写 ModEntityLoot.generate() 中针对单个实体的 this.add(...) 语句的第二个实参；
- 没改动过的掉落池直接复用原文，一个字符都不重排；
- 认不出的掉落池以原文保留（kind=raw），保存时要求原文逐字未变，绝不重写；
- 由 hostTypes()/degenerateTypes()/refactoredTypes() 批量赋予的实体，保存时先从
  批量列表里摘出，再生成独立语句（UI 会明确提示）；
- 写盘前留 .bak，tempfile + os.replace 原子替换，保留原文件的换行与 BOM；
- 不调用 Gradle、git 或任何构建，生成 JSON 仍需手动 runData。
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
import mimetypes
import os
import re
import secrets
import tempfile
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

ROOT = Path(__file__).resolve().parents[2]
WEB = Path(__file__).resolve().parent
JAVA = ROOT / 'src/main/java/org/bytechen/rottenruins'
LOOT_DEFAULT = JAVA / 'datagen/gen/LootTableData.java'
REGISTRY_FILES = {
    'RegisterItem': JAVA / 'overworld/registry/RegisterItem.java',
    'CorruptionItems': JAVA / 'overworld/registry/corruption/CorruptionItems.java',
    'RegisterBlock': JAVA / 'overworld/registry/RegisterBlock.java',
    'EntityTypeRegistry': JAVA / 'overworld/registry/EntityTypeRegistry.java',
    'CorruptionEntityTypes': JAVA / 'overworld/registry/corruption/CorruptionEntityTypes.java',
}
ASSETS = [ROOT / 'src/generated/resources/assets', ROOT / 'src/main/resources/assets']
GENERATED_LOOT = ROOT / 'src/generated/resources/data/rotten_ruins/loot_tables/entities'
TOKEN = secrets.token_urlsafe(24)
LOOT_FILE = LOOT_DEFAULT
EMPTY_PNG = base64.b64decode(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVQIHWP4z8DwHwAFgAI/ScLbtAAAAABJRU5ErkJggg==')
RESOURCE_ID = re.compile(r'^[a-z0-9_.-]+:[a-z0-9_./-]+$')
DECLARATION = re.compile(r'static\s+final\s+RegistryObject<')
CALL_ID = re.compile(r'\w+\(\s*"([a-z0-9_]+)"')
FIRST_ARG = re.compile(r'([A-Za-z_]\w*)\.([A-Za-z_]\w*)\.get\(\)')
POOL_CALL = '.withPool('


# --------------------------------------------------------------------------- 文本工具

def read_text(path):
    """读 Java 源码，返回 (文本, 是否有 BOM)。"""
    raw = Path(path).read_bytes()
    bom = raw.startswith(b'\xef\xbb\xbf')
    return raw.decode('utf-8-sig'), bom


def write_atomic(path, text, bom=False):
    path = Path(path)
    data = (b'\xef\xbb\xbf' + text.encode('utf-8')) if bom else text.encode('utf-8')
    if path.exists():
        path.with_suffix(path.suffix + '.bak').write_bytes(path.read_bytes())
    fd, temp = tempfile.mkstemp(dir=str(path.parent), suffix='.tmp')
    try:
        with os.fdopen(fd, 'wb') as handle:
            handle.write(data)
        os.replace(temp, path)
    finally:
        if os.path.exists(temp):
            os.unlink(temp)


def skip_literal(text, index):
    """跳过字符串/字符字面量或注释，返回下一个扫描位置。"""
    char = text[index]
    if char in '"\'':
        i = index + 1
        while i < len(text):
            if text[i] == '\\':
                i += 2
                continue
            if text[i] == char:
                return i + 1
            i += 1
        return len(text)
    if text.startswith('//', index):
        end = text.find('\n', index)
        return len(text) if end < 0 else end
    if text.startswith('/*', index):
        end = text.find('*/', index)
        return len(text) if end < 0 else end + 2
    return index + 1


def is_literal_start(text, index):
    return text[index] in '"\'' or text.startswith(('//', '/*'), index)


def match_close(text, open_index, opener='(', closer=')'):
    """返回与 open_index 处括号配对的闭括号下标，找不到返回 -1。"""
    depth = 0
    i = open_index
    while i < len(text):
        if is_literal_start(text, i):
            i = skip_literal(text, i)
            continue
        char = text[i]
        if char == opener:
            depth += 1
        elif char == closer:
            depth -= 1
            if depth == 0:
                return i
        i += 1
    return -1


def top_level_args(text, start, end):
    """把 [start,end) 里的顶层逗号切开，返回参数区间列表。"""
    spans, depth, last = [], 0, start
    i = start
    while i < end:
        if is_literal_start(text, i):
            i = skip_literal(text, i)
            continue
        char = text[i]
        if char in '([{':
            depth += 1
        elif char in ')]}':
            depth -= 1
        elif char == ',' and depth == 0:
            spans.append((last, i))
            last = i + 1
        i += 1
    spans.append((last, end))
    return spans


# --------------------------------------------------------------------------- 注册表扫描

def scan_registry(class_name, path):
    """扫描 `X = ITEMS.register("id", ...)` / `X = helper("id", ...)` 声明。"""
    found = {}
    if not path.is_file():
        return found
    text, _ = read_text(path)
    for match in DECLARATION.finditer(text):
        end = text.find(';', match.end())
        if end < 0:
            continue
        chunk = text[match.end():end]
        field = re.search(r'([A-Za-z_]\w*)\s*=', chunk)
        name = CALL_ID.search(chunk)
        if not field or not name:
            continue
        identifier = 'rotten_ruins:' + name.group(1)
        found[identifier] = {
            'id': identifier,
            'field': field.group(1),
            'class': class_name,
            'const': class_name + '.' + field.group(1),
        }
    return found


def registry():
    items, entities = {}, {}
    for class_name in ('RegisterItem', 'CorruptionItems', 'RegisterBlock'):
        items.update(scan_registry(class_name, REGISTRY_FILES[class_name]))
    for class_name in ('EntityTypeRegistry', 'CorruptionEntityTypes'):
        entities.update(scan_registry(class_name, REGISTRY_FILES[class_name]))
    return items, entities


def translations():
    table = {}
    for root in reversed(ASSETS):
        for path in root.glob('*/lang/zh_cn.json'):
            try:
                table.update(json.loads(path.read_text(encoding='utf-8-sig')))
            except (OSError, ValueError):
                continue
    return table


def clean_label(text):
    text = re.sub(r'§[0-9a-fk-or]', '', text or '')
    text = re.sub(r'\[/?rrs:[^\]]*\]', '', text)
    return text.strip()


def label_for(table, namespace, path_name, prefix='item'):
    return (clean_label(table.get(prefix + '.' + namespace + '.' + path_name))
            or clean_label(table.get('block.' + namespace + '.' + path_name))
            or path_name)


# --------------------------------------------------------------------------- 图标解析

def model_json(identifier):
    namespace, name = identifier.split(':', 1)
    for root in ASSETS:
        path = root / namespace / 'models' / (name + '.json')
        if path.is_file():
            try:
                return json.loads(path.read_text(encoding='utf-8-sig'))
            except ValueError:
                return {}
    return None


def resolve_model(identifier, textures=None, seen=None):
    """合并父模型链的 textures（父模型缺失时跳过，原版父模型不在本地）。"""
    textures = {} if textures is None else textures
    seen = set() if seen is None else seen
    if identifier in seen:
        return textures
    seen.add(identifier)
    model = model_json(identifier)
    if not model:
        return textures
    parent = model.get('parent')
    if parent and not str(parent).startswith('builtin/'):
        resolve_model(parent, textures, seen)
    for key, value in (model.get('textures') or {}).items():
        textures.setdefault(key, value)
    return textures


def texture_path(identifier):
    namespace, name = identifier.split(':', 1)
    for root in ASSETS:
        path = root / namespace / 'textures' / (name + '.png')
        if path.is_file():
            return path
    return None


def item_icon(item_id):
    namespace, name = item_id.split(':', 1)
    direct = texture_path(namespace + ':item/' + name)
    if direct:
        return direct
    textures = resolve_model(namespace + ':item/' + name)
    ref = textures.get('layer0') or next(iter(textures.values()), None)
    seen = set()
    while isinstance(ref, str) and ref.startswith('#'):
        if ref in seen:
            return None
        seen.add(ref)
        ref = textures.get(ref[1:])
    if isinstance(ref, str) and ':' in ref:
        return texture_path(ref)
    return None


# --------------------------------------------------------------------------- 掉落池模型
#
# 界面与内部共用的池形态：
#   material {expr|item, min, max}
#   rare     {expr|item, chance, boost}     chance=None 表示沿用 rareDrop(X) 的默认概率
#   helper   {helper}
#   custom   {rolls:{type,min,max}, conditions:{killedByPlayer,chance,lootingBoost},
#             entries:[{expr|item, weight, min, max, looting:{type,min,max}|None}]}
#   raw      {text}                         认不出的原文，只读

def parse_number_provider(expr):
    """ConstantValue.exactly / UniformGenerator.between → {type,min,max}。"""
    expr = expr.strip()
    match = re.fullmatch(r'ConstantValue\.exactly\(\s*(-?[\d.]+)[fF]?\s*\)', expr)
    if match:
        value = float(match.group(1))
        return {'type': 'constant', 'min': value, 'max': value}
    match = re.fullmatch(r'UniformGenerator\.between\(\s*(-?[\d.]+)[fF]?\s*,\s*(-?[\d.]+)[fF]?\s*\)', expr)
    if match:
        return {'type': 'uniform', 'min': float(match.group(1)), 'max': float(match.group(2))}
    return None


def split_calls(text, start, end, names):
    """拆出顶层的 .name(...) 调用；遇到不认识的方法名返回 None（整池按原文处理）。"""
    calls, cursor, i, depth = [], start, start, 0
    while i < end:
        if is_literal_start(text, i):
            i = skip_literal(text, i)
            continue
        char = text[i]
        if char in '([':
            depth += 1
        elif char in ')]':
            depth -= 1
        elif depth == 0 and char == '.':
            match = re.match(r'\.(\w+)\s*\(', text[i:])
            if match:
                if match.group(1) not in names:
                    return None
                open_index = i + match.end() - 1
                close = match_close(text, open_index)
                if close < 0 or close > end:
                    return None
                calls.append({'name': match.group(1), 'args': text[open_index + 1:close],
                              'text': text[i:close + 1], 'start': i, 'end': close + 1})
                i = close + 1
                cursor = i
                continue
        i += 1
    base = text[start:calls[0]['start']] if calls else text[start:end]
    tail = text[cursor:end] if calls else ''
    return base, calls, tail


PREDICATES = 'net.minecraft.world.level.storage.loot.predicates.'


def unqualified(expr):
    """去掉 `net.minecraft....` 前缀，保留 `类名.方法(...)`。"""
    return re.sub(r'^(?:[a-z]\w*\.)+', '', expr.strip())


def qualify(class_name, imports):
    """文件已 import 就用短名，否则写全限定名（与原文件里 death_hunter 的写法一致）。"""
    return class_name if any(item.endswith('.' + class_name) for item in imports) else PREDICATES + class_name


def parse_condition(expr):
    expr = unqualified(expr)
    if re.fullmatch(r'LootItemKilledByPlayerCondition\.killedByPlayer\(\s*\)', expr):
        return {'killedByPlayer': True}
    match = re.fullmatch(r'LootItemRandomChanceCondition\.randomChance\(\s*([\d.]+)[fF]?\s*\)', expr)
    if match:
        return {'chance': float(match.group(1))}
    match = re.fullmatch(r'LootItemRandomChanceWithLootingCondition\.randomChanceAndLootingBoost'
                         r'\(\s*([\d.]+)[fF]?\s*,\s*([\d.]+)[fF]?\s*\)', expr)
    if match:
        return {'chance': float(match.group(1)), 'lootingBoost': float(match.group(2))}
    return None


def parse_entry(expr):
    """LootItem.lootTableItem(X) 及其 .setWeight/.apply 链。"""
    expr = expr.strip()
    head = re.match(r'LootItem\.lootTableItem\(', expr)
    if not head:
        return None
    open_index = head.end() - 1
    close = match_close(expr, open_index)
    if close < 0:
        return None
    entry = {'expr': expr[open_index + 1:close].strip(), 'weight': 1,
             'min': 1.0, 'max': 1.0, 'looting': None}
    parsed = split_calls(expr, close + 1, len(expr), {'setWeight', 'apply'})
    if parsed is None:
        return None
    base, calls, tail = parsed
    if base.strip() or tail.strip():
        return None
    for call in calls:
        argument = call['args'].strip()
        if call['name'] == 'setWeight':
            if not re.fullmatch(r'\d+', argument):
                return None
            entry['weight'] = int(argument)
            continue
        match = re.fullmatch(r'SetItemCountFunction\.setCount\((.+)\)', argument, re.S)
        if match:
            provider = parse_number_provider(match.group(1))
            if provider is None:
                return None
            entry['min'], entry['max'] = provider['min'], provider['max']
            continue
        match = re.fullmatch(r'LootingEnchantFunction\.lootingMultiplier\((.+)\)', argument, re.S)
        if match:
            provider = parse_number_provider(match.group(1))
            if provider is None:
                return None
            entry['looting'] = provider
            continue
        return None
    return entry


def parse_chain(inner):
    """LootPool.lootPool() 链 → 结构化池；认不出就返回 None。"""
    text = inner.strip()
    if not text.startswith('LootPool.lootPool()'):
        return None
    parsed = split_calls(text, len('LootPool.lootPool()'), len(text), {'setRolls', 'when', 'add'})
    if parsed is None:
        return None
    base, calls, tail = parsed
    if base.strip() or tail.strip():
        return None
    pool = {'kind': 'custom', 'rolls': {'type': 'constant', 'min': 1.0, 'max': 1.0},
            'conditions': {'killedByPlayer': False, 'chance': None, 'lootingBoost': 0.0},
            'entries': []}
    for call in calls:
        if call['name'] == 'setRolls':
            provider = parse_number_provider(call['args'])
            if provider is None:
                return None
            pool['rolls'] = provider
        elif call['name'] == 'when':
            condition = parse_condition(call['args'])
            if condition is None:
                return None
            pool['conditions'].update(condition)
        else:
            entry = parse_entry(call['args'])
            if entry is None:
                return None
            pool['entries'].append(entry)
    return pool if pool['entries'] else None


def parse_pool(inner, helpers):
    """把一个 .withPool(...) 的内层文本解析成池模型。"""
    inner = inner.strip()
    item = re.match(r'^materialDrop\(\s*(.+?)\s*,\s*(-?\d+)\s*,\s*(-?\d+)\s*\)$', inner, re.S)
    if item:
        return {'kind': 'material', 'expr': item.group(1),
                'min': int(item.group(2)), 'max': int(item.group(3))}
    rare = re.match(r'^rareDrop\(\s*(.+?)\s*\)$', inner, re.S)
    if rare and ', ' not in rare.group(1):
        return {'kind': 'rare', 'expr': rare.group(1), 'chance': None, 'boost': None}
    rare = re.match(r'^rareDrop\(\s*(.+?)\s*,\s*([\d.]+)[fF]?\s*,\s*([\d.]+)[fF]?\s*\)$', inner, re.S)
    if rare:
        return {'kind': 'rare', 'expr': rare.group(1),
                'chance': float(rare.group(2)), 'boost': float(rare.group(3))}
    helper = re.match(r'^([A-Za-z_]\w*)\(\)$', inner)
    if helper and helper.group(1) in helpers:
        return {'kind': 'helper', 'helper': helper.group(1)}
    chain = parse_chain(inner)
    if chain:
        return chain
    return {'kind': 'raw'}


# --------------------------------------------------------------------------- LootTableData 解析

def scan_helpers(text):
    """发现类里的私有 builder，作为编辑器调色板的候选。"""
    helpers = {}
    for match in re.finditer(r'static\s+(LootPool\.Builder|LootTable\.Builder)\s+(\w+)\s*\(([^)]*)\)', text):
        params = [p.strip() for p in match.group(3).split(',') if p.strip()]
        helpers[match.group(2)] = {'name': match.group(2), 'returns': match.group(1),
                                   'params': len(params)}
    return helpers


def scan_statements(text, body_start, body_end):
    statements = []
    for match in re.finditer(r'\bthis\.add\(', text[body_start:body_end]):
        add_open = body_start + match.end() - 1
        add_close = match_close(text, add_open)
        if add_close < 0 or add_close > body_end:
            continue
        spans = top_level_args(text, add_open + 1, add_close)
        if len(spans) < 2:
            continue
        first = text[spans[0][0]:spans[0][1]].strip()
        entity = FIRST_ARG.fullmatch(first)
        if not entity:
            continue  # forEach 的 lambda：this.add(type, hostDrops())
        arg2_start, arg2_end = spans[1]
        while arg2_start < arg2_end and text[arg2_start].isspace():
            arg2_start += 1
        while arg2_end > arg2_start and text[arg2_end - 1].isspace():
            arg2_end -= 1
        base, segments, tail = split_pools(text, arg2_start, arg2_end)
        statements.append({
            'class': entity.group(1), 'field': entity.group(2),
            'stmt_start': body_start + match.start(),
            'stmt_end': add_close + 1,
            'arg_open': add_open, 'arg_close': add_close,
            'arg2_start': arg2_start, 'arg2_end': arg2_end,
            'base': base, 'segments': segments, 'tail': tail,
        })
    return statements


def split_pools(text, start, end):
    """把参数拆成 base / [.withPool(...)] 段，保留段间的原始空白。"""
    segments, cursor, i, depth = [], start, start, 0
    while i < end:
        if is_literal_start(text, i):
            i = skip_literal(text, i)
            continue
        char = text[i]
        if char in '([':
            depth += 1
        elif char in ')]':
            depth -= 1
        elif depth == 0 and text.startswith(POOL_CALL, i):
            close = match_close(text, i + len(POOL_CALL) - 1)
            if close < 0:
                break
            segments.append({'lead': text[cursor:i], 'text': text[i:close + 1],
                             'start': i, 'end': close + 1,
                             'value': parse_pool(text[i + len(POOL_CALL):close], {})})
            i = close + 1
            cursor = i
            continue
        i += 1
    base = text[start:segments[0]['start']] if segments else text[start:end]
    if segments:
        segments[0]['lead'] = ''
    tail = text[cursor:end] if segments else ''
    return base, segments, tail


def scan_batches(text, body_start, body_end):
    """识别 xxxTypes().forEach(type -> this.add(type, yyyDrops())); 批量赋值。"""
    batches = []
    pattern = re.compile(r'([A-Za-z_]\w*)\(\s*\)\s*\.forEach\(\s*type\s*->\s*this\.add\(\s*type\s*,\s*'
                         r'([A-Za-z_]\w*)\(\s*\)\s*\)\s*\)\s*;', re.S)
    for match in pattern.finditer(text, body_start, body_end):
        batch = {'method': match.group(1), 'helper': match.group(2),
                 'start': match.start(), 'end': match.end(), 'entities': []}
        body = method_body(text, batch['method'])
        if body:
            for ref in re.finditer(r'([A-Za-z_]\w*)\.(\w+)\.get\(\)', body[1]):
                batch['entities'].append(ref.group(1) + '.' + ref.group(2))
        batches.append(batch)
    return batches


def method_body(text, name):
    match = re.search(r'\b' + re.escape(name) + r'\s*\(\s*\)\s*\{', text)
    if not match:
        return None
    open_index = match.end() - 1
    close_index = match_close(text, open_index, '{', '}')
    if close_index < 0:
        return None
    return (open_index + 1, text[open_index + 1:close_index])


def resolve_expr(expr, items, entities):
    """把 Java 表达式映射回资源 ID。"""
    expr = expr.strip()
    ref = re.fullmatch(r'([A-Za-z_]\w*)\.([A-Za-z_]\w*)\.get\(\)', expr)
    if ref:
        const = ref.group(1) + '.' + ref.group(2)
        for table in (items, entities):
            for identifier, entry in table.items():
                if entry['const'] == const:
                    return identifier
    return None


def parse_loot(text):
    """解析出语句、批量、helper；偏移全部相对整份文件。"""
    helpers = scan_helpers(text)
    generate = re.search(r'public\s+void\s+generate\s*\(\s*\)\s*\{', text)
    if not generate:
        raise ValueError('LootTableData.java 里找不到 ModEntityLoot.generate()')
    body_start = generate.end() - 1
    body_end = match_close(text, body_start, '{', '}')
    if body_end < 0:
        raise ValueError('generate() 花括号不配对')
    statements = scan_statements(text, body_start + 1, body_end)
    batches = scan_batches(text, body_start + 1, body_end)
    for statement in statements:
        for segment in statement['segments']:
            segment['value'] = parse_pool(segment['text'][len(POOL_CALL):-1], helpers)
    return {'helpers': helpers, 'statements': statements, 'batches': batches,
            'body_start': body_start, 'body_end': body_end}


def known_entity_types(text):
    """收集 getKnownEntityTypes() 里显式登记的实体常量。"""
    body = method_body(text, 'getKnownEntityTypes')
    names = set()
    if not body:
        return names
    for ref in re.finditer(r'([A-Za-z_]\w*)\.(\w+)\.get\(\)', body[1]):
        names.add(ref.group(1) + '.' + ref.group(2))
    return names


# --------------------------------------------------------------------------- 生成产物的概率估算

def number_range(value):
    if isinstance(value, bool) or value is None:
        return None
    if isinstance(value, (int, float)):
        return float(value), float(value)
    if isinstance(value, dict):
        kind = str(value.get('type', ''))
        if kind.endswith('constant'):
            return float(value.get('value', 0)), float(value.get('value', 0))
        if kind.endswith('uniform'):
            return float(value.get('min', 0)), float(value.get('max', 0))
        if kind.endswith('binomial'):
            n = float(value.get('n', 1))
            p = float(value.get('p', 0))
            return n * p, n * p
    return None


def condition_chance(conditions, looting):
    chance = 1.0
    for condition in conditions or []:
        kind = str(condition.get('condition', ''))
        if kind.endswith('random_chance_with_looting'):
            chance *= min(1.0, max(0.0, float(condition.get('chance', 0))
                                    + float(condition.get('looting_multiplier', 0)) * looting))
        elif kind.endswith('killed_by_player'):
            continue
        elif kind.endswith('random_chance'):
            chance *= min(1.0, max(0.0, float(condition.get('chance', 0))))
        else:
            return None
    return chance


def entry_stats(entry, looting):
    count = 1.0
    for function in entry.get('functions') or []:
        kind = str(function.get('function', ''))
        if kind.endswith('set_count'):
            span = number_range(function.get('count'))
            if span is None:
                return None
            count = (span[0] + span[1]) / 2
        elif kind.endswith('looting_enchant'):
            span = number_range(function.get('count', 1))
            if span is None:
                return None
            count += (span[0] + span[1]) / 2 * looting
        else:
            return None
    return count


def generated_stats(entity_id):
    name = entity_id.split(':', 1)[1]
    path = GENERATED_LOOT / (name + '.json')
    if not path.is_file():
        return {'present': False}
    try:
        table = json.loads(path.read_text(encoding='utf-8-sig'))
    except ValueError:
        return {'present': False, 'error': 'JSON 解析失败'}
    rows, partial = {}, False
    for pool in table.get('pools') or []:
        rolls = number_range(pool.get('rolls', 1)) or (1.0, 1.0)
        bonus = number_range(pool.get('bonus_rolls', 0)) or (0.0, 0.0)
        entries = [e for e in pool.get('entries') or [] if e.get('type') == 'minecraft:item']
        if len(entries) != len(pool.get('entries') or []):
            partial = True
        weights = [float(e.get('weight', 1)) for e in entries] or [1.0]
        total = sum(weights) or 1.0
        average_rolls = (rolls[0] + rolls[1]) / 2 + (bonus[0] + bonus[1]) / 2
        for looting in range(4):
            chance = condition_chance(pool.get('conditions'), looting)
            if chance is None:
                partial = True
                continue
            for entry, weight in zip(entries, weights):
                count = entry_stats(entry, looting)
                if count is None:
                    partial = True
                    continue
                share = weight / total * chance
                row = rows.setdefault(entry.get('name', '?'), {'expected': [0.0] * 4, 'once': [0.0] * 4})
                row['expected'][looting] += average_rolls * share * count
                if share >= 1.0:
                    row['once'][looting] = 1.0
                else:
                    row['once'][looting] = 1 - (1 - row['once'][looting]) * (1 - share) ** average_rolls
    return {'present': True, 'partial': partial,
            'rows': [{'id': key, **value} for key, value in sorted(rows.items())],
            'source': str(path.relative_to(ROOT))}


# --------------------------------------------------------------------------- 写回

def float_literal(value):
    text = ('%.4f' % float(value)).rstrip('0').rstrip('.')
    if '.' not in text:
        text += '.0'
    return text + 'F'


def number_literal(value, force_float=False):
    """整数就写整数，其余保留小数并加 f（与原文件 UniformGenerator.between(0.0f, 2.0f) 一致）。"""
    value = float(value)
    if not force_float and abs(value - round(value)) < 1e-9:
        return str(int(round(value)))
    text = ('%.4f' % value).rstrip('0').rstrip('.')
    if '.' not in text:
        text += '.0'
    return text + 'f'


def render_provider(provider):
    if provider['type'] == 'constant':
        return 'ConstantValue.exactly(%s)' % number_literal(provider['min'])
    return 'UniformGenerator.between(%s, %s)' % (number_literal(provider['min'], True),
                                                 number_literal(provider['max'], True))


def count_provider(low, high):
    kind = 'constant' if abs(float(low) - float(high)) < 1e-9 else 'uniform'
    return {'type': kind, 'min': float(low), 'max': float(high)}


def render_pool(pool, eol, imports=()):
    """内部池 → `.withPool(...)` 文本；多行部分用 {I8} 占位缩进。"""
    kind = pool['kind']
    if kind == 'raw':
        return pool['text']
    if kind == 'helper':
        return '.withPool(' + pool['helper'] + '())'
    if kind == 'material':
        return '.withPool(materialDrop(' + pool['expr'] + ', %d, %d))' % (pool['min'], pool['max'])
    if kind == 'rare':
        if pool['chance'] is None:
            return '.withPool(rareDrop(' + pool['expr'] + '))'
        return '.withPool(rareDrop(' + pool['expr'] + ', %s, %s))' % (
            float_literal(pool['chance']), float_literal(pool['boost']))
    text = '.withPool(LootPool.lootPool().setRolls(%s)' % render_provider(pool['rolls'])
    conditions = pool['conditions']
    if conditions['killedByPlayer']:
        text += eol + '{I8}.when(%s.killedByPlayer())' % qualify('LootItemKilledByPlayerCondition', imports)
    if conditions['chance'] is not None:
        if conditions['lootingBoost']:
            text += eol + '{I8}.when(%s.randomChanceAndLootingBoost(%s, %s))' % (
                qualify('LootItemRandomChanceWithLootingCondition', imports),
                float_literal(conditions['chance']), float_literal(conditions['lootingBoost']))
        else:
            text += eol + '{I8}.when(%s.randomChance(%s))' % (
                qualify('LootItemRandomChanceCondition', imports),
                float_literal(conditions['chance']))
    for entry in pool['entries']:
        parts = ['{I8}.add(LootItem.lootTableItem(%s)' % entry['expr']]
        if entry['weight'] != 1:
            parts[0] += '.setWeight(%d)' % entry['weight']
        functions = []
        if not (abs(entry['min'] - 1) < 1e-9 and abs(entry['max'] - 1) < 1e-9):
            functions.append('.apply(SetItemCountFunction.setCount(%s))'
                             % render_provider(count_provider(entry['min'], entry['max'])))
        if entry['looting']:
            functions.append('.apply(LootingEnchantFunction.lootingMultiplier(%s))'
                             % render_provider(entry['looting']))
        for function in functions:
            parts.append('{I16}' + function)
        parts[-1] += ')'
        text += ''.join(eol + part for part in parts)
    # 手写风格：.withPool(...) 的右括号单独一行，与 .withPool( 同缩进
    return text + eol + '{I0})'


def validate_provider(provider, label, low, high):
    kind = str(provider.get('type', 'constant'))
    if kind not in ('constant', 'uniform'):
        raise ValueError(label + '的类型不合法')
    first = float(provider.get('min', 0))
    second = float(provider.get('max', first))
    if kind == 'constant':
        second = first
    if not (low <= first <= high and low <= second <= high and first <= second):
        raise ValueError('%s必须是 %g..%g 且下限不大于上限' % (label, low, high))
    return {'type': kind, 'min': first, 'max': second}


def resolve_item_expr(identifier, items):
    if not RESOURCE_ID.fullmatch(str(identifier or '')):
        raise ValueError('物品 ID 不合法: ' + str(identifier))
    entry = items.get(identifier)
    if not entry:
        raise ValueError('注册表里没有这个物品: ' + identifier)
    return entry['const'] + '.get()'


def to_internal(pool, items, helpers):
    """界面池 → 内部池（把物品 ID 换回 Java 常量表达式）。"""
    kind = pool.get('kind')
    if kind == 'raw':
        text = str(pool.get('text', ''))
        if not text.startswith(POOL_CALL) or not text.endswith(')'):
            raise ValueError('原始池文本不合法')
        return {'kind': 'raw', 'text': text}
    if kind == 'helper':
        name = str(pool.get('helper') or pool.get('name') or '')
        if name not in helpers:
            raise ValueError('没有这个无参 helper: ' + name)
        return {'kind': 'helper', 'helper': name}
    if kind == 'material':
        expr = resolve_item_expr(pool.get('item'), items)
        low, high = int(pool.get('min', 0)), int(pool.get('max', 1))
        if not (0 <= low <= high <= 64):
            raise ValueError('数量区间必须是 0 ≤ min ≤ max ≤ 64')
        return {'kind': 'material', 'expr': expr, 'min': low, 'max': high}
    if kind == 'rare':
        expr = resolve_item_expr(pool.get('item'), items)
        if pool.get('chance') is None:
            return {'kind': 'rare', 'expr': expr, 'chance': None, 'boost': None}
        chance, boost = float(pool['chance']), float(pool.get('boost') or 0)
        if not (0 <= chance <= 1 and 0 <= boost <= 1):
            raise ValueError('概率与抢夺加成必须在 0..1')
        return {'kind': 'rare', 'expr': expr, 'chance': chance, 'boost': boost}
    if kind != 'custom':
        raise ValueError('未知的掉落池类型: ' + str(kind))
    rolls = validate_provider(pool.get('rolls') or {'type': 'constant', 'min': 1, 'max': 1}, '投掷次数', 0, 16)
    source = pool.get('conditions') or {}
    chance = source.get('chance')
    conditions = {'killedByPlayer': bool(source.get('killedByPlayer')),
                  'chance': None if chance is None else float(chance),
                  'lootingBoost': float(source.get('lootingBoost') or 0)}
    if conditions['chance'] is not None and not 0 <= conditions['chance'] <= 1:
        raise ValueError('概率必须在 0..1')
    if not 0 <= conditions['lootingBoost'] <= 1:
        raise ValueError('每级抢夺加成必须在 0..1')
    entries = []
    for entry in pool.get('entries') or []:
        expr = resolve_item_expr(entry.get('item'), items)
        weight = int(entry.get('weight', 1))
        if not 1 <= weight <= 64:
            raise ValueError('权重必须是 1..64')
        low, high = float(entry.get('min', 1)), float(entry.get('max', 1))
        if not (0 <= low <= high <= 64):
            raise ValueError('条目数量必须是 0 ≤ min ≤ max ≤ 64')
        looting = entry.get('looting')
        if looting:
            looting = validate_provider(looting, '抢夺倍数', 0, 8)
        entries.append({'expr': expr, 'weight': weight, 'min': low, 'max': high, 'looting': looting})
    if not 1 <= len(entries) <= 16:
        raise ValueError('自定义池需要 1..16 个条目')
    return {'kind': 'custom', 'rolls': rolls, 'conditions': conditions, 'entries': entries}


def same_pool(left, right):
    """结构化比较，用来决定是否复用原文（保持没动过的池逐字不变）。"""
    def canon(pool):
        kind = pool['kind']
        if kind == 'material':
            return ('material', pool['expr'], pool['min'], pool['max'])
        if kind == 'rare':
            return ('rare', pool['expr'], pool['chance'], pool['boost'])
        if kind == 'helper':
            return ('helper', pool['helper'])
        if kind == 'raw':
            return ('raw', pool['text'])
        return ('custom', pool['rolls']['type'], float(pool['rolls']['min']), float(pool['rolls']['max']),
                pool['conditions']['killedByPlayer'],
                None if pool['conditions']['chance'] is None else float(pool['conditions']['chance']),
                float(pool['conditions']['lootingBoost']),
                tuple((entry['expr'], entry['weight'], float(entry['min']), float(entry['max']),
                       None if not entry['looting'] else (entry['looting']['type'],
                                                          float(entry['looting']['min']),
                                                          float(entry['looting']['max'])))
                      for entry in pool['entries']))
    return canon(left) == canon(right)


def continuation_lead(text, statement):
    eol = '\r\n' if '\r\n' in text else '\n'
    for segment in reversed(statement['segments']):
        lead = segment['lead']
        if '\n' in lead:
            return eol + lead.rsplit('\n', 1)[1]
    line_start = text.rfind('\n', 0, statement['stmt_start']) + 1
    column = statement['stmt_start'] - line_start
    return eol + ' ' * (column + 8)


def rebuild(text, statement, pools, items, helpers):
    """按新的池列表重建语句的第二个实参文本。"""
    lead = continuation_lead(text, statement)
    eol = '\r\n' if '\r\n' in text else '\n'
    own = lead.rsplit('\n', 1)[1]
    inner_indent = own + ' ' * 8
    deeper_indent = inner_indent + ' ' * 8
    originals = statement['segments']
    known_text = {segment['text'] for segment in originals}
    imports = set(re.findall(r'^import\s+([\w.]+);', text, re.M))
    used, parts = set(), []
    for pool in pools:
        internal = to_internal(pool, items, helpers)
        if internal['kind'] == 'raw':
            if internal['text'] not in known_text:
                raise ValueError('未识别的掉落池只能原样保留或整段删除')
            parts.append(internal['text'])
            continue
        reused = None
        for index, segment in enumerate(originals):
            if index not in used and same_pool(internal, segment['value']):
                used.add(index)
                reused = segment['text']
                break
        parts.append(reused if reused is not None else render_pool(internal, eol, imports))
    out = statement['base']
    for index, part in enumerate(parts):
        out += (originals[index]['lead'] if index < len(originals) else lead)
        out += (part.replace('{I16}', deeper_indent)
                     .replace('{I8}', inner_indent)
                     .replace('{I0}', own))
    return out + statement['tail']


def remove_from_batch(text, method, const, eol):
    """把实体从批量 Stream.of(...) 里摘掉，保持缩进与语法有效。"""
    span = method_body(text, method)
    if span is None:
        raise ValueError('找不到批量方法 ' + method)
    start, body = span
    end = start + len(body)
    with_comma = re.compile(r'[ \t]*' + re.escape(const) + r'\.get\(\s*\)\s*,[ \t]*')
    match = with_comma.search(text, start, end)
    if match:
        indent = re.match(r'[ \t]*', text[match.start():]).group(0)
        cut = text[:match.start()] + indent + text[match.end():]
    else:
        without_comma = re.compile(r',\s*' + re.escape(const) + r'\.get\(\s*\)\s*')
        match = without_comma.search(text, start, end)
        if not match:
            raise ValueError('无法从批量列表里摘出 ' + const)
        cut = text[:match.start()] + text[match.end():]
    # 删除元素后可能留下只含空白的行，收掉它
    span = method_body(cut, method)
    if span:
        head, body = span
        cleaned = re.sub(r'(\r?\n)[ \t]*(\r?\n)', r'\1', body)
        cut = cut[:head] + cleaned + cut[head + len(body):]
    return cut


def save_entity(entity_id, pools, expected_sha):
    text, bom = read_text(LOOT_FILE)
    if hashlib.sha256(text.encode('utf-8')).hexdigest() != expected_sha:
        raise RuntimeError('LootTableData.java 已被改动，请刷新页面后重试')
    parsed = parse_loot(text)
    items, entities = registry()
    const = entity_entry(entity_id, entities)
    if const is None:
        raise ValueError('注册表里没有这个实体: ' + entity_id)
    statement = next((s for s in parsed['statements']
                      if s['class'] + '.' + s['field'] == const['const']), None)
    eol = '\r\n' if '\r\n' in text else '\n'
    if statement is not None:
        body = rebuild(text, statement, pools, items, parsed['helpers'])
        text = text[:statement['arg2_start']] + body + text[statement['arg2_end']:]
    else:
        batch = next((b for b in parsed['batches'] if const['const'] in b['entities']), None)
        if batch is None:
            raise ValueError('该实体既没有独立语句也不在批量列表里')
        indent = statement_indent(text, batch['start'])
        skeleton = {'base': batch['helper'] + '()', 'segments': [], 'tail': '',
                    'stmt_start': batch['start']}
        body = rebuild(text, skeleton, pools, items, parsed['helpers'])
        text = remove_from_batch(text, batch['method'], const['const'], eol)
        # 摘出后重新定位批量语句，避免偏移失效
        fresh = next((b for b in parse_loot(text)['batches'] if b['helper'] == batch['helper']), None)
        if fresh is None:
            raise ValueError('摘出批量后找不到对应 forEach 语句')
        add = (eol + ' ' * indent + 'this.add(' + const['const'] + '.get(), ' + body + ');')
        text = text[:fresh['end']] + add + text[fresh['end']:]
    write_atomic(LOOT_FILE, text, bom)
    return text


def statement_indent(text, index):
    line_start = text.rfind('\n', 0, index) + 1
    line = text[line_start:index]
    return len(line) - len(line.lstrip(' '))


def entity_entry(entity_id, entities):
    return entities.get(entity_id)


# --------------------------------------------------------------------------- 模型组装

def helper_line(text, name):
    match = re.search(r'static\s+(?:LootPool|LootTable)\.Builder\s+' + re.escape(name) + r'\s*\(', text)
    return text.count('\n', 0, match.start()) + 1 if match else None


def pool_payload(value, text, items, entities, lang, helpers_by_name):
    """内部池 → 界面池；有认不出的成分就降级成 raw（只读原文）。"""
    def label(identifier):
        return label_for(lang, *identifier.split(':', 1)) if identifier else None

    kind = value['kind']
    if kind == 'raw':
        return {'kind': 'raw', 'text': text, 'editable': False}
    if kind == 'helper':
        return {'kind': 'helper', 'helper': value['helper'], 'text': text, 'editable': False,
                'defLine': helper_line(text, value['helper']),
                'returns': helpers_by_name.get(value['helper'], {}).get('returns')}
    if kind in ('material', 'rare'):
        item_id = resolve_expr(value['expr'], items, entities)
        if not item_id or item_id not in items:
            return {'kind': 'raw', 'text': text, 'editable': False}
        pool = {'kind': kind, 'item': item_id, 'itemLabel': label(item_id),
                'text': text, 'editable': True}
        if kind == 'material':
            pool.update({'min': value['min'], 'max': value['max']})
        else:
            pool.update({'chance': value['chance'], 'boost': value['boost']})
        return pool
    entries = []
    for entry in value['entries']:
        item_id = resolve_expr(entry['expr'], items, entities)
        if not item_id or item_id not in items:
            return {'kind': 'raw', 'text': text, 'editable': False}
        entries.append({'item': item_id, 'itemLabel': label(item_id), 'weight': entry['weight'],
                        'min': entry['min'], 'max': entry['max'], 'looting': entry['looting']})
    return {'kind': 'custom', 'text': text, 'editable': True,
            'rolls': value['rolls'], 'conditions': value['conditions'], 'entries': entries}


def entity_model(entity_id):
    text, _ = read_text(LOOT_FILE)
    parsed = parse_loot(text)
    items, entities = registry()
    lang = translations()
    const = entity_entry(entity_id, entities)
    if const is None:
        raise ValueError('注册表里没有这个实体: ' + entity_id)
    statement = next((s for s in parsed['statements']
                      if s['class'] + '.' + s['field'] == const['const']), None)
    batch = next((b for b in parsed['batches'] if const['const'] in b['entities']), None)
    pools = []
    if statement:
        for segment in statement['segments']:
            pools.append(pool_payload(segment['value'], segment['text'], items, entities, lang,
                                      parsed['helpers']))
    line = text.count('\n', 0, statement['stmt_start']) + 1 if statement else None
    return {
        'id': entity_id,
        'label': clean_label(lang.get('entity.rotten_ruins.' + entity_id.split(':', 1)[1])) or entity_id,
        'const': const['const'],
        'declared': statement is not None,
        'batch': batch['helper'] if batch else None,
        'line': line,
        'base': statement['base'] if statement else (batch['helper'] + '()' if batch else None),
        'pools': pools,
        'sha': hashlib.sha256(text.encode('utf-8')).hexdigest(),
        'file': str(LOOT_FILE.relative_to(ROOT)) if LOOT_FILE.is_relative_to(ROOT) else str(LOOT_FILE),
        'generated': generated_stats(entity_id),
        'helpers': [{'name': name, **value} for name, value in sorted(parsed['helpers'].items())],
    }


def state_model():
    text, _ = read_text(LOOT_FILE)
    parsed = parse_loot(text)
    items, entities = registry()
    lang = translations()
    order, by_const = [], {}
    for statement in parsed['statements']:
        const = statement['class'] + '.' + statement['field']
        entity_id = resolve_expr(const + '.get()', items, entities)
        if not entity_id:
            continue
        by_const[const] = {'id': entity_id, 'pools': len(statement['segments']),
                           'declared': True, 'batch': None,
                           'line': text.count('\n', 0, statement['stmt_start']) + 1}
        order.append(entity_id)
    for batch in parsed['batches']:
        for const in batch['entities']:
            entity_id = resolve_expr(const + '.get()', items, entities)
            if not entity_id or any(entry['id'] == entity_id for entry in by_const.values()):
                continue
            by_const[const] = {'id': entity_id, 'pools': None, 'declared': False,
                               'batch': batch['helper'], 'line': None}
            order.append(entity_id)
    rows = []
    for entity_id in dict.fromkeys(order):
        const = next((c for c, v in by_const.items() if v['id'] == entity_id), None)
        info = by_const[const]
        rows.append({
            'id': entity_id,
            'label': clean_label(lang.get('entity.rotten_ruins.' + entity_id.split(':', 1)[1]))
                     or entity_id.split(':', 1)[1],
            'const': const,
            'declared': info['declared'],
            'batch': info['batch'],
            'pools': info['pools'],
            'line': info['line'],
            'hasGenerated': (GENERATED_LOOT / (entity_id.split(':', 1)[1] + '.json')).is_file(),
        })
    known = known_entity_types(text)
    missing = []
    for const in sorted(known):
        entity_id = resolve_expr(const + '.get()', items, entities)
        if entity_id and not any(row['id'] == entity_id for row in rows):
            missing.append({'id': entity_id, 'const': const})
    item_rows = []
    for identifier, entry in items.items():
        namespace, name = identifier.split(':', 1)
        item_rows.append({'id': identifier, 'name': label_for(lang, namespace, name),
                          'const': entry['const'],
                          'icon': item_icon(identifier) is not None})
    item_rows.sort(key=lambda row: (not row['id'].startswith('rotten_ruins:'), row['name'].lower()))
    return {'entities': rows, 'items': item_rows, 'missing': missing,
            'file': str(LOOT_FILE.relative_to(ROOT)) if LOOT_FILE.is_relative_to(ROOT) else str(LOOT_FILE),
            'sha': hashlib.sha256(text.encode('utf-8')).hexdigest(),
            'helpers': [{'name': name, **value} for name, value in sorted(parsed['helpers'].items())]}


# --------------------------------------------------------------------------- HTTP

class Handler(BaseHTTPRequestHandler):
    server_version = 'LootWorkbench/1'

    def log_message(self, fmt, *args):
        pass

    def respond(self, status, data, content='application/json; charset=utf-8', cache='no-store'):
        if not isinstance(data, bytes):
            data = json.dumps(data, ensure_ascii=False).encode('utf-8')
        self.send_response(status)
        self.send_header('Content-Type', content)
        self.send_header('Content-Length', str(len(data)))
        self.send_header('Cache-Control', cache)
        self.send_header('X-Content-Type-Options', 'nosniff')
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        try:
            url = urlparse(self.path)
            query = parse_qs(url.query)
            if url.path == '/api/state':
                self.respond(200, {**state_model(), 'token': TOKEN})
                return
            if url.path == '/api/entity':
                self.respond(200, entity_model(query['id'][0]))
                return
            if url.path == '/api/icon':
                path = item_icon(query['id'][0])
                self.respond(200, path.read_bytes() if path else EMPTY_PNG, 'image/png')
                return
            filename = {'/': 'index.html', '/index.html': 'index.html',
                        '/app.js': 'app.js', '/style.css': 'style.css'}.get(url.path)
            if not filename:
                self.respond(404, {'error': 'Not found'})
                return
            content = mimetypes.guess_type(filename)[0] or 'text/plain'
            self.respond(200, (WEB / filename).read_bytes(), content + '; charset=utf-8')
        except KeyError:
            self.respond(400, {'error': '缺少参数'})
        except Exception as error:  # noqa: BLE001 - 直接把错误呈现在页面状态栏
            self.respond(400, {'error': str(error)})

    def do_POST(self):
        try:
            host = self.headers.get('Host', '')
            origin = self.headers.get('Origin')
            if (host != '127.0.0.1:%d' % self.server.server_port
                    or (origin and origin != 'http://' + host)
                    or self.headers.get('X-Workbench-Token') != TOKEN):
                self.respond(403, {'error': '需要同源请求与本次会话的 token'})
                return
            size = int(self.headers.get('Content-Length', '0'))
            if self.path != '/api/save' or not 0 < size < 1 << 20:
                self.respond(400, {'error': '非法请求'})
                return
            body = json.loads(self.rfile.read(size))
            entity_id = str(body.get('id', ''))
            if not RESOURCE_ID.fullmatch(entity_id):
                raise ValueError('实体 ID 不合法')
            pools = body.get('pools')
            if not isinstance(pools, list) or len(pools) > 64:
                raise ValueError('掉落池列表不合法')
            text = save_entity(entity_id, pools, str(body.get('sha', '')))
            self.respond(200, {'ok': True, 'sha': hashlib.sha256(text.encode('utf-8')).hexdigest(),
                               'entity': entity_model(entity_id),
                               'lines': text.count('\n') + 1})
        except KeyError:
            self.respond(400, {'error': '缺少参数'})
        except RuntimeError as error:
            self.respond(409, {'error': str(error)})
        except Exception as error:  # noqa: BLE001
            self.respond(400, {'error': str(error)})


# --------------------------------------------------------------------------- 自检 / 入口

def payloads(statement, items, entities):
    """把已解析的段落转成可回写的界面池；表达式无法映射的物品按原文保留。"""
    return [pool_payload(segment['value'], segment['text'], items, entities, {}, {})
            for segment in statement['segments']]


def self_check():
    text, _ = read_text(LOOT_FILE)
    parsed = parse_loot(text)
    items, entities = registry()
    problems, kinds = [], {}
    for statement in parsed['statements']:
        entity_id = resolve_expr(statement['class'] + '.' + statement['field'] + '.get()', items, entities)
        for segment in statement['segments']:
            kinds[segment['value']['kind']] = kinds.get(segment['value']['kind'], 0) + 1
        payload = payloads(statement, items, entities)
        original = text[statement['arg2_start']:statement['arg2_end']]
        try:
            body = rebuild(text, statement, payload, items, parsed['helpers'])
            if body != original:
                problems.append((entity_id or statement['field'], body, original))
        except Exception as error:  # noqa: BLE001
            problems.append((entity_id or statement['field'], str(error), original))
    print('文件      :', LOOT_FILE)
    print('语句      :', len(parsed['statements']), ' 批量:', len(parsed['batches']))
    print('池类型    :', ', '.join('%s=%d' % row for row in sorted(kinds.items())))
    print('helper    :', ', '.join(sorted(parsed['helpers'])))
    print('物品常量  :', len(items), ' 实体常量:', len(entities))
    print('往返一致  :', 'OK' if not problems else '%d 处不一致' % len(problems))
    for row in problems[:10]:
        print('  !', row[0], '\n    新:', row[1], '\n    原:', row[2])
    icons = sum(1 for identifier in items if item_icon(identifier))
    print('图标命中  :', icons, '/', len(items))
    return 0 if not problems else 1


def main():
    global LOOT_FILE
    parser = argparse.ArgumentParser(description='Rotten Ruins 掉落表可视化编辑器')
    parser.add_argument('--port', type=int, default=8766)
    parser.add_argument('--loot-file', type=Path, default=LOOT_DEFAULT,
                        help='要编辑的 LootTableData.java（默认项目内路径）')
    parser.add_argument('--no-open', action='store_true')
    parser.add_argument('--check', action='store_true', help='只解析并做往返自检，不启动服务')
    args = parser.parse_args()
    LOOT_FILE = args.loot_file if args.loot_file.is_absolute() else (ROOT / args.loot_file)
    if not LOOT_FILE.is_file():
        raise SystemExit('找不到 ' + str(LOOT_FILE))
    if args.check:
        raise SystemExit(self_check())
    server = ThreadingHTTPServer(('127.0.0.1', args.port), Handler)
    url = 'http://127.0.0.1:%d' % server.server_port
    print('Loot workbench: ' + url, flush=True)
    if not args.no_open:
        webbrowser.open(url)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == '__main__':
    main()
