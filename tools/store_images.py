"""Play Store screenshots (1080 x 1920) in the house style: eyebrow, big headline, one line,
and the app in a phone frame running off the bottom. Dark and light slides alternate.

python3 tools/store_images.py <screens dir> <widgets.png> <out dir>
"""
import sys, os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT = os.path.join(ROOT, "app/src/main/res/font")
W, H = 1080, 1920
NAVY = (11, 28, 75)
LIGHT = (238, 242, 249)
CYAN = (79, 195, 247)
GREEN = (16, 149, 94)

def font(name, size): return ImageFont.truetype(os.path.join(FONT, name), size)

def spaced(d, xy, text, f, fill, track):
    x, y = xy
    for ch in text:
        d.text((x, y), ch, font=f, fill=fill)
        x += d.textlength(ch, font=f) + track

def wrap(d, text, f, width):
    lines = []
    for para in text.split("\n"):
        cur = ""
        for w in para.split(" "):
            t = (cur + " " + w).strip()
            if d.textlength(t, font=f) <= width: cur = t
            else: lines.append(cur); cur = w
        lines.append(cur)
    return lines

WIDGETS = os.path.join(ROOT, "app/build/outputs/widgets")

def widget(name, width):
    """A widget render without its wallpaper, with rounded corners, at [width]."""
    import numpy as np
    i = Image.open(os.path.join(WIDGETS, name + ".png")).convert("RGBA")
    a = np.array(i)[:, :, :3].astype(int); m = a.mean(2) < 120; h, w = m.shape
    rows = np.where(m[:, w // 2])[0]; cols = np.where(m[h // 2, :])[0]
    i = i.crop((cols.min(), rows.min(), cols.max() + 1, rows.max() + 1))
    i = i.resize((width, int(i.size[1] * width / i.size[0])), Image.LANCZOS)
    mask = Image.new("L", i.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, i.size[0] - 1, i.size[1] - 1), int(width * 0.06), fill=255)
    i.putalpha(mask); return i

def slide(screen, eyebrow, head, sub, dark, bn, out, widgets=None):
    bg = NAVY if dark else LIGHT
    im = Image.new("RGB", (W, H), bg)
    d = ImageDraw.Draw(im)
    fe = font("kalpurush.ttf", 34) if bn else font("inter_bold.ttf", 28)
    fh = font("kalpurush.ttf", 96) if bn else font("inter_bold.ttf", 88)
    fs = font("kalpurush.ttf", 40) if bn else font("inter_regular.ttf", 36)
    x = 88
    if bn: d.text((x, 118), eyebrow, font=fe, fill=CYAN if dark else GREEN)
    else: spaced(d, (x, 124), eyebrow.upper(), fe, CYAN if dark else GREEN, 4)
    y = 178
    for line in wrap(d, head, fh, W - 2 * x):
        d.text((x, y), line, font=fh, fill=(255, 255, 255) if dark else NAVY)
        y += int(fh.size * (1.12 if bn else 1.04))
    y += 18
    for line in wrap(d, sub, fs, W - 2 * x):
        d.text((x, y), line, font=fs, fill=(196, 206, 232) if dark else (71, 85, 120))
        y += int(fs.size * 1.38)
    top = max(640, y + 60)
    if widgets is not None:
        panel = Image.new("RGB", (W - 120, H - top - 40 + 200))
        pd = ImageDraw.Draw(panel)
        for yy in range(panel.size[1]):
            t = yy / panel.size[1]
            pd.line([(0, yy), (panel.size[0], yy)], fill=(int(206 - 60 * t), int(190 - 60 * t), int(244 - 30 * t)))
        cols = [["prayer_large", "quick_wide", "toggle_2x2"], ["today_large", "bedtime_wide", "stats_wide"]]
        gap = 28; cw = (panel.size[0] - 3 * gap) // 2
        for ci, col in enumerate(cols):
            yy = gap
            for n in col:
                w = widget(n + ("_bn" if bn else ""), cw if n != "toggle_2x2" else cw // 2)
                panel.paste(w, (gap + ci * (cw + gap), yy), w)
                yy += w.size[1] + gap
        mask = Image.new("L", panel.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, panel.size[0] - 1, panel.size[1] + 100), 56, fill=255)
        im.paste(panel, (60, top), mask)
    else:
        fx0, fx1 = 180, 900
        if not dark:
            d.rounded_rectangle((fx0 - 11, top - 11, fx1 + 11, H + 200), 82, fill=(215, 221, 231))
        d.rounded_rectangle((fx0, top, fx1, H + 200), 72, fill=(5, 9, 26) if dark else (11, 18, 38))
        sx0, sy0, sw = fx0 + 14, top + 14, (fx1 - fx0) - 28
        shot = Image.open(screen).convert("RGB")
        shot = shot.resize((sw, int(shot.size[1] * sw / shot.size[0])), Image.LANCZOS)
        shot = shot.crop((0, 0, sw, H - sy0))
        mask = Image.new("L", shot.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, sw - 1, shot.size[1] + 100), 60, fill=255)
        im.paste(shot, (sx0, sy0), mask)
        d.ellipse((W // 2 - 11, sy0 + 18, W // 2 + 11, sy0 + 40), fill=(5, 9, 26))
    im.save(out)

EN = [
    ("1_today", "DND Scheduler 5.0", "Quiet hours,\non autopilot", "Your phone goes silent when it matters and rings again on its own.", True),
    ("2_salah", "Salah Silence", "Silent at\nevery jamaat", "Prayer times for your city, worked out offline. Islamic Foundation times in Bangladesh.", False),
    ("3_mosques", "New · Mosques", "Walk in.\nPhone goes quiet.", "12,000+ Bangladesh mosques built in. Walk out and the sound comes back.", True),
    ("4_calendar", "New · Islamic calendar", "Never miss a\nblessed night", "Shab-e-Barat, Laylatul Qadr, Ashura and more, with fasting reminders.", False),
    ("5_tracker", "Prayer tracker", "Five prayers,\nevery day", "Tap to mark, keep your streak, and plan your qaza.", True),
    (None, "Widgets", "Everything on\nyour home screen", "Next prayer, Quick Focus, bedtime and more, with live countdowns.", False),
    ("1_today_bn", "বাংলায়ও", "In everyday\nBangla", "Every screen in natural Bangla, the way people really talk.", True),
]
BN = [
    ("1_today_bn", "DND Scheduler ৫.০", "দরকারের সময়\nফোন নিজেই সাইলেন্ট", "সময় হলে সাইলেন্ট, শেষ হলে আবার রিং। কিছু মনে রাখতে হবে না।", True),
    ("2_salah_bn", "নামাজে সাইলেন্ট", "প্রতিটা জামাতে\nফোন সাইলেন্ট", "আপনার শহরের নামাজের সময়, ইন্টারনেট ছাড়াই। বাংলাদেশে ইসলামিক ফাউন্ডেশনের সময়।", False),
    ("3_mosques_bn", "নতুন · মসজিদ", "মসজিদে ঢুকলেই\nসাইলেন্ট", "বাংলাদেশের ১২,০০০+ মসজিদ অ্যাপেই আছে। বের হলে আবার রিং।", True),
    ("4_calendar_bn", "নতুন · ইসলামিক ক্যালেন্ডার", "কোনো বিশেষ রাত\nমিস হবে না", "শবে বরাত, শবে কদর, আশুরা আর রোজার রিমাইন্ডার।", False),
    ("5_tracker_bn", "নামাজের হিসাব", "প্রতিদিন\nপাঁচ ওয়াক্ত", "ট্যাপ করে মার্ক করুন, স্ট্রিক ধরে রাখুন, কাজা শেষ করুন।", True),
    (None, "উইজেট", "হোম স্ক্রিনেই\nসব", "পরের নামাজ, কুইক ফোকাস, ঘুমের সময়, সাথে লাইভ কাউন্টডাউন।", False),
]

if __name__ == "__main__":
    screens, widgets, out = sys.argv[1:4]
    for lang, items in (("en", EN), ("bn", BN)):
        os.makedirs(os.path.join(out, lang), exist_ok=True)
        for i, (shot, eb, head, sub, dark) in enumerate(items, 1):
            name = f"{i:02d}_{(shot or 'widgets').replace('_bn', '').split('_', 1)[1] if shot else 'widgets'}.png"
            if lang == "en" and shot == "1_today_bn": name = f"{i:02d}_bangla.png"
            slide(os.path.join(screens, shot + ".png") if shot else None, eb, head, sub, dark, lang == "bn", os.path.join(out, lang, name),
                  widgets=None if shot else widgets)
            print(lang, name)
