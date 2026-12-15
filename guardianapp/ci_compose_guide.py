#!/usr/bin/env python3
# Compose event -> solution -> result triptych visuals from emulator guide screenshots.
# Runs in GitHub CI (not locally): reads screenshots/guide_*.png, writes screenshots/triptych_*.png.
# RTL order: danger (right) -> Guardian alert moment (center) -> result (left, green panel).
import os
import sys

try:
    from PIL import Image, ImageDraw, ImageFont
except Exception as e:
    print("PIL_MISSING", e)
    sys.exit(0)

SHOTS = "screenshots"

FONT_CANDIDATES = [
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "/usr/share/fonts/truetype/noto/NotoNaskhArabic-Bold.ttf",
    "/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
]

def load_font(size):
    for p in FONT_CANDIDATES:
        if os.path.exists(p):
            try:
                return ImageFont.truetype(p, size)
            except Exception:
                pass
    return ImageFont.load_default()

HAVE_RAQM = False
try:
    from PIL import features
    HAVE_RAQM = bool(features.check("raqm"))
except Exception:
    HAVE_RAQM = False
print("RAQM", HAVE_RAQM)

ARABIC_OK = False
if HAVE_RAQM:
    # libraqm shapes/bidis natively: pass logical text with direction='rtl' at draw time.
    def ar(t):
        return t.replace(" - ", " | ")
    ARABIC_OK = True
else:
    try:
        import arabic_reshaper
        from bidi.algorithm import get_display
        def ar(t):
            return get_display(arabic_reshaper.reshape(t.replace(" - ", " | ")))
        ARABIC_OK = True
    except Exception as e:
        print("ARABIC_RESHAPER_MISSING", e)
        def ar(t):
            return t.replace(" - ", " | ")
print("ARABIC_OK" if ARABIC_OK else "ARABIC_FALLBACK")

GREEN = (11, 107, 79)
GREEN_DARK = (8, 84, 62)
WHITE = (255, 255, 255)
INK = (23, 53, 42)
LIGHT = (238, 246, 241)

HEADER_H = 110
IMG_H = 1000
CAP_H = 130
PAD = 20

