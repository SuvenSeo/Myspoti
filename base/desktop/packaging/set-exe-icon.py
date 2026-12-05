#!/usr/bin/env python3
# Myspoti, GPL-3.0.
# Gives a Windows .exe the icons of an .ico file, on any system (no Windows API, no Wine).
#
#   set-exe-icon.py <in.exe> <icons.ico> <out.exe>
#
# The resources the .exe has (its version, its manifest) are kept and the icons added beside
# them in a new resource tree, written in a section appended at the end of the file; the data
# directory is pointed at it and the old tree is left where it was, unused. Nothing else moves,
# so the code, its relocations and its imports stay byte for byte. Meant for jpackage's launcher
# templates (jpackageapplauncher[w].exe), which carry no icon and no signature: a signed .exe is
# refused, since its signature would no longer match.
import struct
import sys

RT_ICON, RT_GROUP_ICON = 3, 14


def align(n, a):
    return (n + a - 1) // a * a


def read_tree(d, base, off_of):
    """The resource tree as {type: {name: {lang: (bytes, codepage)}}}, ids only."""
    def entries(o):
        nn, ni = struct.unpack_from('<HH', d, base + o + 12)
        for i in range(nn + ni):
            name, ptr = struct.unpack_from('<II', d, base + o + 16 + 8 * i)
            if name & 0x80000000:
                raise SystemExit('named resources are not supported')
            yield name, ptr
    tree = {}
    for t, p1 in entries(0):
        for n, p2 in entries(p1 & 0x7fffffff):
            for lang, p3 in entries(p2 & 0x7fffffff):
                rva, size, cp, _ = struct.unpack_from('<IIII', d, base + p3)
                fo = off_of(rva)
                tree.setdefault(t, {}).setdefault(n, {})[lang] = (d[fo:fo + size], cp)
    return tree


def write_tree(tree, rva):
    """The bytes of a resource section at [rva] holding [tree]."""
    # Directories first (root, types, names, languages), then the data entries, then the data.
    dirs = []  # (key path, list of child keys)

    def dir_size(n):
        return 16 + 8 * n
    layout = []  # ordered list of (kind, key)
    layout.append(('dir', ()))
    for t in sorted(tree):
        layout.append(('dir', (t,)))
    for t in sorted(tree):
        for n in sorted(tree[t]):
            layout.append(('dir', (t, n)))
    offs = {}
    o = 0
    for kind, key in layout:
        if len(key) == 0:
            count = len(tree)
        elif len(key) == 1:
            count = len(tree[key[0]])
        else:
            count = len(tree[key[0]][key[1]])
        offs[key] = o
        o += dir_size(count)
    leaves = [(t, n, l) for t in sorted(tree) for n in sorted(tree[t]) for l in sorted(tree[t][n])]
    for leaf in leaves:
        offs[('leaf',) + leaf] = o
        o += 16
    data_at = {}
    for leaf in leaves:
        o = align(o, 8)
        data_at[leaf] = o
        o += len(tree[leaf[0]][leaf[1]][leaf[2]][0])
    out = bytearray(align(o, 8))

    def put_dir(key, children, child_key):
        at = offs[key]
        struct.pack_into('<IIHHHH', out, at, 0, 0, 0, 0, 0, len(children))
        for i, c in enumerate(children):
            target = child_key(c)
            struct.pack_into('<II', out, at + 16 + 8 * i, c, target)
    put_dir((), sorted(tree), lambda t: 0x80000000 | offs[(t,)])
    for t in sorted(tree):
        put_dir((t,), sorted(tree[t]), lambda n, t=t: 0x80000000 | offs[(t, n)])
        for n in sorted(tree[t]):
            put_dir((t, n), sorted(tree[t][n]), lambda l, t=t, n=n: offs[('leaf', t, n, l)])
    for leaf in leaves:
        blob, cp = tree[leaf[0]][leaf[1]][leaf[2]]
        struct.pack_into('<IIII', out, offs[('leaf',) + leaf], rva + data_at[leaf], len(blob), cp, 0)
        out[data_at[leaf]:data_at[leaf] + len(blob)] = blob
    return bytes(out)


def ico_resources(ico):
    reserved, kind, count = struct.unpack_from('<HHH', ico, 0)
    if reserved != 0 or kind != 1 or count == 0:
        raise SystemExit('not an .ico file')
    images, group = [], bytearray(struct.pack('<HHH', 0, 1, count))
    for i in range(count):
        w, h, colors, res, planes, bits, size, off = struct.unpack_from('<BBBBHHII', ico, 6 + 16 * i)
        images.append(ico[off:off + size])
        group += struct.pack('<BBBBHHIH', w, h, colors, res, planes, bits, size, i + 1)
    return images, bytes(group)


