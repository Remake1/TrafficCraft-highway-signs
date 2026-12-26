#!/usr/bin/env python3
"""Generates the block models and the blockstate file of the highway sign.

Every combination of border, corners and bracket is one model, so the blockstate file can use "variants". With
"multipart", Minecraft keeps a list of conditions for each of the ~25000 block states, which needs a lot of memory.

Usage: python3 tools/generate_sign_models.py
"""

import itertools
import json
import math
import shutil
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "common/src/main/resources/assets/tchighwaysigns"
MODELS = ASSETS / "models/block/highway_sign/generated"
MODEL_ID = "tchighwaysigns:block/highway_sign/"

# All sizes in pixels. Keep RADIUS and the angles in sync with RoundedCorners.java, BORDER with HighwaySignLayout.java.
RADIUS = 4.0
ANGLES = (22.5, 45.0, 67.5)
BORDER = 1.0
PANEL_FRONT = 14.5
PANEL_BACK = 16.0
BORDER_FRONT = 14.25
# Length of an edge of the corner and distance between the corner of the sign and the first edge.
EDGE_LENGTH = 2 * RADIUS * math.tan(math.radians(11.25))
CUT = RADIUS - EDGE_LENGTH / 2
# Rotated parts overlap each other and the rest of the panel. They are slightly behind it, so nothing flickers.
OVERLAP_OFFSET = 0.01

# Texels with the average brightness of their texture, for faces that are too small to show the texture.
FACE_TEXEL = [0, 2, 1, 3]
BACK_TEXEL = [9, 0, 10, 1]
BORDER_UV = [0, 0, 1, 1]

EDGES = ("top", "bottom", "left", "right")
FACINGS = {"north": 0, "east": 90, "south": 180, "west": 270}
# The front of the model faces north, so the left side of the sign is at x = 16.
SIDE_FACES = {"left": "east", "right": "west", "top": "up", "bottom": "down"}


def num(value):
    value = round(value, 4)
    return int(value) if value == int(value) else value


def element(x0, y0, z0, x1, y1, z1, faces, rotation=None):
    result = {"from": [num(v) for v in (x0, y0, z0)], "to": [num(v) for v in (x1, y1, z1)]}
    if rotation:
        result["rotation"] = rotation
    result["faces"] = faces
    return result


def face(texture, uv, tint=None, cull=None):
    result = {"uv": [num(v) for v in uv], "texture": texture}
    if tint is not None:
        result["tintindex"] = tint
    if cull:
        result["cullface"] = cull
    return result


def panel_part(x0, y0, x1, y1):
    """A part of the panel. Only has side faces where it touches the edge of the block."""
    thickness = PANEL_BACK - PANEL_FRONT
    faces = {
        "north": face("#face", [16 - x1, 16 - y1, 16 - x0, 16 - y0], tint=0),
        "south": face("#back", [x0, 16 - y1, x1, 16 - y0]),
    }
    if x1 == 16:
        faces["east"] = face("#back", [0, 16 - y1, thickness, 16 - y0], cull="east")
    if x0 == 0:
        faces["west"] = face("#back", [0, 16 - y1, thickness, 16 - y0], cull="west")
    if y1 == 16:
        faces["up"] = face("#back", [x0, 0, x1, thickness], cull="up")
    if y0 == 0:
        faces["down"] = face("#back", [x0, 0, x1, thickness], cull="down")
    return element(x0, y0, PANEL_FRONT, x1, y1, PANEL_BACK, faces)


def border_part(x0, y0, x1, y1):
    faces = {name: face("#face", BORDER_UV, tint=1) for name in ("north", "east", "west", "up", "down")}
    return element(x0, y0, BORDER_FRONT, x1, y1, PANEL_FRONT, faces)


def corner_parts(vertical, horizontal, depth, z0, z1, faces_for):
    """Rotated boxes along the edges of a rounded corner. `depth` is their size towards the center of the sign."""
    sx = 1 if horizontal == "left" else -1
    sy = 1 if vertical == "top" else -1
    center_x = 16 - RADIUS if sx > 0 else RADIUS
    center_y = 16 - RADIUS if sy > 0 else RADIUS
    result = []
    for i, angle in enumerate(ANGLES):
        nx = sx * math.cos(math.radians(angle))
        ny = sy * math.sin(math.radians(angle))
        mx = center_x + RADIUS * nx
        my = center_y + RADIUS * ny
        # Models can only be rotated by up to 45 degrees, so start with the closest side.
        if angle <= 45:
            outward = SIDE_FACES[horizontal]
            box = (mx - depth, mx) if sx > 0 else (mx, mx + depth)
            x0, x1, y0, y1 = *box, my - EDGE_LENGTH / 2, my + EDGE_LENGTH / 2
            rotation = angle * sx * sy
        else:
            outward = SIDE_FACES[vertical]
            box = (my - depth, my) if sy > 0 else (my, my + depth)
            x0, x1, y0, y1 = mx - EDGE_LENGTH / 2, mx + EDGE_LENGTH / 2, *box
            rotation = (angle - 90) * sx * sy
        offset = OVERLAP_OFFSET * (i + 1)
        result.append(element(x0, y0, z0 + offset, x1, y1, z1 - offset if z1 == PANEL_BACK else z1, faces_for(outward),
                              {"origin": [num(mx), num(my), 8], "axis": "z", "angle": rotation}))
    return result


