#!/usr/bin/env python3
"""Generate ultra-crisp, original 1080x2340 (9:19.5) iOS 27 Liquid Glass
sculptural curved-sheet wallpapers with razor-sharp satin ridges, rich cast
shadows, and pearlescent rim highlights (zero text, zero UI elements).
"""

from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

OUT_DIR = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "drawable-nodpi"
W, H = 1080, 2340


def supersampled_grid():
    y = np.linspace(0.0, 1.0, H, dtype=np.float32)
    x = np.linspace(0.0, 1.0, W, dtype=np.float32)
    return np.meshgrid(x, y)


def smoothstep(edge0, edge1, x):
    t = np.clip((x - edge0) / (edge1 - edge0 + 1e-8), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def curve_dist(xx, yy, cx, cy, rx, ry, angle, wobble=0.0):
    ca, sa = np.cos(angle), np.sin(angle)
    dx = xx - cx
    dy = yy - cy
    u = (dx * ca + dy * sa) / rx
    v = (-dx * sa + dy * ca) / ry
    if wobble != 0.0:
        u = u + wobble * np.sin(v * 2.2)
    # Signed distance-like value: < 1 inside sculpted arc/sheet
    return np.sqrt(u * u + v * v), u, v


def render_sheets(cfg, seed=1):
    rng = np.random.default_rng(seed)
    xx, yy = supersampled_grid()

    # Deep atmospheric backdrop gradient
    bg_t = np.clip(0.32 * xx + 0.78 * yy, 0.0, 1.0)[..., None]
    bg0 = np.array(cfg["bg0"], dtype=np.float32)
    bg1 = np.array(cfg["bg1"], dtype=np.float32)
    bg2 = np.array(cfg["bg2"], dtype=np.float32)
    img = np.where(bg_t < 0.5, bg0 + (bg1 - bg0) * (bg_t * 2.0), bg1 + (bg2 - bg1) * ((bg_t - 0.5) * 2.0))

    # Each sheet is a crisp sculptural metallic-silk curved surface (like iOS 27's WWDC 2026 art)
    for s in cfg["sheets"]:
        r_raw, u, v = curve_dist(xx, yy, s["cx"], s["cy"], s["rx"], s["ry"], s["angle"], s.get("wobble", 0.0))
        if s.get("invert", False):
            sd = r_raw - 1.0  # >0 outside ellipse, draws outer sculpted sweep
        else:
            sd = 1.0 - r_raw  # >0 inside ellipse, draws convex curved sheet

        # Soft velvety cast shadow right along the sheet boundary onto lower layers
        sh_r, _, _ = curve_dist(
            xx - s.get("sh_x", 0.015), yy - s.get("sh_y", 0.024),
            s["cx"], s["cy"], s["rx"], s["ry"], s["angle"], s.get("wobble", 0.0)
        )
        sh_sd = (sh_r - 1.0) if s.get("invert", False) else (1.0 - sh_r)
        sh_mask = smoothstep(-s.get("sh_soft", 0.14), 0.01, sh_sd)
        # Apply shadow mostly outside/around edge underneath
        img = img * (1.0 - sh_mask[..., None] * s.get("sh_alpha", 0.58))

        # Razor-sharp antialiased edge mask
        mask = smoothstep(-0.0028, 0.0028, sd)

        # Satin shading coordinate from edge into body + directional sweep
        depth = np.clip(sd * s.get("depth_scale", 2.2), 0.0, 1.0)
        sweep_dir = u * s.get("dir_x", 0.7) + v * s.get("dir_y", -0.6)
        sheen_t = np.clip(0.50 + 0.34 * sweep_dir + 0.16 * np.sin(depth * np.pi), 0.0, 1.0)

        c_shadow = np.array(s["c_shadow"], dtype=np.float32)
        c_mid = np.array(s["c_mid"], dtype=np.float32)
        c_hi = np.array(s["c_hi"], dtype=np.float32)
        c_rim = np.array(s["c_rim"], dtype=np.float32)

        body = np.where(
            sheen_t[..., None] < 0.52,
            c_shadow + (c_mid - c_shadow) * (sheen_t[..., None] / 0.52),
            c_mid + (c_hi - c_mid) * ((sheen_t[..., None] - 0.52) / 0.48),
        )

        # Subtle concave/convex metallic silk roll-off near curved ridge
        ridge_roll = np.exp(-np.power(np.clip(sd, 0.0, 1.0) / s.get("roll_w", 0.16), 1.65))
        specular_band = np.exp(-np.power((sheen_t - s.get("spec_pos", 0.78)) / s.get("spec_w", 0.16), 2.0))
        body = body + c_hi * (specular_band[..., None] * s.get("spec_str", 0.24))
        # Crisp bright hairline bevel right along the sculpted cut edge!
        bevel_mask = np.clip(0.35 + 0.65 * np.sin(np.arctan2(v, u) + s.get("rim_angle", 1.1)), 0.0, 1.0)
        rim_line = np.exp(-np.power(np.abs(sd - 0.005) / 0.010, 1.6)) * bevel_mask
        rim_soft = ridge_roll * bevel_mask * s.get("roll_str", 0.34)
        # Fine brushed silk depth darken right inside non-lit edges for 3D thickness
        edge_ao = np.exp(-np.power(np.clip(sd, 0.0, 1.0) / 0.075, 1.4)) * (1.0 - bevel_mask) * s.get("ao_str", 0.32)

        sheet_rgb = body * (1.0 - edge_ao[..., None]) + c_rim * (rim_line[..., None] * s.get("rim_str", 0.82) + rim_soft[..., None])

        alpha = mask[..., None] * s.get("opacity", 1.0)
        img = img * (1.0 - alpha) + sheet_rgb * alpha

    # Delicate overall sculptural vignette + rich contrast
    vignette = 1.0 - 0.18 * np.power(np.clip((yy - 0.55) / 0.45, 0.0, 1.0), 1.6)
    img = img * vignette[..., None]
    img = np.clip(img, 0.0, 1.0)

    # Gentle cinematic tone curve
    img = 0.22 * (img * img * (3.0 - 2.0 * img)) + 0.78 * img

    # Fine anti-banding micro-grain
    img = np.clip(img + rng.normal(0.0, 0.0042, img.shape).astype(np.float32), 0.0, 1.0)

    pil = Image.fromarray((img * 255.0 + 0.5).astype(np.uint8), mode="RGB")
    # Whisper of optical bloom on specular rims only
    bloom = pil.filter(ImageFilter.GaussianBlur(radius=7))
    a = np.asarray(pil, dtype=np.float32)
    b = np.asarray(bloom, dtype=np.float32)
    hi_bloom = np.maximum(b - 175.0, 0.0) * 0.24
    return Image.fromarray(np.clip(a + hi_bloom, 0.0, 255.0).astype(np.uint8), mode="RGB")


BRONZE_CFG = {
    "bg0": (0.28, 0.22, 0.17),
    "bg1": (0.18, 0.16, 0.15),
    "bg2": (0.11, 0.11, 0.13),
    "sheets": [
        # Upper warm champagne metallic arch sweeping left->center
        dict(cx=0.14, cy=0.14, rx=0.68, ry=0.38, angle=0.52, wobble=0.06, invert=False,
             c_shadow=(0.30, 0.23, 0.16), c_mid=(0.56, 0.46, 0.35), c_hi=(0.82, 0.72, 0.58), c_rim=(1.0, 0.95, 0.87),
             dir_x=0.75, dir_y=-0.55, rim_angle=1.8, rim_str=0.86, roll_str=0.36, spec_str=0.22, sh_alpha=0.58, sh_y=0.03),
        # Giant deep slate-espresso curved backdrop sheet cutting vertically on left
        dict(cx=-0.26, cy=0.44, rx=0.64, ry=0.66, angle=-0.28, wobble=0.05, invert=False,
             c_shadow=(0.15, 0.13, 0.12), c_mid=(0.38, 0.32, 0.27), c_hi=(0.66, 0.57, 0.46), c_rim=(0.98, 0.92, 0.83),
             dir_x=0.85, dir_y=-0.35, rim_angle=0.2, rim_str=0.78, roll_str=0.30, spec_str=0.20, sh_alpha=0.62, sh_x=0.025),
        # Iconic wide sweeping silk bronze mid-ribbon from bottom-left to right
        dict(cx=0.68, cy=0.40, rx=0.78, ry=0.42, angle=-0.68, wobble=0.07, invert=False,
             c_shadow=(0.24, 0.19, 0.15), c_mid=(0.52, 0.42, 0.32), c_hi=(0.79, 0.69, 0.56), c_rim=(1.0, 0.96, 0.88),
             dir_x=-0.5, dir_y=-0.8, rim_angle=2.4, rim_str=0.88, roll_str=0.42, spec_str=0.28, sh_alpha=0.64, sh_y=0.028),
        # Lower foreground sculptural charcoal-taupe wave (anchors Dock + Search pill cleanly!)
        dict(cx=0.54, cy=0.92, rx=0.96, ry=0.43, angle=0.18, wobble=0.08, invert=False,
             c_shadow=(0.14, 0.13, 0.15), c_mid=(0.29, 0.26, 0.26), c_hi=(0.58, 0.52, 0.47), c_rim=(0.96, 0.92, 0.86),
             dir_x=0.25, dir_y=-0.95, rim_angle=1.55, rim_str=0.85, roll_str=0.38, spec_str=0.22, sh_alpha=0.68, sh_y=-0.025),
        # Sharp foreground translucent obsidian-bronze ribbon sweeping lower-right edge
        dict(cx=1.08, cy=0.69, rx=0.58, ry=0.50, angle=0.45, wobble=0.05, invert=False,
             c_shadow=(0.12, 0.12, 0.14), c_mid=(0.24, 0.23, 0.24), c_hi=(0.62, 0.55, 0.47), c_rim=(1.0, 0.96, 0.90),
             dir_x=-0.8, dir_y=-0.55, rim_angle=3.1, rim_str=0.90, roll_str=0.40, spec_str=0.26, sh_alpha=0.66, sh_x=-0.02),
        # Delicate champagne glass highlight crescent tucking behind upper-right Clock widget
        dict(cx=0.96, cy=0.18, rx=0.50, ry=0.34, angle=-0.55, wobble=0.04, invert=False,
             c_shadow=(0.22, 0.18, 0.15), c_mid=(0.48, 0.40, 0.32), c_hi=(0.80, 0.72, 0.60), c_rim=(1.0, 0.97, 0.91),
             dir_x=-0.6, dir_y=0.75, rim_angle=2.8, rim_str=0.84, roll_str=0.35, spec_str=0.25, sh_alpha=0.52, sh_x=-0.015),
    ],
}

CRYSTAL_CFG = {
    "bg0": (0.06, 0.07, 0.09),
    "bg1": (0.04, 0.045, 0.06),
    "bg2": (0.02, 0.022, 0.03),
    "sheets": [
        dict(cx=0.18, cy=0.16, rx=0.68, ry=0.40, angle=0.48, wobble=0.06,
             c_shadow=(0.05, 0.06, 0.08), c_mid=(0.14, 0.16, 0.20), c_hi=(0.38, 0.42, 0.49), c_rim=(0.94, 0.96, 1.0),
             dir_x=0.75, dir_y=-0.55, rim_angle=1.8, rim_str=0.92, roll_str=0.44, spec_str=0.28, sh_alpha=0.72),
        dict(cx=-0.24, cy=0.46, rx=0.62, ry=0.64, angle=-0.24, wobble=0.05,
             c_shadow=(0.03, 0.035, 0.045), c_mid=(0.11, 0.13, 0.16), c_hi=(0.32, 0.36, 0.42), c_rim=(0.90, 0.94, 1.0),
             dir_x=0.85, dir_y=-0.35, rim_angle=0.2, rim_str=0.85, roll_str=0.38, spec_str=0.24, sh_alpha=0.75, sh_x=0.024),
        dict(cx=0.70, cy=0.42, rx=0.76, ry=0.40, angle=-0.64, wobble=0.07,
             c_shadow=(0.04, 0.045, 0.06), c_mid=(0.13, 0.15, 0.185), c_hi=(0.36, 0.41, 0.48), c_rim=(0.95, 0.97, 1.0),
             dir_x=-0.5, dir_y=-0.8, rim_angle=2.4, rim_str=0.94, roll_str=0.46, spec_str=0.30, sh_alpha=0.76, sh_y=0.026),
        dict(cx=0.52, cy=0.92, rx=0.95, ry=0.43, angle=0.16, wobble=0.08,
             c_shadow=(0.025, 0.028, 0.038), c_mid=(0.09, 0.105, 0.135), c_hi=(0.28, 0.32, 0.39), c_rim=(0.92, 0.95, 1.0),
             dir_x=0.25, dir_y=-0.95, rim_angle=1.55, rim_str=0.88, roll_str=0.40, spec_str=0.24, sh_alpha=0.78, sh_y=-0.024),
        dict(cx=1.06, cy=0.69, rx=0.56, ry=0.49, angle=0.42, wobble=0.05,
             c_shadow=(0.03, 0.032, 0.042), c_mid=(0.10, 0.115, 0.145), c_hi=(0.33, 0.37, 0.44), c_rim=(0.96, 0.98, 1.0),
             dir_x=-0.8, dir_y=-0.55, rim_angle=3.1, rim_str=0.96, roll_str=0.42, spec_str=0.28, sh_alpha=0.72, sh_x=-0.02),
    ],
}

IRIDESCENT_CFG = {
    "bg0": (0.11, 0.16, 0.28),
    "bg1": (0.09, 0.14, 0.24),
    "bg2": (0.05, 0.08, 0.15),
    "sheets": [
        dict(cx=0.16, cy=0.15, rx=0.68, ry=0.39, angle=0.50, wobble=0.06,
             c_shadow=(0.11, 0.17, 0.30), c_mid=(0.26, 0.40, 0.58), c_hi=(0.54, 0.67, 0.80), c_rim=(0.94, 0.97, 1.0),
             dir_x=0.75, dir_y=-0.55, rim_angle=1.8, rim_str=0.80, roll_str=0.22, spec_str=0.16, sh_alpha=0.58),
        dict(cx=-0.24, cy=0.45, rx=0.62, ry=0.65, angle=-0.26, wobble=0.05,
             c_shadow=(0.13, 0.12, 0.26), c_mid=(0.30, 0.32, 0.54), c_hi=(0.58, 0.59, 0.78), c_rim=(0.92, 0.94, 1.0),
             dir_x=0.85, dir_y=-0.35, rim_angle=0.2, rim_str=0.78, roll_str=0.22, spec_str=0.15, sh_alpha=0.62, sh_x=0.024),
        dict(cx=0.68, cy=0.41, rx=0.78, ry=0.42, angle=-0.66, wobble=0.07,
             c_shadow=(0.10, 0.19, 0.30), c_mid=(0.24, 0.44, 0.60), c_hi=(0.54, 0.70, 0.82), c_rim=(0.95, 0.98, 1.0),
             dir_x=-0.5, dir_y=-0.8, rim_angle=2.4, rim_str=0.82, roll_str=0.24, spec_str=0.16, sh_alpha=0.62, sh_y=0.026),
        dict(cx=0.54, cy=0.92, rx=0.96, ry=0.44, angle=0.18, wobble=0.08,
             c_shadow=(0.07, 0.09, 0.18), c_mid=(0.18, 0.24, 0.39), c_hi=(0.42, 0.52, 0.70), c_rim=(0.90, 0.94, 1.0),
             dir_x=0.25, dir_y=-0.95, rim_angle=1.55, rim_str=0.78, roll_str=0.24, spec_str=0.16, sh_alpha=0.64, sh_y=-0.024),
        dict(cx=1.06, cy=0.69, rx=0.58, ry=0.50, angle=0.44, wobble=0.05,
             c_shadow=(0.10, 0.12, 0.22), c_mid=(0.24, 0.33, 0.52), c_hi=(0.52, 0.64, 0.78), c_rim=(0.92, 0.96, 1.0),
             dir_x=-0.8, dir_y=-0.55, rim_angle=3.1, rim_str=0.82, roll_str=0.24, spec_str=0.16, sh_alpha=0.62, sh_x=-0.02),
    ],
}


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, cfg, seed in [
        ("wallpaper_silk_bronze.jpg", BRONZE_CFG, 11),
        ("wallpaper_black_crystal.jpg", CRYSTAL_CFG, 22),
        ("wallpaper_iridescent_glass.jpg", IRIDESCENT_CFG, 33),
    ]:
        out = OUT_DIR / name
        render_sheets(cfg, seed=seed).save(out, format="JPEG", quality=93, optimize=True, progressive=True)
        print(f"Wrote {out} ({out.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