def fit(img, w, h):
    # Resize preserving aspect to fit inside w x h; pad with white (no cropping).
    src_w, src_h = img.size
    scale = min(w / src_w, h / src_h)
    nw, nh = max(1, int(src_w * scale + 0.5)), max(1, int(src_h * scale + 0.5))
    resized = img.resize((nw, nh), Image.LANCZOS)
    canvas = Image.new("RGB", (w, h), WHITE)
    canvas.paste(resized, ((w - nw) // 2, (h - nh) // 2))
    return canvas

def centered(draw, cx, y, text, font, fill):
    kw = {"direction": "rtl", "language": "ar"} if HAVE_RAQM else {}
    try:
        bbox = draw.textbbox((0, 0), text, font=font, **kw)
    except TypeError:
        bbox = draw.textbbox((0, 0), text, font=font)
        kw = {}
    tw = bbox[2] - bbox[0]
    draw.text((cx - tw / 2, y), text, font=font, fill=fill, **kw)

def first_existing(names):
    for n in names:
        p = os.path.join(SHOTS, n)
        if os.path.exists(p):
            return p
    return None

def triptych(out_name, title, danger_names, alert_names, cap1, cap2, result_lines):
    p1 = first_existing(danger_names)
    p2 = first_existing(alert_names)
    if not p1 or not p2:
        print("SKIP missing", out_name, p1, p2)
        return
    im1 = Image.open(p1).convert("RGB")
    im2 = Image.open(p2).convert("RGB")
    img_w = int(im1.size[0] * IMG_H / im1.size[1])
    total_w = img_w * 3 + PAD * 4
    total_h = HEADER_H + IMG_H + CAP_H + PAD * 2
    canvas = Image.new("RGB", (total_w, total_h), LIGHT)
    draw = ImageDraw.Draw(canvas)
    f_title = load_font(46)
    f_cap = load_font(30)
    f_res = load_font(34)

    draw.rectangle([0, 0, total_w, HEADER_H], fill=GREEN)
    centered(draw, total_w // 2, 28, ar(title), f_title, WHITE)

    y0 = HEADER_H + PAD
    cols_x = [PAD + img_w * 2 + PAD, PAD + img_w + PAD, PAD]
    canvas.paste(fit(im1, img_w, IMG_H), (cols_x[0], y0))
    canvas.paste(fit(im2, img_w, IMG_H), (cols_x[1], y0))
    # Result panel (left) with a drawn check (no glyph dependency).
    draw.rectangle([cols_x[2], y0, cols_x[2] + img_w, y0 + IMG_H], fill=GREEN_DARK)
    cx = cols_x[2] + img_w // 2
    cy = y0 + 190
    draw.line([(cx - 70, cy), (cx - 22, cy + 52), (cx + 78, cy - 62)], fill=WHITE, width=16, joint="curve")
    ry = y0 + 330
    for line in result_lines:
        centered(draw, cx, ry, ar(line), f_res, WHITE)
        ry += 58

    for ax in (cols_x[0] - PAD // 2, cols_x[1] - PAD // 2):
        ay = y0 + IMG_H // 2
        draw.polygon([(ax - 12, ay), (ax + 12, ay - 22), (ax + 12, ay + 22)], fill=GREEN)

    cy2 = y0 + IMG_H + 18
    centered(draw, cols_x[0] + img_w // 2, cy2, ar(cap1), f_cap, INK)
    centered(draw, cols_x[1] + img_w // 2, cy2, ar(cap2), f_cap, INK)
    centered(draw, cols_x[2] + img_w // 2, cy2, ar("حماية فعّالة"), f_cap, GREEN)
    for x in cols_x:
        draw.rectangle([x, y0, x + img_w, y0 + IMG_H], outline=GREEN, width=4)

    out = os.path.join(SHOTS, out_name)
    canvas.save(out)
    print("WROTE", out, canvas.size)

def main():
    triptych(
        "triptych_link.png",
        "الحدث: رابط مزيف على الشاشة - الحل: تنبيه فوري",
        ["guide_05_link_danger.png"],
        ["guide_06_link_alert.png", "guide_05b_link_alertmoment.png"],
        "الخطر: رابط مزيف مكتوب",
        "الحل: الحارس ينبّه فوراً",
        ["النتيجة:", "تنبيه فوري يوقفك", "قبل فتح الرابط -", "بياناتك بأمان"],
    )
    triptych(
        "triptych_nfc.png",
        "الحدث: تمرير البطاقة قرب الهاتف - الحل: تحذير فوري",
        ["guide_09_nfc_danger.png"],
        ["guide_10_nfc_alert.png", "guide_09b_nfc_alertmoment.png"],
        "الخطر: تعليمات ترحيل NFC",
        "الحل: الحارس يحذّر فوراً",
        ["النتيجة:", "لا تمرّر بطاقتك", "أبداً لأي تطبيق", "يطلب ذلك"],
    )
    triptych(
        "triptych_clipboard.png",
        "الحدث: نص حساس في الحافظة - الحل: فحص عند التركيز",
        ["guide_05_link_danger.png"],
        ["guide_08_clipboard_alert.png", "guide_07_tile_toast.png"],
        "الخطر: رابط مزيف منسوخ",
        "الحل: فحص البلاطة والتركيز",
        ["النتيجة:", "تنبيه بالحافظة", "قبل أن تلصق", "الرابط في البنك"],
    )
    triptych(
        "triptych_port.png",
        "الحدث: منفذ ADB 5555 مفتوح - الحل: كشف وتوجيه",
        ["guide_01_audit_before.png"],
        ["guide_13_port_alert.png", "guide_11_audit_after.png"],
        "الحدث: فحص الجهاز قبل الكشف",
        "الحل: تنبيه المنفذ الخبيث",
        ["النتيجة:", "كشف فوري", "مع توجيه", "للإطفاء الفوري"],
    )
    triptych(
        "triptych_features.png",
        "GuardPay DZ - الحماية الكاملة في تطبيق واحد",
        ["guide_00_home.png"],
        ["guide_02_features_top.png"],
        "الحالة: 7/7 ميزة مفعّلة",
        "الحل: جرد كامل للقدرات",
        ["النتيجة:", "كل الكشوفات", "في مكان واحد", "داخل التطبيق"],
    )
    print("COMPOSE_DONE")

if __name__ == "__main__":
    main()
