#!/bin/bash
#
# Copyright (C) 2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#
# Run after the build. Lists libraries and functions that vendor and odm binaries
# need but that are not in the image, the linker refuses to load such binaries.
#

MY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_ROOT="$(cd "${MY_DIR}/../../.." && pwd)"
OUT="${1:-${ANDROID_ROOT}/out/target/product/sapphire}"
VNDK="${ANDROID_ROOT}/build/make/target/product/gsi/current.txt"

python3 - "${OUT}" "${VNDK}" <<'EOF'
import os, re, struct, sys

out, vndk = sys.argv[1:]


def symbols(path):
    """Returns (is_64bit, exported, required) from the dynamic symbol table"""
    with open(path, 'rb') as f:
        data = f.read()
    if len(data) < 64 or data[:4] != b'\x7fELF':
        return None
    is64 = data[4] == 2
    if struct.unpack_from('<H', data, 18)[0] not in (40, 183):
        return None
    if is64:
        shoff, (shsize, shnum) = struct.unpack_from('<Q', data, 40)[0], struct.unpack_from('<HH', data, 58)
    else:
        shoff, (shsize, shnum) = struct.unpack_from('<I', data, 32)[0], struct.unpack_from('<HH', data, 46)
    fmt = '<IIQQQQIIQQ' if is64 else '<IIIIIIIIII'
    sections = [struct.unpack_from(fmt, data, shoff + i * shsize) for i in range(shnum)] if shoff else []
    exported, required = set(), set()
    for sec in sections:
        if sec[1] != 11:
            continue
        strings = sections[sec[6]][4]
        for o in range(sec[4], sec[4] + sec[5], sec[9]):
            if is64:
                name, info, _, index = struct.unpack_from('<IBBH', data, o)
            else:
                name, _, _, info, _, index = struct.unpack_from('<IIIBBH', data, o)
            if not name:
                continue
            text = data[strings + name:data.index(b'\0', strings + name)].decode()
            if index:
                exported.add(text)
            elif info >> 4 == 1:
                required.add(text)
    return is64, exported, required


def parse(path):
    """Returns (is_64bit, needed) or None if it is not an Android ELF file"""
    with open(path, 'rb') as f:
        data = f.read()
    if len(data) < 64 or data[:4] != b'\x7fELF':
        return None
    is64 = data[4] == 2
    machine = struct.unpack_from('<H', data, 18)[0]
    if machine not in (40, 183):
        return None
    if is64:
        phoff, phsize, phnum = struct.unpack_from('<Q', data, 32)[0], *struct.unpack_from('<HH', data, 54)
    else:
        phoff, phsize, phnum = struct.unpack_from('<I', data, 28)[0], *struct.unpack_from('<HH', data, 42)
    loads, dyn = [], None
    for i in range(phnum):
        o = phoff + i * phsize
        if is64:
            t, _, off, va, _, size = struct.unpack_from('<IIQQQQ', data, o)
        else:
            t, off, va, _, size = struct.unpack_from('<IIIII', data, o)
        if t == 1:
            loads.append((va, off, size))
        elif t == 2:
            dyn = (off, size)
    needed, strtab = [], None
    if dyn:
        fmt, step = ('<QQ', 16) if is64 else ('<II', 8)
        for o in range(dyn[0], dyn[0] + dyn[1], step):
            tag, val = struct.unpack_from(fmt, data, o)
            if tag == 0:
                break
            if tag == 1:
                needed.append(val)
            elif tag == 5:
                strtab = val
    if strtab is None:
        return is64, []
    base = next((strtab - va + off for va, off, size in loads if va <= strtab < va + size), strtab)
    return is64, [data[base + n:data.index(b'\0', base + n)].decode() for n in needed]


system = set()
with open(vndk) as f:
    for line in f:
        # Without the VNDK APEX everything but the LLNDK has to be in the image
        m = re.match(r'LLNDK: (\S+)', line)
        if m:
            system.add(m[1])

libs, files = {True: set(), False: set()}, []
for part in ('vendor', 'odm'):
    for d, _, names in os.walk(os.path.join(out, part)):
        if '/rfsa' in d or '/dsp' in d:
            continue
        for name in names:
            path = os.path.join(d, name)
            if os.path.islink(path) and not os.path.exists(path):
                continue
            elf = parse(path)
            if elf:
                libs[elf[0]].add(name)
                files.append((os.path.relpath(path, out), *elf))

missing = {}
for path, is64, needed in files:
    for lib in needed:
        if lib not in libs[is64] and lib not in system:
            missing.setdefault((lib, 64 if is64 else 32), []).append(path)

bins = lambda users: [u for u in users if '/bin/' in u]
for (lib, bits), users in sorted(missing.items(), key=lambda x: (not bins(x[1]), x[0])):
    mark = '!!' if bins(users) else '  '
    print(f'{mark} {lib} ({bits}): {", ".join((bins(users) + users)[:3])} [{len(users)}]')
print(f'{len(files)} files checked, {len(missing)} missing libraries')

known, wanted = {True: set(), False: set()}, []
for part in ('vendor', 'odm', 'system', 'system_ext', 'apex'):
    for d, _, names in os.walk(os.path.join(out, part)):
        if '/rfsa' in d or '/dsp' in d:
            continue
        for name in names:
            path = os.path.join(d, name)
            if not os.path.isfile(path) or not ('.so' in name or part in ('vendor', 'odm')):
                continue
            elf = symbols(path)
            if elf:
                known[elf[0]] |= elf[1]
                if part in ('vendor', 'odm'):
                    wanted.append((os.path.relpath(path, out), elf[0], elf[2]))

count = 0
for path, is64, required in sorted(wanted):
    unknown = sorted(required - known[is64])
    if unknown:
        count += 1
        print(f'{"!!" if is64 else "  "} {path}: {", ".join(unknown[:4])}{" ..." if len(unknown) > 4 else ""}')
print(f'{count} files with missing functions')
EOF
