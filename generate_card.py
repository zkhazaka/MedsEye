from PIL import Image, ImageDraw, ImageFont
import math, os

W, H = 560, 280

# ── Colours ───────────────────────────────────────────────────────────────────
BG          = (2,   8,  16)
TEAL        = (0,  195, 167)
TEAL_DIM    = (0,  195, 167, 60)
WHITE       = (255, 255, 255)
WHITE_35    = (255, 255, 255, 90)
WHITE_22    = (255, 255, 255, 56)
WHITE_15    = (255, 255, 255, 38)
KICKER_COL  = (0,  195, 167, 178)
TAGLINE_COL = (255, 255, 255, 90)

# ── Canvas ────────────────────────────────────────────────────────────────────
img  = Image.new("RGBA", (W, H), BG)
base = Image.new("RGBA", (W, H), (0, 0, 0, 0))   # compositing layer

def radial_gradient(cx, cy, rx, ry, color_rgba, steps=80):
    """Paint a soft elliptical glow onto `base`."""
    r, g, b, max_a = color_rgba
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for i in range(steps, 0, -1):
        t   = i / steps
        a   = int(max_a * (1 - t) * (1 - t))
        ex  = int(rx * t)
        ey  = int(ry * t)
        box = [cx - ex, cy - ey, cx + ex, cy + ey]
        d.ellipse(box, fill=(r, g, b, a))
    return layer

# ── Background gradients ──────────────────────────────────────────────────────
glow1 = radial_gradient(-40, 140, 340, 240, (0, 195, 167, 46))
glow2 = radial_gradient(560, 280, 240, 180, (0, 100, 220, 28))
img   = Image.alpha_composite(img.convert("RGBA"), glow1)
img   = Image.alpha_composite(img, glow2)

draw = ImageDraw.Draw(img, "RGBA")

# ── Grid ──────────────────────────────────────────────────────────────────────
GRID = 32
for x in range(0, W + GRID, GRID):
    # fade alpha left→right
    t = x / W
    a = max(0, int(24 * (1 - t * 1.4)))
    draw.line([(x, 0), (x, H)], fill=(0, 195, 167, a), width=1)
for y in range(0, H + GRID, GRID):
    t = y / H
    a = max(0, int(24 * (1 - t * 0.8)))
    draw.line([(0, y), (W, y)], fill=(0, 195, 167, a), width=1)

# ── Left accent bar ───────────────────────────────────────────────────────────
for y in range(H):
    t   = y / H
    env = math.sin(t * math.pi)          # 0 → 1 → 0
    a   = int(255 * env)
    draw.line([(0, y), (2, y)], fill=(0, 195, 167, a), width=1)

# ── Top scan line ─────────────────────────────────────────────────────────────
for x in range(W):
    t = x / W
    if 0.15 < t < 0.85:
        env = math.sin((t - 0.15) / 0.70 * math.pi)
        a   = int(160 * env)
    else:
        a = 0
    draw.point((x, 0), fill=(0, 195, 167, a))

# ── Corner brackets ───────────────────────────────────────────────────────────
BL, BS = 14, 1           # bracket length, stroke width
M      = 12              # margin from edge
bc     = (0, 195, 167, 128)
corners = [(M, M), (W-M, M), (M, H-M), (W-M, H-M)]
for cx, cy in corners:
    sx = 1 if cx == M else -1
    sy = 1 if cy == M else -1
    draw.line([(cx, cy), (cx + sx*BL, cy)], fill=bc, width=BS)
    draw.line([(cx, cy), (cx, cy + sy*BL)], fill=bc, width=BS)

# ── Dot matrix (top-right decoration) ────────────────────────────────────────
for row in range(5):
    for col in range(6):
        dx = W - 48 + col * 9
        dy = 26 + row * 9
        draw.ellipse([dx, dy, dx+2, dy+2], fill=(0, 195, 167, 55))

