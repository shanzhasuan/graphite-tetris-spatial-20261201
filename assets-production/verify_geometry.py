"""Check the delivered source geometry and the design-only composed sight lines."""
import json
import math
from pathlib import Path

from pxr import Gf, Usd, UsdGeom

ROOT = Path(__file__).resolve().parent
SCENE = ROOT / 'GraphiteD2/Sources/Scenes/D2Board.usda'
S = .032 / 27
HALF_VOLUME = [d*S/2 for d in (744, 654, 120)]
PANEL_X = 349*S  # From board-local origin, not from the Volume center.
COMPOSITION_X = 177*S


def bounds(points):
    return [[round(f(p[i] for p in points), 6) for i in range(3)] for f in (min, max)]


def assert_points(actual, expected):
    assert len(actual) == len(expected)
    for a, b in zip(actual, expected):
        assert max(abs(x-y) for x,y in zip(a,b)) < 1e-6, (a,b)


def run():
    stage = Usd.Stage.Open(str(SCENE))
    assert UsdGeom.GetStageMetersPerUnit(stage) == 1
    assert UsdGeom.GetStageUpAxis(stage) == 'Y'
    origin = stage.GetPrimAtPath('/Root/WellOrigin')
    cache = UsdGeom.XformCache()
    assert cache.GetLocalToWorldTransform(origin) == Gf.Matrix4d(1)
    meshes = {p.GetName(): UsdGeom.Mesh(p).GetPointsAttr().Get()
              for p in Usd.PrimRange(origin) if p.IsA(UsdGeom.Mesh)}
    shell = meshes['Shell']
    b = bounds(list(shell) + list(meshes['ThreeLowLightInlays']))
    assert_points(b, [[-.1835,-.3485,-.045],[.1835,.3485,.0025]])
    grid = meshes['Grid_10x20']
    assert len(grid) == 4*200
    centers = [tuple(sum(grid[i+j][a] for j in range(4))/4 for a in range(3))
               for i in range(0, len(grid), 4)]
    assert_points(centers, [((c-4.5)*.032,(9.5-r)*.032,0)
                            for r in range(20) for c in range(10)])
    tile_bounds = {}
    for path in sorted((ROOT/'models-r1').glob('D2Tile*.usd')):
        tile = Usd.Stage.Open(str(path))
        mesh = next(p for p in tile.Traverse() if p.IsA(UsdGeom.Mesh))
        tile_bounds[path.stem] = bounds(UsdGeom.Mesh(mesh).GetPointsAttr().Get())
        assert_points(tile_bounds[path.stem], [[-.014,-.014,.0015],[.014,.014,.014]])
    assert len(tile_bounds) == 8

    pane = [(PANEL_X + x*160*S,y*287*S,.004) for x in (-1,1) for y in (-1,1)]
    gap = min(p[0] for p in pane)-b[1][0]
    union = bounds([(b[0][0]-COMPOSITION_X,b[0][1],b[0][2]),
                    (b[1][0]-COMPOSITION_X,b[1][1],.014)] +
                   [(x-COMPOSITION_X,y,z) for x,y,z in pane])
    clearances = [[round(a+h,6),round(h-b,6)] for a,b,h in zip(*union,HALF_VOLUME)]
    assert min(v for ax in clearances for v in ax)>0
    angles = {}
    for deg in (-15,0,15):
        a = math.radians(deg)
        c,s = math.cos(a),math.sin(a)
        vals = []
        for d in (1.4,1.6,1.8):
            def project(p):
                x,y,z = p[0]-COMPOSITION_X,p[1],p[2]
                return (c*x-s*z)*d/(d-(s*x+c*z))
            vals.append(min(map(project,pane))-max(map(project,shell)))
        angles[str(deg)] = round(min(vals),6)
    assert min(angles.values())>0
    # Feedback inside the edge cell: 2 mm XY clearance minus displacement
    # towards enclosure over the 1 mm rise to the top lip at the sample eye envelope.
    worst_slope = ((1.4*math.sin(math.radians(15)) + COMPOSITION_X + .160) /
                   (1.4*math.cos(math.radians(15)) - .002))
    margin = .002 - .001 * worst_slope
    assert margin > 0
    return dict(shellBoundsM=b, entities=[str(p.GetPath()) for p in Usd.PrimRange(origin)
                    if p.IsA(UsdGeom.Mesh)], gridCentersVerified=len(centers),
                tileBoundsM=tile_bounds, faceClearanceToWallM=.002,
                betweenTilesM=.004, designPanelFaceGapM=round(gap,6),
                designPerspectiveGapsAt1p4To1p8mM=angles,
                designVolumeClearancesM=clearances,
                edgeGhostRayMarginM=round(margin,6),
                scope='Composed source USD and layout mathematics. Not SDK, native render, or panel evidence.')


if __name__ == '__main__':
    result = json.dumps(run(), indent=2) + '\n'
    (ROOT/'evidence/geometry-check.json').write_text(result, encoding='utf-8')
    print(result, end='')
