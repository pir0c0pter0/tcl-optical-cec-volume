"""Gera o AndroidManifest.xml binario (AXML) do app, sem precisar do aapt2."""
import struct
import sys

ANDROID = "http://schemas.android.com/apk/res/android"
RES = {  # atributos android: -> id de recurso
    "theme": 0x01010000,
    "label": 0x01010001, "name": 0x01010003, "exported": 0x01010010,
    "minSdkVersion": 0x0101020C, "versionCode": 0x0101021B, "versionName": 0x0101021C,
    "targetSdkVersion": 0x01010270, "required": 0x0101028E,
}

def S(v): return ("s", v)
def I(v): return ("i", v)
def B(v): return ("b", v)
def R(v): return ("r", v)

# (tag, [(ns, nome, valor)], filhos)
def el(tag, attrs=(), kids=()): return (tag, list(attrs), list(kids))
def a(name, val): return (ANDROID, name, val)

TREE = el("manifest", [a("versionCode", I(4)), a("versionName", S("1.3")), (None, "package", S("tv.cecfix"))], [
    el("uses-sdk", [a("minSdkVersion", I(21)), a("targetSdkVersion", I(33))]),
    el("uses-permission", [a("name", S("android.permission.INTERNET"))]),
    el("uses-permission", [a("name", S("android.permission.RECEIVE_BOOT_COMPLETED"))]),
    el("uses-feature", [a("name", S("android.software.leanback")), a("required", B(False))]),
    el("uses-feature", [a("name", S("android.hardware.touchscreen")), a("required", B(False))]),
    el("application", [a("label", S("Volume HDMI Fix")), a("theme", R(0x0103000A))], [
        el("activity", [a("label", S("Volume HDMI Fix")), a("name", S("tv.cecfix.MainActivity")), a("exported", B(True))], [
            el("intent-filter", [], [
                el("action", [a("name", S("android.intent.action.MAIN"))]),
                el("category", [a("name", S("android.intent.category.LEANBACK_LAUNCHER"))]),
                el("category", [a("name", S("android.intent.category.LAUNCHER"))]),
            ]),
        ]),
        el("receiver", [a("name", S("tv.cecfix.BootReceiver")), a("exported", B(True))], [
            el("intent-filter", [], [
                el("action", [a("name", S("android.intent.action.BOOT_COMPLETED"))]),
                el("action", [a("name", S("android.intent.action.QUICKBOOT_POWERON"))]),
                el("action", [a("name", S("tcl.sys.intent.action.STR_RESUME_COMPLETED"))]),
            ]),
        ]),
    ]),
])

# pool de strings: nomes de atributos com id primeiro, na ordem do mapa de recursos
attr_names = sorted(RES, key=lambda n: RES[n])
pool = list(attr_names)
def sid(s):
    if s is None:
        return 0xFFFFFFFF
    if s not in pool[len(attr_names):] or s in attr_names:
        # strings comuns ficam depois dos nomes de atributo (podem repetir o texto)
        for i in range(len(attr_names), len(pool)):
            if pool[i] == s:
                return i
        pool.append(s)
        return len(pool) - 1
    return pool.index(s, len(attr_names))

def attr_name_id(ns, name):
    return attr_names.index(name) if ns == ANDROID else sid(name)

body = b""
def chunk(t, payload, line=1):
    return struct.pack("<HHI", t, 16, 16 + len(payload)) + struct.pack("<II", line, 0xFFFFFFFF) + payload

def emit(node):
    global body
    tag, attrs, kids = node
    attrs = sorted(attrs, key=lambda x: (0, RES[x[1]]) if x[0] == ANDROID else (1, 0))
    out = b""
    for ns, name, (kind, val) in attrs:
        if kind == "s":
            raw, typ, data = sid(val), 0x03, sid(val)
        elif kind == "i":
            raw, typ, data = 0xFFFFFFFF, 0x10, val
        elif kind == "r":
            raw, typ, data = 0xFFFFFFFF, 0x01, val
        else:
            raw, typ, data = 0xFFFFFFFF, 0x12, 0xFFFFFFFF if val else 0
        out += struct.pack("<IIIHBBI", sid(ns), attr_name_id(ns, name), raw, 8, 0, typ, data)
    head = struct.pack("<IIHHHHHH", 0xFFFFFFFF, sid(tag), 0x14, 0x14, len(attrs), 0, 0, 0)
    body += chunk(0x0102, head + out)
    for k in kids:
        emit(k)
    body += chunk(0x0103, struct.pack("<II", 0xFFFFFFFF, sid(tag)))

ns_start = lambda: chunk(0x0100, struct.pack("<II", sid("android"), sid(ANDROID)))
ns_end = lambda: chunk(0x0101, struct.pack("<II", sid("android"), sid(ANDROID)))
sid("android"); sid(ANDROID)
first = ns_start()
emit(TREE)
body = first + body + ns_end()

# string pool (UTF-16)
strs = b""
offs = []
for s in pool:
    offs.append(len(strs))
    u = s.encode("utf-16-le")
    strs += struct.pack("<H", len(s)) + u + b"\0\0"
while len(strs) % 4:
    strs += b"\0"
hdr = 28
start = hdr + 4 * len(pool)
sp = struct.pack("<HHIIIIII", 0x0001, hdr, start + len(strs), len(pool), 0, 0, start, 0)
sp += b"".join(struct.pack("<I", o) for o in offs) + strs
rm = struct.pack("<HHI", 0x0180, 8, 8 + 4 * len(attr_names)) + b"".join(struct.pack("<I", RES[n]) for n in attr_names)
doc = sp + rm + body
open(sys.argv[1], "wb").write(struct.pack("<HHI", 0x0003, 8, 8 + len(doc)) + doc)