# ── Fonts ─────────────────────────────────────────────────────────────────────
def get_font(size, bold=False):
    candidates = [
        "/System/Library/Fonts/Helvetica.ttc",
        "/System/Library/Fonts/HelveticaNeue.ttc",
        "/System/Library/Fonts/SFNSDisplay.ttf",
        "/System/Library/Fonts/SFNSText.ttf",
        "/Library/Fonts/Arial Bold.ttf" if bold else "/Library/Fonts/Arial.ttf",
        "/System/Library/Fonts/Supplemental/Arial Bold.ttf" if bold else "/System/Library/Fonts/Supplemental/Arial.ttf",
    ]
    for path in candidates:
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size)
            except Exception:
                continue
    return ImageFont.load_default()

font_kicker  = get_font(9)
font_name_lg = get_font(62, bold=True)
font_tagline = get_font(11)
font_badge   = get_font(11, bold=True)
font_bottom  = get_font(9)

# ── Eye + pill icon (pure geometry) ──────────────────────────────────────────
IX, IY = 44, 62          # icon top-left
IW, IH = 118, 118
CX, CY = IX + IW//2, IY + IH//2   # icon centre

# Outer ring
draw.ellipse([CX-56, CY-56, CX+56, CY+56], outline=(0,195,167,46), width=1)
# Dashed inner ring – manual dashes
for angle_deg in range(0, 360, 12):
    a1 = math.radians(angle_deg)
    a2 = math.radians(angle_deg + 7)
    r  = 46
    draw.arc([CX-r, CY-r, CX+r, CY+r], angle_deg, angle_deg+7,
             fill=(0, 195, 167, 30), width=1)

