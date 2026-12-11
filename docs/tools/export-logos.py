#!/usr/bin/env python3
"""Regenerate the two wordmarks from the approved standalone banner."""

import base64
import io
import re
from pathlib import Path
from xml.etree import ElementTree

import uharfbuzz as hb
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont


DOCS = Path(__file__).resolve().parents[1]
ASSETS = DOCS / "assets" / "branding"
BANNER = (DOCS / "pocketfiles-banner.html").read_text(encoding="utf-8")
WORDMARK = "PocketFiles"
SVG = "{http://www.w3.org/2000/svg}"


def capture(pattern, text=BANNER):
    match = re.search(pattern, text, re.DOTALL)
    if not match:
        raise ValueError(f"Missing approved banner property: {pattern}")
    return match.group(1)


def css_block(selector):
    return capture(re.escape(selector) + r"\s*\{([^}]+)\}")


def css_value(block, property_name):
    return capture(re.escape(property_name) + r":\s*([^;]+);", block).strip()


def cqi(value):
    return float(value.removesuffix("cqi"))


def number(value):
    return f"{value:.4f}".rstrip("0").rstrip(".")


def outlines(x, baseline, size, tracking, weight):
    woff = base64.b64decode(capture(r"data:font/woff2;base64,([A-Za-z0-9+/=]+)"))
    font = instantiateVariableFont(TTFont(io.BytesIO(woff)), {"wght": weight})
    font.flavor = None
    data = io.BytesIO()
    font.save(data)
    hbfont = hb.Font(hb.Face(data.getvalue()))
    hb.ot_font_set_funcs(hbfont)
    hbfont.scale = (font["head"].unitsPerEm,) * 2
    buffer = hb.Buffer()
    buffer.add_str(WORDMARK)
    buffer.guess_segment_properties()
    hb.shape(hbfont, buffer)

    glyphs = font.getGlyphSet()
    paths = [[], []]
    scale = size / font["head"].unitsPerEm
    for i, (info, pos) in enumerate(zip(buffer.glyph_infos, buffer.glyph_positions, strict=True)):
        pen = SVGPathPen(glyphs, ntos=number)
        glyphs[font.getGlyphName(info.codepoint)].draw(TransformPen(pen, (
            scale, 0, 0, -scale, x + pos.x_offset * scale, baseline - pos.y_offset * scale,
        )))
        paths[int(info.cluster >= len("Pocket"))].append(pen.getCommands())
        x += pos.x_advance * scale
        if i < len(buffer.glyph_infos) - 1:
            x += tracking
    return ["".join(group) for group in paths], x


def main():
    heading = css_block(".brand h1")
    icon = css_block(".brand svg")
    size, padding = 56, 12
    h1_cqi = cqi(css_value(heading, "font-size"))
    mark_size = size * cqi(css_value(icon, "width")) / h1_cqi
    gap = size * cqi(capture(r"--space-md:\s*([^;]+);")) / h1_cqi
    tracking = size * cqi(css_value(heading, "letter-spacing")) / h1_cqi
    weight = int(css_value(heading, "font-weight"))
    stroke = css_value(icon, "stroke-width")
    height, baseline = 80, 57
    paths, end = outlines(padding + mark_size + gap, baseline, size, tracking, weight)
    width = int(end + padding + 0.999)
    folder = ElementTree.fromstring(
        f'<svg xmlns="{SVG[1:-1]}">' + capture(r'(<symbol id="folder".*?</symbol>)') + "</svg>"
    ).find(f"{SVG}symbol")
    assert folder is not None
    folder_paths = [node.attrib["d"] for node in folder.findall(f"{SVG}path")]
    for theme, selector in (("light", ":root"), ("dark", ':root[data-theme="dark"]')):
        palette = css_block(selector)
        ink, accent = (css_value(palette, key) for key in ("--ink", "--brand"))
        mark = ElementTree.parse(ASSETS / f"logomark-{theme}.svg")
        assert folder_paths == [node.attrib["d"] for node in mark.iter(f"{SVG}path")], "Approved folder mismatch"
        lines = [
            f'<svg xmlns="{SVG[1:-1]}" viewBox="0 0 {width} {height}" width="{width}" height="{height}" role="img" aria-labelledby="title">',
            '  <title id="title">PocketFiles</title>',
            '  <!-- Geist 600 outlines; source font license: Geist-OFL.txt. -->',
            f'  <g fill="none" stroke="{accent}" stroke-width="{stroke}" stroke-linecap="round" stroke-linejoin="round"',
            f'     transform="translate({padding} {number((height - mark_size) / 2)}) scale({number(mark_size / 24)})">',
            *(f'    <path d="{path}"/>' for path in folder_paths),
            "  </g>",
            f'  <path fill="{ink}" d="{paths[0]}"/>',
            f'  <path fill="{accent}" d="{paths[1]}"/>',
            "</svg>",
        ]
        (ASSETS / f"logo-{theme}.svg").write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