def panel_corner(vertical, horizontal):
    return corner_parts(vertical, horizontal, RADIUS - BORDER, PANEL_FRONT, PANEL_BACK, lambda outward: {
        "north": face("#face", FACE_TEXEL, tint=0),
        "south": face("#back", BACK_TEXEL),
        outward: face("#back", BACK_TEXEL),
    })


def border_corner(vertical, horizontal):
    opposite = {"east": "west", "west": "east", "up": "down", "down": "up"}
    return corner_parts(vertical, horizontal, BORDER, BORDER_FRONT, PANEL_FRONT, lambda outward: {
        name: face("#face", BORDER_UV, tint=1) for name in ("north", outward, opposite[outward])
    })


def bracket():
    faces = {
        "east": face("#back", [0, 0, 2, 6]),
        "west": face("#back", [0, 0, 2, 6]),
        "south": face("#back", [0, 0, 2, 6]),
        "up": face("#back", [0, 0, 2, 2]),
        "down": face("#back", [0, 0, 2, 2]),
    }
    return element(7, 5, 16, 9, 11, 23, faces)


def rounded_corners(edges):
    return [(v, h) for v in ("top", "bottom") for h in ("left", "right") if v in edges and h in edges]


def build_model(edges, border, rounded, mounted):
    corners = rounded_corners(edges) if rounded else []

    def cut(vertical, horizontal):
        return CUT if (vertical, horizontal) in corners else 0

    top = CUT if any(v == "top" for v, _ in corners) else 0
    bottom = CUT if any(v == "bottom" for v, _ in corners) else 0
    elements = [panel_part(0, bottom, 16, 16 - top)]
    if top:
        elements.append(panel_part(cut("top", "right"), 16 - top, 16 - cut("top", "left"), 16))
    if bottom:
        elements.append(panel_part(cut("bottom", "right"), 0, 16 - cut("bottom", "left"), bottom))
    for corner in corners:
        elements += panel_corner(*corner)

    if border:
        for v, y in (("top", 16 - BORDER), ("bottom", 0)):
            if v in edges:
                elements.append(border_part(cut(v, "right"), y, 16 - cut(v, "left"), y + BORDER))
        for h, x in (("left", 16 - BORDER), ("right", 0)):
            if h in edges:
                elements.append(border_part(x, cut("bottom", h), x + BORDER, 16 - cut("top", h)))
        for corner in corners:
            elements += border_corner(*corner)

    if mounted:
        elements.append(bracket())
    return elements


def write_model(path, elements):
    path.parent.mkdir(parents=True, exist_ok=True)
    lines = ",\n".join("        " + json.dumps(x) for x in elements)
    path.write_text('{\n    "parent": "%sbase",\n    "elements": [\n%s\n    ]\n}\n' % (MODEL_ID, lines))


def main():
    shutil.rmtree(MODELS, ignore_errors=True)
    variants = {}
    for style in ("square", "rounded", "rounded_borderless"):
        for flags in itertools.product((False, True), repeat=len(EDGES)):
            edges = [edge for edge, enabled in zip(EDGES, flags) if enabled]
            for mounted in (False, True):
                # Cells without a rounded corner look the same as those of square signs.
                model_style, model_edges = style, edges
                if style != "square" and not rounded_corners(edges):
                    model_style = "square"
                    model_edges = edges if style == "rounded" else []
                name = "%s/%s%s" % (model_style, "_".join(model_edges) or "plain", "_mounted" if mounted else "")
                if model_style == style and model_edges == edges:
                    write_model(MODELS / (name + ".json"), build_model(edges, style != "rounded_borderless", style != "square", mounted))
                for facing, y in FACINGS.items():
                    values = {"corners": style, "facing": facing, "mounted": mounted}
                    values.update({"edge_" + edge: enabled for edge, enabled in zip(EDGES, flags)})
                    key = ",".join("%s=%s" % (k, str(v).lower()) for k, v in sorted(values.items()))
                    variants[key] = {"model": MODEL_ID + "generated/" + name, **({"y": y} if y else {})}

    lines = ",\n".join("        %s: %s" % (json.dumps(k), json.dumps(v)) for k, v in sorted(variants.items()))
    (ASSETS / "blockstates/highway_sign.json").write_text('{\n    "variants": {\n%s\n    }\n}\n' % lines)
    print("%d models, %d variants" % (len(list(MODELS.rglob("*.json"))), len(variants)))


if __name__ == "__main__":
    main()
