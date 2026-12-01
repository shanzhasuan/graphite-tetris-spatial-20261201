"""D2: generate meter-scale meshes, never game state or image-based surfaces."""
import json
import math
from pathlib import Path

OUT = Path(__file__).resolve().parent / 'mesh-r1'
PALETTE = {
    'T': 'C98DEC', 'O': 'F8CD6F', 'I': '69DCEB', 'L': 'F5A66C',
    'J': '779CF3', 'S': '85D1A4', 'Z': 'F98A90', 'Neutral': 'A8B5C0',
}
PITCH = .032


def linear(rgb):
    srgb = [int(rgb[i:i+2], 16) / 255 for i in (0, 2, 4)]
    return [v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4 for v in srgb]


class Mesh:
    def __init__(self, path):
        self.data = dict(path=path, points=[], triangles=[], materialIndices=[])

    def poly(self, pts, mat):
        base = len(self.data['points'])
        self.data['points'].extend(pts)
        for i in range(1, len(pts) - 1):
            self.data['triangles'].append([base, base+i, base+i+1])
            self.data['materialIndices'].append(mat)


def contour(w, h, r, z, segments=8, x=0, y=0):
    # Counter-clockwise looking along -Z. Each corner includes both tangencies.
    return [(x + sx*(w/2-r) + r*math.cos(a), y + sy*(h/2-r) + r*math.sin(a), z)
            for q, (sx, sy) in enumerate(((1, 1), (-1, 1), (-1, -1), (1, -1)))
            for i in range(segments+1)
            for a in [(q + i/segments)*math.pi/2]]


def band(mesh, back, front, material):
    for i in range(len(back)):
        j = (i+1) % len(back)
        mat = material(i, back, front) if callable(material) else material
        mesh.poly([back[i], back[j], front[j], front[i]], mat)


def facing(points, i):
    a, b = points[i], points[(i+1) % len(points)]
    dx, dy = b[0]-a[0], b[1]-a[1]
    return (.35*dy + .65*dx) / math.hypot(dx, dy) * -1


def solid(mesh, rings, materials, front_mat, back_mat):
    mesh.poly(list(reversed(rings[0])), back_mat)
    for a, b, m in zip(rings, rings[1:], materials):
        band(mesh, a, b, m)
    mesh.poly(rings[-1], front_mat)


def material(name, color, rough, metal=0):
    return dict(name=name, baseColor=linear(color) if isinstance(color, str) else color,
                roughness=rough, metallic=metal)


def write(name, materials, *meshes):
    data = dict(schemaVersion=1, name=name, materials=materials, meshes=[m.data for m in meshes])
    (OUT / (name+'.json')).write_text(json.dumps(data, separators=(',', ':')), encoding='utf-8')


def well():
    mats = [material(*x) for x in [
        ('RearGraphite', '18252B', .88), ('DarkSeam', '101B21', .88),
        ('CastGraphite', '26363D', .73, .12), ('MachinedEdge', '3D535B', .63, .15),
        ('LipTop', '25363E', .77, .08), ('InsideWall', '15252D', .85),
        ('GridSeam', '344B54', .95), ('GridSlate', '1C303A', .94),
        ('AccentOne', '65958D', .71), ('AccentTwo', '547B77', .73),
        ('AccentThree', '465F60', .74), ('BevelShade', '273B44', .73, .12),
    ]]
    shell = Mesh('Shell')
    rings = [contour(*v) for v in [
        (.356, .686, .019, -.045), (.366, .696, .024, -.040),
        (.367, .697, .0245, -.027), (.365, .695, .0235, -.023),
        (.364, .694, .023, -.020), (.367, .697, .0245, -.018),
        (.367, .697, .0245, -.0028), (.363, .693, .0225, -.0003),
        (.3584, .6884, .0202, .002), (.329, .649, .0068, .002),
        (.324, .644, .0043, .00135), (.320, .640, .0023, .00035),
        (.320, .640, .0023, -.00065),
    ]]
    def machined(i, a, b):
        return 3 if facing(a, i) > .14 else 11

    solid(shell, rings, [0, 0, 2, 1, 1, 2, machined, machined, 4, 4, 5, 5], 6, 0)
    grid = Mesh('Grid_10x20')
    d = (PITCH - .0008) / 2
    for row in range(20):
        for col in range(10):
            x, y = (col-4.5)*PITCH, (9.5-row)*PITCH
            grid.poly([(x-d,y-d,0),(x+d,y-d,0),(x+d,y+d,0),(x-d,y+d,0)], 7)
    accent = Mesh('ThreeLowLightInlays')
    for i in range(3):
        x = -.147 + i * .019
        rings = [contour(.014, .003, .00148, z, 4, x, .335) for z in (.0019, .0025)]
        solid(accent, rings, [8+i], 8+i, 8+i)
    write('D2Well', mats, shell, grid, accent)


def tile(kind, rgb):
    b = linear(rgb)
    def shade(factor, white=0):
        return [v*factor + white*(1-v) for v in b]

    colors = [b, shade(.38), shade(.67), shade(.92,.20), shade(.79,.075)]
    names = ['Face', 'Side', 'BevelShadow', 'BevelKey', 'BevelFill']
    mats = [material(n, c, .59 if i == 0 else .65) for i, (n,c) in enumerate(zip(names,colors))]
    m = Mesh('TileGeometry')
    rings = [contour(*v, segments=4) for v in [
        (.0264, .0264, .0015, .0015), (.028, .028, .0023, .0023),
        (.028, .028, .0023, .012), (.024, .024, .0006, .014),
    ]]
    def bevel(i, a, b):
        f = facing(a, i)
        return 3 if f > .2 else 4 if f > -.2 else 2

    solid(m, rings, [1, 1, bevel], 0, 1)
    write('D2Tile'+kind, mats, m)


def main():
    OUT.mkdir(exist_ok=False)
    well()
    for kind, rgb in PALETTE.items():
        tile(kind, rgb)
    (OUT / 'palette-srgb.json').write_text(json.dumps({'faceSRGB':PALETTE,
        'faceSurface':'opaque matte PBR', 'partNames':['Face','Side','BevelShadow','BevelKey','BevelFill']},
        indent=2)+'\n', encoding='utf-8')


if __name__ == '__main__':
    main()
