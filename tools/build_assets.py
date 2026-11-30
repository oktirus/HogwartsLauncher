"""Full v1.0.0 asset build pipeline for HogwartsCinemaLauncher (Гоґвортс · Кінохроніки).

Processes:
- 8 cinematic 35mm Hogwarts wallpapers (1920x1080 JPEG + 420x236 WebP thumbnails)
- 20 free-form movie-prop icons across 5 palette-grouped chroma-key sheets (#FF00FF / #00FF00)
  with analytical un-premultiplication, despill, 2D BFS segmentation, and 3-backdrop diagnostics
- 1x2 photorealistic 24K Golden Snitch sprite pair (shared_scale)
- Full "Політ над замком" runner assets: cosine-wraparound seamless skyline panorama,
  Harry on broom (5 motion + 2 slide), Hedwig (5 motion + 2 slide), and 3 obstacle props
- Verifies all 3 OGG OST loops + 19 WAV SFX (does NOT overwrite authentic mastered audio)
- Emits docs/asset-manifest.json with SHA-256 hashes.
"""
from collections import deque
from pathlib import Path
import hashlib
import json
import math

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
ART = ROOT / "art" / "originals"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
VERIF = ROOT / "verification"
DOCS = ROOT / "docs"

SCENES = [
    ("hogwarts_lake", "scenes/scene-hogwarts_lake_cinema_raw.jpg"),
    ("great_hall", "scenes/scene-great_hall_cinema_raw.jpg"),
    ("diagon_alley", "scenes/scene-diagon_alley_cinema_raw.jpg"),
    ("hogwarts_express", "scenes/scene-hogwarts_express_cinema_raw.jpg"),
    ("library_candles", "scenes/scene-library_candles_cinema_raw.jpg"),
    ("burrow_garden", "scenes/scene-burrow_garden_cinema_raw.jpg"),
    ("quidditch_twilight", "scenes/scene-quidditch_twilight_cinema_raw.jpg"),
    ("hogsmeade_winter", "scenes/scene-hogsmeade_winter_cinema_raw.jpg"),
]

ICON_SHEETS = [
    ("sheet1", "icon_sheets/hogwarts_cinema_props_v1.jpg", "magenta", ["uakino", "lampa", "kodi", "archive"], 0.0),
    ("sheet2_red", "icon_sheets/hogwarts_cinema_props_sheet2_red.jpg", "green", ["smarttube", "youtube", "netflix", "crunchyroll"], 0.21),
    ("sheet3_blue", "icon_sheets/hogwarts_cinema_props_sheet3_blue.jpg", "magenta", ["kyivstar", "primevideo", "disneyplus", "jellyfin"], 0.0),
    ("sheet4_emerald", "icon_sheets/hogwarts_cinema_props_sheet4_emerald.jpg", "magenta", ["spotify", "megogo", "sweettv", "plex"], 0.175),
    ("sheet5_utils", "icon_sheets/hogwarts_cinema_props_sheet5_utils.jpg", "magenta", ["vlc", "tvbro", "sendfiles", "xplore"], 0.0),
]