def checksum(d, at):
    s = 0
    data = d[:at] + b'\0\0\0\0' + d[at + 4:]
    if len(data) % 2:
        data += b'\0'
    for (w,) in struct.iter_unpack('<H', data):
        s += w
        s = (s & 0xffff) + (s >> 16)
    s = (s & 0xffff) + (s >> 16)
    return (s + len(d)) & 0xffffffff


def main(src, ico_path, dst):
    d = bytearray(open(src, 'rb').read())
    if d[:2] != b'MZ':
        raise SystemExit('not a Windows executable')
    pe = struct.unpack_from('<I', d, 0x3c)[0]
    if d[pe:pe + 4] != b'PE\0\0':
        raise SystemExit('not a PE file')
    nsec = struct.unpack_from('<H', d, pe + 6)[0]
    optsz = struct.unpack_from('<H', d, pe + 20)[0]
    opt = pe + 24
    plus = struct.unpack_from('<H', d, opt)[0] == 0x20b
    ddir = opt + (112 if plus else 96)
    sec_align, file_align = struct.unpack_from('<II', d, opt + 32)
    headers_size = struct.unpack_from('<I', d, opt + 60)[0]
    cert_rva, cert_size = struct.unpack_from('<II', d, ddir + 4 * 8)
    if cert_size:
        raise SystemExit('the executable is signed: its signature would break')
    secs = []
    for i in range(nsec):
        o = opt + optsz + 40 * i
        vs, va, rs, rp = struct.unpack_from('<IIII', d, o + 8)
        secs.append((o, va, vs, rp, rs))
    table_end = opt + optsz + 40 * nsec
    if table_end + 40 > headers_size or any(rp and rp < table_end + 40 for _, _, _, rp, _ in secs):
        raise SystemExit('no room for another section header')

    def off_of(rva):
        for _, va, vs, rp, rs in secs:
            if va <= rva < va + max(vs, rs):
                return rva - va + rp
        raise SystemExit('rva %x outside the sections' % rva)
    rs_rva, rs_size = struct.unpack_from('<II', d, ddir + 2 * 8)
    tree = read_tree(d, off_of(rs_rva), off_of) if rs_size else {}
    if RT_ICON in tree or RT_GROUP_ICON in tree:
        raise SystemExit('the executable already has icons')
    lang = next(iter(next(iter(tree[16].values())))) if 16 in tree else 1033
    images, group = ico_resources(open(ico_path, 'rb').read())
    tree[RT_ICON] = {i + 1: {lang: (img, 0)} for i, img in enumerate(images)}
    tree[RT_GROUP_ICON] = {1: {lang: (group, 0)}}

    last_end = max(va + max(vs, rs) for _, va, vs, _, rs in secs)
    new_va = align(last_end, sec_align)
    blob = write_tree(tree, new_va)
    raw = align(len(blob), file_align)
    file_end = max(rp + rs for _, _, _, rp, rs in secs)
    if len(d) != file_end:
        raise SystemExit('data after the last section (an overlay): not supported')
    new_rp = align(len(d), file_align)
    d += b'\0' * (new_rp - len(d)) + blob + b'\0' * (raw - len(blob))
    # The old tree's section keeps its bytes under another name; the new one is ".rsrc".
    for o, va, vs, rp, rs in secs:
        if va <= rs_rva < va + max(vs, rs) and d[o:o + 8].rstrip(b'\0') == b'.rsrc':
            d[o:o + 8] = b'.rsrc0\0\0'
    struct.pack_into('<8sIIIIIIHHI', d, table_end, b'.rsrc', len(blob), new_va, raw, new_rp, 0, 0, 0, 0, 0x40000040)
    struct.pack_into('<H', d, pe + 6, nsec + 1)
    struct.pack_into('<I', d, opt + 56, align(new_va + len(blob), sec_align))  # SizeOfImage
    init = struct.unpack_from('<I', d, opt + 8)[0]
    struct.pack_into('<I', d, opt + 8, init + raw)  # SizeOfInitializedData
    struct.pack_into('<II', d, ddir + 2 * 8, new_va, len(blob))
    struct.pack_into('<I', d, opt + 64, checksum(bytes(d), opt + 64))
    open(dst, 'wb').write(d)


if __name__ == '__main__':
    if len(sys.argv) != 4:
        raise SystemExit(__doc__ or 'set-exe-icon.py <in.exe> <icons.ico> <out.exe>')
    main(*sys.argv[1:])
