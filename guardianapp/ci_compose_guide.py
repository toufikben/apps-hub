#!/usr/bin/env python3
# Compose event -> solution -> result triptych visuals from emulator guide screenshots.
# Runs in GitHub CI (not locally): reads screenshots/guide_*.png, writes screenshots/triptych_*.png.
# RTL order: danger (right) -> Guardian alert (center) -> result (left, green outcome panel).
import os
import sys

try:
    from PIL import Image, ImageDraw, ImageFont
except Exception as e:
    print("PIL_MISSING", e)
    sys.exit(0)

SHOTS = "screenshots"

FONT_CANDIDATES = [
    "/usr/share/fonts/truetype/noto/NotoNaskhArabic-Bold.ttf",
    "/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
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

try:
    import arabic_reshaper
    from bidi.algorithm import get_display
    def ar(t):
        return get_display(arabic_reshaper.reshape(t))
except Exception:
    def ar(t):
        return t

GREEN = (11, 107, 79)
GREEN_DARK = (8, 84, 62)
WHITE = (255, 255, 255)
INK = (23, 53, 42)
LIGHT = (238, 246, 241)

HEADER_H = 110
IMG_H = 1000
CAP_H = 130
PAD = 20

def cover(img, w, h):
    # Resize (preserve aspect, center-crop) to exact w x h.
    src_w, src_h = img.size
    scale = max(w / src_w, h / src_h)
    nw, nh = int(src_w * scale + 0.5), int(src_h * scale + 0.5)
    img = img.resize((nw, nh), Image.LANCZOS)
    x = (nw - w) // 2
    y = (nh - h) // 2
    return img.crop((x, y, x + w, y + h))

def centered(draw, cx, y, text, font, fill):
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    draw.text((cx - tw / 2, y), text, font=font, fill=fill)

def triptych(out_name, title, danger_png, alert_png, cap1, cap2, result_lines):
    p1 = os.path.join(SHOTS, danger_png)
    p2 = os.path.join(SHOTS, alert_png)
    if not (os.path.exists(p1) and os.path.exists(p2)):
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
    f_check = load_font(120)

    # Header
    draw.rectangle([0, 0, total_w, HEADER_H], fill=GREEN)
    centered(draw, total_w // 2, 28, ar(title), f_title, WHITE)

    y0 = HEADER_H + PAD
    # RTL: danger at right, alert center, result panel at left.
    cols_x = [PAD + img_w * 2 + PAD, PAD + img_w + PAD, PAD]  # danger, alert, result
    canvas.paste(cover(im1, img_w, IMG_H), (cols_x[0], y0))
    canvas.paste(cover(im2, img_w, IMG_H), (cols_x[1], y0))
    # Result panel (left)
    draw.rectangle([cols_x[2], y0, cols_x[2] + img_w, y0 + IMG_H], fill=GREEN_DARK)
    centered(draw, cols_x[2] + img_w // 2, y0 + 130, "✓", f_check, WHITE)
    ry = y0 + 330
    for line in result_lines:
        centered(draw, cols_x[2] + img_w // 2, ry, ar(line), f_res, WHITE)
        ry += 58

    # Arrows between columns (pointing left, RTL flow)
    for cx in (cols_x[0] - PAD // 2, cols_x[1] - PAD // 2):
        ay = y0 + IMG_H // 2
        draw.polygon([(cx - 12, ay), (cx + 12, ay - 22), (cx + 12, ay + 22)], fill=GREEN)

    # Captions under danger/alert; under result panel a closing line.
    cy = y0 + IMG_H + 18
    centered(draw, cols_x[0] + img_w // 2, cy, ar(cap1), f_cap, INK)
    centered(draw, cols_x[1] + img_w // 2, cy, ar(cap2), f_cap, INK)
    centered(draw, cols_x[2] + img_w // 2, cy, ar("حماية فعّالة"), f_cap, GREEN)
    for x in cols_x:
        draw.rectangle([x, y0, x + img_w, y0 + IMG_H], outline=GREEN, width=4)

    out = os.path.join(SHOTS, out_name)
    canvas.save(out)
    print("WROTE", out, canvas.size)

def main():
    triptych(
        "triptych_link.png",
        "الحدث: رابط مزيف على الشاشة — الحل: تنبيه فوري",
        "guide_05_link_danger.png", "guide_06_link_alert.png",
        "الخطر: رابط poste-dz-secure مكتوب",
        "الحل: الحارس ينبّه فوراً",
        ["النتيجة:", "تنبيه فوري يوقفك", "قبل فتح الرابط —", "بياناتك بأمان"],
    )
    triptych(
        "triptych_nfc.png",
        "الحدث: تمرير البطاقة قرب الهاتف — الحل: تحذير فوري",
        "guide_09_nfc_danger.png", "guide_10_nfc_alert.png",
        "الخطر: تعليمات ترحيل NFC",
        "الحل: الحارس يحذّر فوراً",
        ["النتيجة:", "لا تمرّر بطاقتك", "أبداً لأي تطبيق", "يطلب ذلك"],
    )
    triptych(
        "triptych_clipboard.png",
        "الحدث: نص حساس في الحافظة — الحل: فحص عند التركيز",
        "guide_05_link_danger.png", "guide_08_clipboard_alert.png",
        "الخطر: رابط مزيف منسوخ",
        "الحل: كشف عند فتح الحارس",
        ["النتيجة:", "تنبيه بالحافظة", "قبل أن تلصق", "الرابط في البنك"],
    )
    triptych(
        "triptych_port.png",
        "الحدث: منفذ ADB 5555 مفتوح — الحل: كشف وتوجيه",
        "guide_01_audit_before.png", "guide_13_port_alert.png",
        "الحدث: فحص الجهاز قبل الكشف",
        "الحل: تنبيه المنفذ الخبيث",
        ["النتيجة:", "كشف فوري", "مع توجيه", "للإطفاء الفوري"],
    )
    triptych(
        "triptych_features.png",
        "GuardPay DZ — الحماية الكاملة في تطبيق واحد",
        "guide_00_home.png", "guide_02_features_top.png",
        "الحالة: 7/7 ميزة مفعّلة",
        "الحل: جرد كامل للقدرات",
        ["النتيجة:", "كل الكشوفات", "في مكان واحد", "داخل التطبيق"],
    )
    print("COMPOSE_DONE")

if __name__ == "__main__":
    main()
