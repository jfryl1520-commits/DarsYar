"""Check the CPU flags and every native WebView2 loader in each desktop build."""
import hashlib
import io
from pathlib import Path
import struct
import sys
import zipfile


def pe(data):
    def u32(i):
        return struct.unpack_from('<I', data, i)[0]

    def u16(i):
        return struct.unpack_from('<H', data, i)[0]

    header = u32(60)
    assert data[header:header+4] == b'PE\0\0'
    opt = header + 24
    sections = opt + u16(header + 20)
    directories = opt + (112 if u16(opt) == 0x20b else 96)

    def offset(rva):
        for i in range(u16(header + 6)):
            s = sections + 40*i
            relative = rva - u32(s + 12)
            if 0 <= relative < u32(s + 16):
                return u32(s + 20) + relative
        raise ValueError('Missing PE section')

    machine = u16(header + 4)
    clr = u32(directories + 14*8)
    if not clr:
        return machine, 0, None
    cli = offset(clr)
    resources = offset(u32(cli + 24))
    length = u32(resources)
    return machine, u32(cli + 16), data[resources+4:resources+4+length]


root = Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).parent/'build'
cpu = {'x86': 0x14c, 'x64': 0x8664, 'arm64': 0xaa64}
digests = {}
shared = None
for target in [*cpu, 'universal']:
    path = root / ('DarsYar-Windows-' + target + '.exe')
    arch, flags, package = pe(path.read_bytes())
    assert arch == cpu.get(target, 0x14c) and flags & 1, target
    assert bool(flags & 2) == (target == 'x86'), target
    assert not flags & 0x20000, 'Prefer32Bit is unexpected'
    expected = list(cpu) if target == 'universal' else [target]
    with zipfile.ZipFile(io.BytesIO(package)) as z:
        assert z.testzip() is None
        names = {name.replace('\\', '/'):name for name in z.namelist()}
        loaders = {name for name in names if name.endswith('WebView2Loader.dll')}
        assert loaders == {f'native/{c}/WebView2Loader.dll' for c in expected}
        for c in expected:
            raw = z.read(names[f'native/{c}/WebView2Loader.dll'])
            assert pe(raw)[0] == cpu[c]
            digest = hashlib.sha256(raw).digest()
            assert digests.setdefault(c, digest) == digest
        content = {n:hashlib.sha256(z.read(names[n])).digest() for n in names if n not in loaders}
        assert 'ui/calendar.js' in content and 'ui/assets/nav_books.svg' in content
        if shared is None:
            shared = content
        assert content == shared
    print(target, hex(arch), hex(flags), 'loaders', ', '.join(expected), path.stat().st_size)