def sha256_file(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def chroma_key_magenta_with_despill(img: Image.Image) -> Image.Image:
    """Analytical #FF00FF chroma key + un-premultiplication + magenta despill."""
    rgb = img.convert("RGB")
    w, h = rgb.size
    src = list(rgb.getdata())

    corners = [src[0], src[w - 1], src[(h - 1) * w], src[h * w - 1]]
    bg_r = sum(c[0] for c in corners) / 4.0
    bg_g = sum(c[1] for c in corners) / 4.0
    bg_b = sum(c[2] for c in corners) / 4.0
    bg_m = min(bg_r, bg_b) - bg_g
    high_m = max(180.0, bg_m - 22.0)
    low_m = 22.0

    out = [(0, 0, 0, 0)] * (w * h)
    for idx, (r, g, b) in enumerate(src):
        rb_min = r if r < b else b
        m = rb_min - g
        if m >= high_m:
            out[idx] = (0, 0, 0, 0)
            continue
        if m <= low_m:
            if m > 10:
                cap = g + 10
                out[idx] = (min(r, cap), g, min(b, cap), 255)
            else:
                out[idx] = (r, g, b, 255)
            continue

        alpha_f = max(0.0, min(1.0, (high_m - m) / (high_m - low_m)))
        a = int(round(alpha_f * 255))
        if a <= 6:
            out[idx] = (0, 0, 0, 0)
            continue

        inv = 1.0 - alpha_f
        ur = max(0.0, min(255.0, (r - bg_r * inv) / alpha_f))
        ug = max(0.0, min(255.0, (g - bg_g * inv) / alpha_f))
        ub = max(0.0, min(255.0, (b - bg_b * inv) / alpha_f))
        if min(ur, ub) > ug + 6:
            cap = ug + 6
            ur = min(ur, cap)
            ub = min(ub, cap)
        out[idx] = (int(round(ur)), int(round(ug)), int(round(ub)), a)

    rgba = Image.new("RGBA", (w, h))
    rgba.putdata(out)
    return rgba


def chroma_key_green_with_despill(img: Image.Image, low_g: float = 16.0, high_g: float = 92.0) -> Image.Image:
    """Analytical #00FF00 chroma key + un-premultiplication + green despill."""
    rgb = img.convert("RGB")
    w, h = rgb.size
    src = list(rgb.getdata())

    corners = [src[0], src[w - 1], src[(h - 1) * w], src[h * w - 1]]
    bg_r = sum(c[0] for c in corners) / 4.0
    bg_g = sum(c[1] for c in corners) / 4.0
    bg_b = sum(c[2] for c in corners) / 4.0
    bg_greenness = bg_g - max(bg_r, bg_b)
    eff_high_g = min(high_g, max(48.0, bg_greenness - 16.0))
    eff_low_g = min(low_g, eff_high_g * 0.28)

    out = [(0, 0, 0, 0)] * (w * h)
    for idx, (r, g, b) in enumerate(src):
        rb_max = r if r > b else b
        greenness = g - rb_max
        if greenness >= eff_high_g:
            out[idx] = (0, 0, 0, 0)
            continue
        if greenness <= eff_low_g:
            if greenness > 6 and g > rb_max:
                ng = int(round(rb_max + (greenness - 6) * 0.35))
                out[idx] = (r, ng, b, 255)
            else:
                out[idx] = (r, g, b, 255)
            continue

        t = (eff_high_g - greenness) / (eff_high_g - eff_low_g)
        alpha_f = max(0.0, min(1.0, t ** 1.15))
        a = int(round(alpha_f * 255))
        if a <= 4:
            out[idx] = (0, 0, 0, 0)
            continue

        inv = 1.0 - alpha_f
        ur = max(0.0, min(255.0, (r - bg_r * inv) / alpha_f))
        ub = max(0.0, min(255.0, (b - bg_b * inv) / alpha_f))
        ug = max(0.0, min(max(ur, ub), (g - bg_g * inv) / alpha_f))
        out[idx] = (int(round(ur)), int(round(ug)), int(round(ub)), a)

    rgba = Image.new("RGBA", (w, h))
    rgba.putdata(out)
    return rgba


def chroma_key(img: Image.Image, key_mode: str) -> Image.Image:
    if key_mode == "green":
        return chroma_key_green_with_despill(img)
    return chroma_key_magenta_with_despill(img)


def segment_bfs_components(rgba: Image.Image, expected_count: int) -> list[Image.Image]:
    """Mask-guided 2D BFS connected-component segmentation ordered left-to-right.
    Zeros out pixels belonging to neighboring components so overlapping bounding boxes never bleed."""
    w, h = rgba.size
    ds = 2
    sw, sh = max(1, w // ds), max(1, h // ds)
    alpha_small = rgba.getchannel("A").resize((sw, sh), Image.Resampling.BILINEAR)
    px = alpha_small.load()

    labels = [[0] * sw for _ in range(sh)]
    components = []  # [comp_id, min_x, min_y, max_x, max_y, area]
    comp_id = 0
    for y in range(sh):
        for x in range(sw):
            if labels[y][x] != 0 or px[x, y] <= 18:
                continue
            comp_id += 1
            q = deque([(x, y)])
            labels[y][x] = comp_id
            min_x = max_x = x
            min_y = max_y = y
            area = 0
            while q:
                cx, cy = q.popleft()
                area += 1
                if cx < min_x: min_x = cx
                if cx > max_x: max_x = cx
                if cy < min_y: min_y = cy
                if cy > max_y: max_y = cy
                for nx, ny in ((cx - 1, cy), (cx + 1, cy), (cx, cy - 1), (cx, cy + 1)):
                    if 0 <= nx < sw and 0 <= ny < sh and labels[ny][nx] == 0 and px[nx, ny] > 18:
                        labels[ny][nx] = comp_id
                        q.append((nx, ny))
            if area >= 60:
                components.append([comp_id, min_x, min_y, max_x, max_y, area])

    components.sort(key=lambda c: c[5], reverse=True)
    if len(components) < expected_count:
        crops = []
        step = w / expected_count
        for i in range(expected_count):
            x0 = int(round(i * step))
            x1 = int(round((i + 1) * step))
            strip = rgba.crop((x0, 0, x1, h))
            bb = strip.getbbox()
            crops.append(strip.crop(bb) if bb else strip)
        return crops

    primaries = components[:expected_count]
    primaries.sort(key=lambda c: (c[1] + c[3]) * 0.5)
    owner = {p[0]: i for i, p in enumerate(primaries)}
    bounds = [[p[1], p[2], p[3], p[4]] for p in primaries]

    # Attach only tiny nearby satellite fragments (e.g. disconnected tip of broom/scarf/steam) to closest primary
    for extra in components[expected_count:]:
        cid, ex0, ey0, ex1, ey1, area = extra
        ecx = (ex0 + ex1) * 0.5
        ecy = (ey0 + ey1) * 0.5
        best_i = min(
            range(len(primaries)),
            key=lambda i: math.hypot(((bounds[i][0] + bounds[i][2]) * 0.5) - ecx, ((bounds[i][1] + bounds[i][3]) * 0.5) - ecy),
        )
        b = bounds[best_i]
        if ex1 >= b[0] - 24 and ex0 <= b[2] + 24 and ey1 >= b[1] - 28 and ey0 <= b[3] + 28:
            owner[cid] = best_i
            b[0] = min(b[0], ex0)
            b[1] = min(b[1], ey0)
            b[2] = max(b[2], ex1)
            b[3] = max(b[3], ey1)

    crops = []
    pad = 8
    for i, (min_x, min_y, max_x, max_y) in enumerate(bounds):
        sx0 = max(0, min_x - 4)
        sy0 = max(0, min_y - 4)
        sx1 = min(sw, max_x + 5)
        sy1 = min(sh, max_y + 5)

        mw = sx1 - sx0
        mh = sy1 - sy0
        own_m = Image.new("L", (mw, mh), 0)
        other_m = Image.new("L", (mw, mh), 0)
        opx = own_m.load()
        tpx = other_m.load()
        for yy in range(mh):
            row = labels[sy0 + yy]
            for xx in range(mw):
                cid = row[sx0 + xx]
                if cid == 0:
                    continue
                ow = owner.get(cid, -1)
                if ow == i:
                    opx[xx, yy] = 255
                else:
                    tpx[xx, yy] = 255

        # Dilate own mask slightly to preserve soft anti-aliased edge, minus dilated other objects
        own_dil = own_m.filter(ImageFilter.MaxFilter(5))
        other_dil = other_m.filter(ImageFilter.MaxFilter(3))
        clean_small = ImageChops.subtract(own_dil, other_dil)

        x0 = max(0, sx0 * ds)
        y0 = max(0, sy0 * ds)
        x1 = min(w, sx1 * ds)
        y1 = min(h, sy1 * ds)
        sub = rgba.crop((x0, y0, x1, y1))
        mask_full = clean_small.resize(sub.size, Image.Resampling.BILINEAR)
        new_alpha = ImageChops.multiply(sub.getchannel("A"), mask_full)
        sub.putalpha(new_alpha)
        bb = sub.getbbox()
        crops.append(sub.crop(bb) if bb else sub)
    return crops


def fit_square_rgba(crop: Image.Image, canvas_size: int = 256, inner: int = 238) -> Image.Image:
    cw, ch = crop.size
    if cw <= 0 or ch <= 0:
        return Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    scale = min(inner / cw, inner / ch)
    nw = max(1, int(round(cw * scale)))
    nh = max(1, int(round(ch * scale)))
    resized = crop.resize((nw, nh), Image.Resampling.LANCZOS)
    out = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    ox = (canvas_size - nw) // 2
    oy = (canvas_size - nh) // 2
    out.paste(resized, (ox, oy), resized)
    return out


def fit_shared_scale(crops: list[Image.Image], canvas_size: int = 384, fill_ratio: float = 0.90, align_bottom: bool = False) -> list[Image.Image]:
    """Normalize multiple poses of the SAME character with ONE shared scale."""
    max_dim = max(max(c.size[0], c.size[1]) for c in crops)
    target = int(round(canvas_size * fill_ratio))
    scale = target / max(1, max_dim)
    results = []
    for c in crops:
        nw = max(1, int(round(c.size[0] * scale)))
        nh = max(1, int(round(c.size[1] * scale)))
        resized = c.resize((nw, nh), Image.Resampling.LANCZOS)
        out = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
        ox = (canvas_size - nw) // 2
        oy = (canvas_size - nh - int(canvas_size * 0.04)) if align_bottom else (canvas_size - nh) // 2
        out.paste(resized, (ox, max(0, oy)), resized)
        results.append(out)
    return results


def pack_horizontal_atlas(frames: list[Image.Image]) -> Image.Image:
    if not frames:
        raise ValueError("Empty frame list")
    fw, fh = frames[0].size
    atlas = Image.new("RGBA", (fw * len(frames), fh), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        atlas.paste(f, (i * fw, 0), f)
    return atlas


def make_seamless_horizontal(img: Image.Image, target_w: int = 1280, target_h: int = 540, blend_ratio: float = 0.12) -> Image.Image:
    """Create a 100% seamless horizontally tileable panorama using cosine wraparound crossfade."""
    src = cover_crop_16_9(img, target_w, target_h).convert("RGB")
    w, h = src.size
    bw = max(16, int(w * blend_ratio))
    # Shift image by w//2 so original outer edges meet in the middle, then blend seam smoothly
    shifted = Image.new("RGB", (w, h))
    half = w // 2
    shifted.paste(src.crop((half, 0, w, h)), (0, 0))
    shifted.paste(src.crop((0, 0, half, h)), (w - half, 0))

    px_orig = src.load()
    px_sh = shifted.load()
    out = shifted.copy()
    px_out = out.load()

    # Crossfade across the center seam of `shifted` using pixels from `src`
    seam_start = half - bw
    for x in range(seam_start, half + bw):
        if 0 <= x < w:
            t = (x - seam_start) / (2.0 * bw)
            # Smooth raised-cosine bell peaking at 1.0 on the seam (t=0.5), 0.0 at edges
            alpha = 0.5 * (1.0 - math.cos(2.0 * math.pi * t))
            for y in range(h):
                r1, g1, b1 = px_sh[x, y]
                r2, g2, b2 = px_orig[x, y]
                px_out[x, y] = (
                    int(round(r1 * (1.0 - alpha) + r2 * alpha)),
                    int(round(g1 * (1.0 - alpha) + g2 * alpha)),
                    int(round(b1 * (1.0 - alpha) + b2 * alpha)),
                )
    return out


def make_checkerboard(w: int, h: int, cell: int = 16) -> Image.Image:
    img = Image.new("RGB", (w, h), (150, 150, 150))
    draw = ImageDraw.Draw(img)
    for y in range(0, h, cell):
        for x in range(0, w, cell):
            if ((x // cell) + (y // cell)) % 2 == 1:
                draw.rectangle([x, y, x + cell - 1, y + cell - 1], fill=(190, 190, 190))
    return img


def build_three_backdrop_diagnostic(sprites: list[tuple[str, Image.Image]], out_path: Path, tile: int = 256) -> None:
    if not sprites:
        return
    pad = 16
    cols = len(sprites)
    row_h = tile + pad * 2
    w = cols * (tile + pad) + pad
    h = row_h * 3

    sheet = Image.new("RGB", (w, h), (8, 16, 24))
    sheet.paste(make_checkerboard(w, row_h), (0, 0))
    draw = ImageDraw.Draw(sheet)
    draw.rectangle([0, row_h, w, row_h * 2], fill=(8, 16, 24))
    draw.rectangle([0, row_h * 2, w, row_h * 3], fill=(226, 236, 245))

    for col, (label, sp) in enumerate(sprites):
        thumb = sp.resize((tile, tile), Image.Resampling.LANCZOS) if sp.size != (tile, tile) else sp
        x = pad + col * (tile + pad)
        for r in range(3):
            y = r * row_h + pad
            sheet.paste(thumb, (x, y), thumb)
            text_color = (230, 239, 247) if r != 2 else (14, 24, 34)
            draw.text((x + 6, y + 4), label, fill=text_color)

    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path, "PNG")


def build_grid_contact_sheet(items: list[tuple[str, Image.Image]], out_path: Path, cols: int = 5, tile: int = 200) -> None:
    if not items:
        return
    pad = 16
    rows = math.ceil(len(items) / cols)
    w = cols * (tile + pad) + pad
    h = rows * (tile + pad + 20) + pad
    sheet = Image.new("RGB", (w, h), (8, 16, 24))
    draw = ImageDraw.Draw(sheet)
    for idx, (label, sp) in enumerate(items):
        r, c = divmod(idx, cols)
        x = pad + c * (tile + pad)
        y = pad + r * (tile + pad + 20)
        thumb = sp.resize((tile, tile), Image.Resampling.LANCZOS) if sp.size != (tile, tile) else sp
        sheet.paste(thumb, (x, y), thumb)
        draw.text((x + 6, y + tile + 2), label, fill=(230, 239, 247))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path, "PNG")


def cover_crop_16_9(img: Image.Image, target_w: int, target_h: int) -> Image.Image:
    src = img.convert("RGB")
    sw, sh = src.size
    target_ratio = target_w / target_h
    src_ratio = sw / sh
    if src_ratio > target_ratio:
        new_w = int(round(sh * target_ratio))
        left = (sw - new_w) // 2
        src = src.crop((left, 0, left + new_w, sh))
    elif src_ratio < target_ratio:
        new_h = int(round(sw / target_ratio))
        top = (sh - new_h) // 2
        src = src.crop((0, top, sw, top + new_h))
    return src.resize((target_w, target_h), Image.Resampling.LANCZOS)


def build_all_assets() -> dict:
    manifest = {"schemaVersion": 1, "project": "HogwartsCinemaLauncher", "version": "1.0.0", "assets": []}

    # 1. All 8 Cinema 35mm Wallpapers
    scene_thumbs_diag = []
    for scene_id, rel_src in SCENES:
        scene_src = ART / rel_src
        if not scene_src.exists():
            raise FileNotFoundError(f"Missing scene original: {scene_src}")
        scene_img = Image.open(scene_src)
        scene_1080 = cover_crop_16_9(scene_img, 1920, 1080)
        scene_out = ASSETS / "scenes" / f"scene-{scene_id}.jpg"
        scene_out.parent.mkdir(parents=True, exist_ok=True)
        scene_1080.save(scene_out, "JPEG", quality=90, optimize=True, progressive=True)

        thumb_out = ASSETS / "scenes" / f"thumb-{scene_id}.webp"
        thumb_img = cover_crop_16_9(scene_img, 420, 236)
        thumb_img.save(thumb_out, "WEBP", quality=88, method=6)
        scene_thumbs_diag.append((scene_id, thumb_img.convert("RGBA")))

        manifest["assets"].append({
            "id": f"scene-{scene_id}",
            "kind": "scene",
            "originalPath": str(scene_src.relative_to(ROOT)).replace("\\", "/"),
            "runtimePath": str(scene_out.relative_to(ROOT)).replace("\\", "/"),
            "thumbPath": str(thumb_out.relative_to(ROOT)).replace("\\", "/"),
            "width": 1920, "height": 1080, "alpha": False,
            "sha256": sha256_file(scene_out),
            "status": "approved",
        })

    # 2. All 20 Free-form Cinema Movie Prop Icons (5 sheets x 4)
    all_icons_diag = []
    for sheet_id, rel_src, key_mode, icon_names, crop_top_ratio in ICON_SHEETS:
        sheet_src = ART / rel_src
        if not sheet_src.exists():
            raise FileNotFoundError(f"Missing icon sheet original: {sheet_src}")
        raw_sheet = Image.open(sheet_src)
        if crop_top_ratio > 0.0:
            rw, rh = raw_sheet.size
            raw_sheet = raw_sheet.crop((0, int(round(rh * crop_top_ratio)), rw, rh))
        sheet_rgba = chroma_key(raw_sheet, key_mode)
        icon_crops = segment_bfs_components(sheet_rgba, len(icon_names))
        sheet_diag = []
        for name, crop in zip(icon_names, icon_crops):
            final_icon = fit_square_rgba(crop, 256, 238)
            out_path = ASSETS / "icons" / f"icon-{name}.webp"
            out_path.parent.mkdir(parents=True, exist_ok=True)
            final_icon.save(out_path, "WEBP", quality=92, method=6)
            sheet_diag.append((name, final_icon))
            all_icons_diag.append((name, final_icon))
            manifest["assets"].append({
                "id": f"icon-{name}",
                "kind": "icon",
                "appKind": name,
                "keyMode": key_mode,
                "originalPath": str(sheet_src.relative_to(ROOT)).replace("\\", "/"),
                "runtimePath": str(out_path.relative_to(ROOT)).replace("\\", "/"),
                "width": 256, "height": 256, "alpha": True,
                "sha256": sha256_file(out_path),
                "status": "approved",
            })
        build_three_backdrop_diagnostic(sheet_diag, VERIF / f"diag_icons_{sheet_id}.png")
    build_grid_contact_sheet(all_icons_diag, VERIF / "diag_all_20_icons.png", cols=5, tile=192)

    # 3. 1x2 Golden Snitch sprite pair on #00FF00 (shared_scale)
    snitch_src = ART / "effects" / "cinema_snitch_v1.jpg"
    snitch_rgba = chroma_key_green_with_despill(Image.open(snitch_src))
    snitch_crops = segment_bfs_components(snitch_rgba, 2)
    snitch_norm = fit_shared_scale(snitch_crops, 384, fill_ratio=0.90)
    snitch_diag = []
    for name, sp in zip(["golden_snitch-idle", "golden_snitch-jump"], snitch_norm):
        out_path = ASSETS / "effects" / f"effect-{name}.webp"
        out_path.parent.mkdir(parents=True, exist_ok=True)
        sp.save(out_path, "WEBP", quality=92, method=6)
        snitch_diag.append((name, sp))
        manifest["assets"].append({
            "id": f"effect-{name}",
            "kind": "effect_sprite",
            "originalPath": str(snitch_src.relative_to(ROOT)).replace("\\", "/"),
            "runtimePath": str(out_path.relative_to(ROOT)).replace("\\", "/"),
            "width": 384, "height": 384, "alpha": True,
            "sha256": sha256_file(out_path),
            "status": "approved",
        })
    build_three_backdrop_diagnostic(snitch_diag, VERIF / "diag_snitch_v1.png")

    # 4. Mini-game "Політ над замком" assets (if originals present)
    game_dir = ART / "game"
    out_game = ASSETS / "game"
    out_game.mkdir(parents=True, exist_ok=True)
    runner_diag = []

    sky_src = game_dir / "hogwarts_skyline_raw.jpg"
    if sky_src.exists():
        sky_raw = Image.open(sky_src)
        sw, sh = sky_raw.size
        # Trim outer 8.5% edges where raw generator introduced faint vertical mirror strips
        sky_clean = sky_raw.crop((int(round(sw * 0.085)), 0, int(round(sw * 0.915)), sh))
        seamless = make_seamless_horizontal(sky_clean, 1280, 540, blend_ratio=0.14)
        sky_out = out_game / "hogwarts-skyline.webp"
        seamless.save(sky_out, "WEBP", quality=90, method=6)
        tiled = Image.new("RGB", (seamless.size[0] * 2, seamless.size[1]))
        tiled.paste(seamless, (0, 0))
        tiled.paste(seamless, (seamless.size[0], 0))
        VERIF.mkdir(parents=True, exist_ok=True)
        tiled.resize((1600, 338), Image.Resampling.LANCZOS).save(VERIF / "diag_skyline_tiled.png", "PNG")
        manifest["assets"].append({
            "id": "game-hogwarts-skyline",
            "kind": "game_bg",
            "originalPath": str(sky_src.relative_to(ROOT)).replace("\\", "/"),
            "runtimePath": str(sky_out.relative_to(ROOT)).replace("\\", "/"),
            "width": 1280, "height": 540, "alpha": False,
            "sha256": sha256_file(sky_out),
            "status": "approved",
        })

    for hero, suffix, count, align_bot in [
        ("harry", "motion", 5, True),
        ("harry", "slide", 2, True),
        ("hedwig", "motion", 5, False),
        ("hedwig", "slide", 2, False),
    ]:
        src_p = game_dir / f"game_{hero}_{suffix}_raw.jpg"
        if src_p.exists():
            rgba = chroma_key_green_with_despill(Image.open(src_p))
            crops = segment_bfs_components(rgba, count)
            frames = fit_shared_scale(crops, 256, fill_ratio=0.90, align_bottom=align_bot)
            atlas = pack_horizontal_atlas(frames)
            out_p = out_game / f"game-{hero}-{suffix}.webp"
            atlas.save(out_p, "WEBP", quality=90, method=6)
            runner_diag.append((f"{hero}-{suffix}-0", frames[0]))
            if len(frames) > 1:
                runner_diag.append((f"{hero}-{suffix}-last", frames[-1]))
            manifest["assets"].append({
                "id": f"game-{hero}-{suffix}",
                "kind": "game_sprite_atlas",
                "frames": count,
                "originalPath": str(src_p.relative_to(ROOT)).replace("\\", "/"),
                "runtimePath": str(out_p.relative_to(ROOT)).replace("\\", "/"),
                "width": atlas.size[0], "height": atlas.size[1], "alpha": True,
                "sha256": sha256_file(out_p),
                "status": "approved",
            })

    obs_src = game_dir / "game_obstacles_raw.jpg"
    if obs_src.exists():
        obs_rgba = chroma_key_magenta_with_despill(Image.open(obs_src))
        obs_crops = segment_bfs_components(obs_rgba, 3)
        for name, crop in zip(["cauldron", "tower", "bludger"], obs_crops):
            sp = fit_square_rgba(crop, 192, 178)
            out_p = out_game / f"obstacle-{name}.webp"
            sp.save(out_p, "WEBP", quality=92, method=6)
            runner_diag.append((f"obs-{name}", sp))
            manifest["assets"].append({
                "id": f"game-obstacle-{name}",
                "kind": "game_obstacle",
                "originalPath": str(obs_src.relative_to(ROOT)).replace("\\", "/"),
                "runtimePath": str(out_p.relative_to(ROOT)).replace("\\", "/"),
                "width": 192, "height": 192, "alpha": True,
                "sha256": sha256_file(out_p),
                "status": "approved",
            })

    if runner_diag:
        build_three_backdrop_diagnostic(runner_diag[:6], VERIF / "diag_runner_part1.png", tile=192)
        if len(runner_diag) > 6:
            build_three_backdrop_diagnostic(runner_diag[6:], VERIF / "diag_runner_part2.png", tile=192)

    # 5. Verify mastered authentic audio exists (do NOT overwrite!)
    audio_dir = ASSETS / "audio"
    required_audio = [
        "music-castle_twilight.ogg",
        "music-great_hall_candles.ogg",
        "music-hogsmeade_snow.ogg",
        "hp-ui-chime.wav",
        "hp-golden_snitch-focus.wav", "hp-golden_snitch-confirm.wav",
        "hp-patronus-focus.wav", "hp-patronus-confirm.wav",
        "hp-lumos-focus.wav", "hp-lumos-confirm.wav",
        "hp-phoenix_flame-focus.wav", "hp-phoenix_flame-confirm.wav",
        "hp-time_turner-focus.wav", "hp-time_turner-confirm.wav",
        "hp-owl_post-focus.wav", "hp-owl_post-confirm.wav",
        "runner/start.wav", "runner/jump.wav", "runner/slide.wav",
        "runner/land.wav", "runner/clear.wav", "runner/hit.wav",
    ]
    missing_audio = [rel for rel in required_audio if not (audio_dir / rel).exists()]
    if missing_audio:
        raise FileNotFoundError(f"Missing audio files: {missing_audio}")

    DOCS.mkdir(parents=True, exist_ok=True)
    (DOCS / "asset-manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"PASS: Built {len(manifest['assets'])} visual assets + verified {len(required_audio)} audio assets.")
    return manifest


if __name__ == "__main__":
    build_all_assets()