# Eye whites – approximated with a series of arcs using a bezier-like shape
def eye_path(cx, cy, w, h):
    """Return list of (x,y) for an eye shape, half above half below."""
    pts = []
    for i in range(181):
        a = math.radians(i)
        # upper arc – taller
        x = cx + (w//2) * math.cos(a)
        y = cy - (h//2) * math.sin(a)
        pts.append((x, y))
    for i in range(180, -1, -1):
        a = math.radians(i)
        # lower arc – same height (symmetric)
        x = cx + (w//2) * math.cos(a)
        y = cy + (h//2) * math.sin(a)
        pts.append((x, y))
    return pts

eye_pts = eye_path(CX, CY, 92, 48)
draw.polygon(eye_pts, outline=(0, 195, 167, 200), fill=(0, 195, 167, 12))

# Iris ring
R_IRIS = 18
draw.ellipse([CX-R_IRIS, CY-R_IRIS, CX+R_IRIS, CY+R_IRIS],
             outline=(0, 195, 167, 220), width=2)
draw.ellipse([CX-R_IRIS+1, CY-R_IRIS+1, CX+R_IRIS-1, CY+R_IRIS-1],
             fill=(0, 195, 167, 15))

# Crosshair ticks on iris
tick = 5
draw.line([(CX, CY-R_IRIS-1), (CX, CY-R_IRIS-1-tick)], fill=(0,195,167,128), width=1)
draw.line([(CX, CY+R_IRIS+1), (CX, CY+R_IRIS+1+tick)], fill=(0,195,167,128), width=1)
draw.line([(CX-R_IRIS-1, CY), (CX-R_IRIS-1-tick, CY)], fill=(0,195,167,128), width=1)
draw.line([(CX+R_IRIS+1, CY), (CX+R_IRIS+1+tick, CY)], fill=(0,195,167,128), width=1)

# Pill inside iris
PW, PH = 26, 8
PR = PH // 2
px1, py1 = CX - PW//2, CY - PH//2
px2, py2 = CX + PW//2, CY + PH//2
# pill background fill
draw.rounded_rectangle([px1, py1, px2, py2], radius=PR, fill=(0, 195, 167, 242))
# shine on left half
draw.rounded_rectangle([px1, py1, CX, py2], radius=PR, fill=(255,255,255,38))

# Pupil
draw.ellipse([CX-3, CY-3, CX+3, CY+3], fill=BG)

# Eyelash ticks (top / bottom / sides of eye)
for angle_deg, length in [(90, 9), (60, 6), (120, 6), (270, 6)]:
    a   = math.radians(angle_deg)
    r1  = 25       # start from inner eye boundary
    r2  = r1 + length
    x1  = CX + r1 * math.cos(math.radians(90 - angle_deg))
    y1  = CY - r1 * math.sin(math.radians(90 - angle_deg)) + (0 if angle_deg == 90 else 0)
    x2  = CX + r2 * math.cos(math.radians(90 - angle_deg))
    y2  = CY - r2 * math.sin(math.radians(90 - angle_deg))
    al  = 100 if length == 9 else 65
    draw.line([(x1, y1), (x2, y2)], fill=(0,195,167,al), width=1)

# ── Text layout ───────────────────────────────────────────────────────────────
TX = IX + IW + 28          # text start x
TY_TOP = 62                # text start y

# Kicker
kicker_text = "AI · HEALTH · LEBANON"
draw.text((TX, TY_TOP), kicker_text, font=font_kicker,
          fill=(0, 195, 167, 178))

# App name  "Meds" + "Eye"
name_y = TY_TOP + 16
meds_w  = draw.textlength("Meds", font=font_name_lg)
draw.text((TX,          name_y), "Meds", font=font_name_lg, fill=WHITE)
draw.text((TX + meds_w, name_y), "Eye",  font=font_name_lg,
          fill=(0, 195, 167, 255))

# Tagline
tagline_y = name_y + 68
draw.text((TX, tagline_y), "AI DRUG SAFETY  ·  LEBANON",
          font=font_tagline, fill=(255, 255, 255, 88))

# Badges
badge_y = tagline_y + 20
# Gemma badge — dark text on solid teal fill
gm_text = "POWERED BY GEMMA 4"
gm_w    = int(draw.textlength(gm_text, font=font_badge)) + 24
draw.rounded_rectangle([TX, badge_y, TX + gm_w, badge_y + 22],
                        radius=4, fill=(0, 195, 167, 220),
                        outline=(0, 195, 167, 255), width=1)
draw.text((TX + 12, badge_y + 5), gm_text, font=font_badge,
          fill=(2, 18, 30, 255))

# Offline badge — white text, no fill (transparent), white outline
od_text = "100% ON-DEVICE"
od_x    = TX + gm_w + 10
od_w    = int(draw.textlength(od_text, font=font_badge)) + 24

# Composite a semi-transparent badge background via a separate layer
od_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
ImageDraw.Draw(od_layer).rounded_rectangle(
    [od_x, badge_y, od_x + od_w, badge_y + 22],
    radius=4, fill=(255, 255, 255, 18), outline=(255, 255, 255, 140), width=1
)
img = Image.alpha_composite(img, od_layer)
draw = ImageDraw.Draw(img, "RGBA")

draw.text((od_x + 12, badge_y + 5), od_text, font=font_badge,
          fill=(220, 220, 220, 255))

# ── Bottom bar ────────────────────────────────────────────────────────────────
BAR_Y = H - 36
draw.line([(0, BAR_Y), (W, BAR_Y)], fill=(0, 195, 167, 26), width=1)

# subtle bar background
bar_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
ImageDraw.Draw(bar_layer).rectangle([0, BAR_Y, W, H], fill=(0, 195, 167, 6))
img = Image.alpha_composite(img, bar_layer)
draw = ImageDraw.Draw(img, "RGBA")

left_text = "GEMMA 4 GOOD  HACKATHON"
draw.text((44, BAR_Y + 13), left_text, font=font_bottom,
          fill=(255, 255, 255, 56))
# highlight "GEMMA 4 GOOD"
draw.text((44, BAR_Y + 13), "GEMMA 4 GOOD", font=font_bottom,
          fill=(0, 195, 167, 153))

draw.text((W - 60, BAR_Y + 13), "v1.0.0  ·  2025", font=font_bottom,
          fill=(255, 255, 255, 38))

# ── Save ──────────────────────────────────────────────────────────────────────
out = img.convert("RGB")
out_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "card.png")
out.save(out_path, "PNG", optimize=True)
print(f"Saved → {out_path}")
print(f"Size: {out.size}")
