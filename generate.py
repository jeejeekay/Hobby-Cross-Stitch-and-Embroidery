#!/usr/bin/env python3
"""Writes the mod for each Minecraft version from the one source in src/.

  python3 generate.py <out folder> [version ...]

Each version becomes <out>/<version>/ with common/ (everything that only needs Minecraft), forge/ or
neoforge/, and fabric/: exactly what its mc/<version> branch holds. Change the mod in src/, never in a branch.

In the sources (java, json, toml, accesswidener...):
  //#if MC >= 1.21.5        also //#elif, //#else, //#endif; FORGE, NEOFORGE and FABRIC can be used too
Names that were only renamed between versions are written the newest way and put back by RENAMES below.
"""
import json, os, re, shutil, stat, sys

HERE = os.path.dirname(os.path.abspath(__file__))
VERSIONS = json.load(open(os.path.join(HERE, 'versions.json')))


def num(v):
    return tuple(int(p) for p in (v.split('.') + ['0', '0'])[:3])


def holds(expr, mc, loader):
    def compare(m):
        a, op, b = mc, m.group(1), num(m.group(2))
        return str({'>=': a >= b, '<=': a <= b, '>': a > b, '<': a < b, '==': a == b, '!=': a != b}[op])
    e = re.sub(r'MC\s*(>=|<=|==|!=|>|<)\s*([\d.]+)', compare, expr)
    for l in ('NEOFORGE', 'FORGE', 'FABRIC'):
        e = re.sub(r'\b%s\b' % l, str(loader == l.lower()), e)
    if not re.fullmatch(r'(True|False|and|or|not|[() ])+', e): raise SystemExit('cannot read condition: ' + expr)
    return eval(e)


def choose(text, mc, loader, name=''):
    out, stack = [], []   # stack: [this part is on, some part was on, the outside is on]
    for n, line in enumerate(text.split('\n'), 1):
        m = re.match(r'\s*(?://|#)#(if|elif|else|endif)\b(.*)', line)
        if not m:
            if all(s[0] for s in stack): out.append(line)
            continue
        word, expr = m.group(1), m.group(2).strip()
        if word == 'if':
            v = holds(expr, mc, loader); stack.append([v, v])
        elif word == 'endif': stack.pop()
        else:
            s = stack[-1]
            v = not s[1] and (word == 'else' or holds(expr, mc, loader))
            s[0] = v; s[1] = s[1] or v
    if stack: raise SystemExit('unclosed #if in ' + name)
    return '\n'.join(out)


# (up to this version, not including it; pattern; what it was called)
RENAMES = [
    ('1.21.11', r'\bIdentifier\b', 'ResourceLocation'),
    ('1.21', r'\bResourceLocation\.fromNamespaceAndPath\(', 'new ResourceLocation('),
    ('1.21.11', r'\bnet\.minecraft\.util\.Util\b', 'net.minecraft.Util'),
    ('1.21.11', r'\bnet\.minecraft\.client\.renderer\.rendertype\.RenderTypes?\b', 'net.minecraft.client.renderer.RenderType'),
    ('1.21.11', r'\bRenderTypes\.', 'RenderType.'),
    ('26.1', r'\bGuiGraphicsExtractor\b', 'GuiGraphics'),
    ('1.21.9', r'\.noCollision\(\)', '.noCollission()'),
    ('26.3', r'\bPushReaction\.POPPED\b', 'PushReaction.DESTROY'),
    ('26.3', r'\bposeStack\.rotate\(', 'poseStack.mulPose('),
]


def java(text, mc, loader, name):
    text = choose(text, mc, loader, name)
    for until, pattern, old in RENAMES:
        if mc < num(until): text = re.sub(pattern, old, text)
    # imports in one alphabetical block again after the choices above
    lines = text.split('\n')
    at = [i for i, l in enumerate(lines) if l.startswith('import ')]
    if at:
        block = sorted(set(l for l in lines[at[0]:at[-1] + 1] if l.startswith('import ')), key=lambda l: l.rstrip(';'))
        lines[at[0]:at[-1] + 1] = block
    return re.sub(r'\n{3,}', '\n\n', '\n'.join(lines))


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f: f.write(data if isinstance(data, bytes) else data.encode('utf-8'))


