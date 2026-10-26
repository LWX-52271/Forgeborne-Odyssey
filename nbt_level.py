"""Minimal NBT reader to inspect a world's level.dat (seed / spawn / player pos)."""
import gzip
import struct
import sys


class Reader:
    def __init__(self, data):
        self.d = data
        self.i = 0

    def u1(self):
        v = self.d[self.i]
        self.i += 1
        return v

    def u2(self):
        v = struct.unpack_from('>H', self.d, self.i)[0]
        self.i += 2
        return v

    def i4(self):
        v = struct.unpack_from('>i', self.d, self.i)[0]
        self.i += 4
        return v

    def i8(self):
        v = struct.unpack_from('>q', self.d, self.i)[0]
        self.i += 8
        return v

    def f4(self):
        v = struct.unpack_from('>f', self.d, self.i)[0]
        self.i += 4
        return v

    def f8(self):
        v = struct.unpack_from('>d', self.d, self.i)[0]
        self.i += 8
        return v

    def string(self):
        n = self.u2()
        s = self.d[self.i:self.i + n].decode('utf-8', 'replace')
        self.i += n
        return s


def payload(r, tag):
    if tag == 1:
        return r.u1()
    if tag == 2:
        return r.u2()
    if tag == 3:
        return r.i4()
    if tag == 4:
        return r.i8()
    if tag == 5:
        return r.f4()
    if tag == 6:
        return r.f8()
    if tag == 7:
        n = r.i4()
        v = r.d[r.i:r.i + n]
        r.i += n
        return list(v)
    if tag == 8:
        return r.string()
    if tag == 9:
        et = r.u1()
        n = r.i4()
        return [payload(r, et) for _ in range(n)]
    if tag == 10:
        out = {}
        while True:
            t = r.u1()
            if t == 0:
                return out
            name = r.string()
            out[name] = payload(r, t)
    if tag == 11:
        n = r.i4()
        v = list(struct.unpack_from('>%di' % n, r.d, r.i))
        r.i += 4 * n
        return v
    if tag == 12:
        n = r.i4()
        v = list(struct.unpack_from('>%dq' % n, r.d, r.i))
        r.i += 8 * n
        return v
    raise ValueError('bad tag %d' % tag)


def read(path):
    with gzip.open(path, 'rb') as f:
        data = f.read()
    r = Reader(data)
    tag = r.u1()
    if tag != 10:
        raise ValueError('root not compound')
    r.string()
    return payload(r, 10)


if __name__ == '__main__':
    d = read(sys.argv[1])
    data = d.get('Data', d)
    print('LevelName:', data.get('LevelName'))
    print('Seed:', data.get('WorldGenSettings', {}).get('seed'))
    print('Spawn:', data.get('SpawnX'), data.get('SpawnY'), data.get('SpawnZ'))
    player = data.get('Player', {})
    print('Player Pos:', player.get('Pos'))
    print('LastPlayed:', data.get('LastPlayed'))