TEXT = ('.java', '.json', '.toml', '.gradle', '.properties', '.accesswidener', '.mcmeta', '.yml', '.sh', '.md', '.cfg')


def tree(src, dst, mc, loader, props, rename=lambda p: p):
    for d, _, names in os.walk(src):
        for n in sorted(names):
            p = os.path.join(d, n); rel = rename(os.path.relpath(p, src).replace(os.sep, '/'))
            if rel is None: continue
            out = os.path.join(dst, rel)
            if n.endswith(TEXT) or n == 'gradlew':
                t = open(p, encoding='utf-8').read()
                if n != 'gradlew': t = java(t, mc, loader, p) if n.endswith('.java') else choose(t, mc, loader, p)
                t = re.sub(r'@@(\w+)@@', lambda m: str(props[m.group(1)]), t)
                if not t.strip(): continue   # a file that this version does not have
                write(out, t)
            else: write(out, open(p, 'rb').read())
            if os.access(p, os.X_OK) or n == 'gradlew': os.chmod(out, 0o755)


def resources(mc):
    """Where data and item files live in this version, and None for the ones it has no use for."""
    def rename(p):
        if mc < num('1.21'): p = p.replace('/recipe/', '/recipes/').replace('/loot_table/', '/loot_tables/')
        if mc < num('1.21.4') and re.match(r'assets/[^/]+/items/', p): return None
        return p
    return rename


def generate(out, v):
    info, mc = VERSIONS[v], num(VERSIONS[v]['minecraft'])
    root = os.path.join(out, v)
    for part in ('common', 'forge', 'neoforge', 'fabric', '.github', 'tools'): shutil.rmtree(os.path.join(root, part), ignore_errors=True)
    main = 'forge' if mc < num('1.20.2') else 'neoforge'
    shared = dict(VERSIONS['all'], **{k: x for k, x in info.items() if not isinstance(x, dict)}, main=main, main_name={'forge': 'Forge', 'neoforge': 'NeoForge'}[main])
    S = lambda *p: os.path.join(HERE, 'src', *p)
    tree(S('common', 'java'), os.path.join(root, 'common/src/main/java'), mc, 'common', shared)
    tree(S('common', 'resources'), os.path.join(root, 'common/src/main/resources'), mc, 'common', shared, resources(mc))
    tree(S('check', 'java'), os.path.join(root, 'common/src/check/java'), mc, 'common', shared)   # the in-game test, compiled with -PingameTest only
    for loader in (main, 'fabric'):
        props = dict(shared, **info[loader], loader=loader)
        tree(S(loader), os.path.join(root, loader, 'src/main'), mc, loader, props,
             lambda p: p.replace('neoforge.mods.toml', 'mods.toml') if mc < num('1.20.5') else p)
        tree(S('check', loader), os.path.join(root, loader, 'src/check/java'), mc, loader, props)
        tree(os.path.join(HERE, 'projects', loader), os.path.join(root, loader), mc, loader, props)
        w = os.path.join(root, loader, 'gradle/wrapper/gradle-wrapper.properties')
        write(w, re.sub(r'gradle-[\d.]+-bin', 'gradle-%s-bin' % props['gradle'], open(w).read()))
    tree(os.path.join(HERE, 'projects', 'root'), root, mc, main, shared)
    for n in ('LICENSE',): shutil.copy(os.path.join(HERE, n), root)
    tree(os.path.join(HERE, 'tools'), os.path.join(root, 'tools'), mc, main, shared)
    for b in ('.github/scripts/gradle-run.sh', '.github/scripts/no-test-inside.sh'):
        write(os.path.join(root, b), open(os.path.join(HERE, b), 'rb').read())


if __name__ == '__main__':
    out, which = sys.argv[1], sys.argv[2:] or [v for v in VERSIONS if v != 'all']
    for v in which:
        generate(out, v); print('wrote', v)
