import os
import sys
import time
import requests
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from selenium import webdriver
from selenium.webdriver.chrome.options import Options

OUTPUT_DIR = r"C:\Users\Administrator\Desktop\resimler"
os.makedirs(OUTPUT_DIR, exist_ok=True)

BOT_TOKEN = "6997346023:AAGjQMOIso_j8ZGY5xDUpLip5_r2K0JTbYo"
CHAT_ID = "1138542567"

HTML_PATH = r"C:\Users\Administrator\Desktop\KiloTakip_Android\app\src\main\assets\index.html"
LOGO_PATH = r"C:\Users\Administrator\Desktop\KiloTakip_Android\app\src\main\assets\logo.png"

# Font helpers
def get_font(size, bold=False):
    font_names = [
        "C:\\Windows\\Fonts\\segoeuib.ttf" if bold else "C:\\Windows\\Fonts\\segoeui.ttf",
        "C:\\Windows\\Fonts\\arialbd.ttf" if bold else "C:\\Windows\\Fonts\\arial.ttf",
    ]
    for p in font_names:
        if os.path.exists(p):
            try:
                return ImageFont.truetype(p, size)
            except:
                pass
    return ImageFont.load_default()

# -------------------------------------------------------------
# 1. 512x512 APP ICON
# -------------------------------------------------------------
def create_app_icon():
    print("[*] 512x512 Uygulama Simgesi olusturuluyor...")
    img = Image.new("RGBA", (512, 512), (255, 255, 255, 0))
    draw = ImageDraw.Draw(img)

    # Gradient background with slight rounded squircle aesthetic
    for y in range(512):
        r = int(255 - (y / 512) * 15)
        g = int(87 + (y / 512) * 35)
        b = int(34 + (y / 512) * 5)
        draw.line([(0, y), (512, y)], fill=(r, g, b, 255))

    # Inner subtle glow
    glow = Image.new("RGBA", (512, 512), (255, 255, 255, 0))
    gdraw = ImageDraw.Draw(glow)
    gdraw.ellipse([60, 40, 452, 432], fill=(255, 255, 255, 30))
    glow = glow.filter(ImageFilter.GaussianBlur(40))
    img = Image.alpha_composite(img, glow)

    # Overlay logo
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA")
        logo = logo.resize((380, 380), Image.Resampling.LANCZOS)
        # Drop shadow for logo
        shadow = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
        shadow.paste(logo, (66, 72), mask=logo.split()[3])
        shadow = shadow.filter(ImageFilter.GaussianBlur(15))
        img = Image.alpha_composite(img, shadow)
        img.paste(logo, (66, 66), mask=logo.split()[3])

    path = os.path.join(OUTPUT_DIR, "01_Uygulama_Simgesi_512x512.png")
    img.convert("RGBA").save(path, "PNG")
    print(f"[OK] 512x512 Simge kaydedildi: {path}")
    return path

# -------------------------------------------------------------
# 2. 1024x500 FEATURE GRAPHIC
# -------------------------------------------------------------
def create_feature_graphic():
    print("[*] 1024x500 Ozellik Grafigi olusturuluyor...")
    w, h = 1024, 500
    img = Image.new("RGBA", (w, h), (255, 255, 255, 255))
    draw = ImageDraw.Draw(img)

    # Energetic warm gradient background
    for x in range(w):
        t = x / w
        r = int(255 - t * 25)
        g = int(87 + t * 45)
        b = int(34 + t * 80)
        draw.line([(x, 0), (x, h)], fill=(r, g, b, 255))

    # Soft glowing circle accents
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gdraw = ImageDraw.Draw(glow)
    gdraw.ellipse([-50, -50, 400, 400], fill=(255, 255, 255, 35))
    gdraw.ellipse([650, 100, 1150, 600], fill=(255, 200, 100, 40))
    glow = glow.filter(ImageFilter.GaussianBlur(50))
    img = Image.alpha_composite(img, glow)
    draw = ImageDraw.Draw(img)

    # Logo on left
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA")
        logo = logo.resize((150, 150), Image.Resampling.LANCZOS)
        img.paste(logo, (70, 70), mask=logo.split()[3])

    # Text headers
    f_badge = get_font(18, bold=True)
    f_title = get_font(52, bold=True)
    f_sub = get_font(24, bold=False)
    f_pill = get_font(18, bold=True)

    # Badge
    draw.rounded_rectangle([70, 240, 260, 275], radius=16, fill=(255, 255, 255, 50), outline=(255, 255, 255, 120), width=1)
    draw.text((85, 246), "🔥 KİLO & FIT YAŞAM", font=f_badge, fill=(255, 255, 255))

    # Main title
    draw.text((70, 285), "KiloApp - Kilo Takibi", font=f_title, fill=(255, 255, 255))
    draw.text((72, 350), "Akıllı Tartım, Dinamik VKİ, Su & Aralıklı Oruç", font=f_sub, fill=(255, 240, 230))

    # Feature pills at the bottom
    pills = ["⚡ Dinamik VKİ", "💧 Su Sayacı", "⏳ Aralıklı Oruç 16:8", "📸 Öncesi / Sonrası"]
    px = 70
    for pill in pills:
        tw = int(draw.textlength(pill, font=f_pill))
        draw.rounded_rectangle([px, 405, px + tw + 26, 445], radius=20, fill=(255, 255, 255, 230))
        draw.text((px + 13, 414), pill, font=f_pill, fill=(194, 65, 12))
        px += tw + 40

    # Phone mockup on right side
    # Create mini phone preview
    phone_w, phone_h = 240, 480
    phone = Image.new("RGBA", (phone_w, phone_h), (0, 0, 0, 0))
    pdraw = ImageDraw.Draw(phone)
    pdraw.rounded_rectangle([0, 0, phone_w, phone_h], radius=36, fill=(30, 41, 59), outline=(255, 255, 255, 80), width=3)
    pdraw.rounded_rectangle([8, 8, phone_w - 8, phone_h - 8], radius=28, fill=(255, 255, 255))
    
    # Put screen screenshot inside phone if available
    screen_test = os.path.join(OUTPUT_DIR, "test_screen.png")
    if os.path.exists(screen_test):
        sc = Image.open(screen_test).convert("RGBA")
        sc = sc.resize((phone_w - 16, phone_h - 16), Image.Resampling.LANCZOS)
        phone.paste(sc, (8, 8))

    # Paste phone mockup with angle or drop shadow
    phone_shadow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    phone_shadow.paste(phone, (720, 20), mask=phone.split()[3])
    phone_shadow = phone_shadow.filter(ImageFilter.GaussianBlur(25))
    img = Image.alpha_composite(img, phone_shadow)
    img.paste(phone, (720, 10), mask=phone.split()[3])

    path = os.path.join(OUTPUT_DIR, "02_Ozellik_Grafigi_1024x500.png")
    img.convert("RGB").save(path, "JPEG", quality=95)
    print(f"[OK] 1024x500 Ozellik Grafigi kaydedildi: {path}")
    return path

# -------------------------------------------------------------
# 3. 1080x2400 PHONE SCREENSHOTS GENERATOR (5 ADET)
# -------------------------------------------------------------
def capture_app_screens():
    print("[*] Headless Chrome ile uygulama ekranlari yakalaniyor...")
    opts = Options()
    opts.add_argument('--headless=new')
    opts.add_argument('--disable-gpu')
    opts.add_argument('--no-sandbox')
    opts.add_argument('--window-size=430,932')

    driver = webdriver.Chrome(options=opts)
    driver.get(f"file:///{HTML_PATH.replace(os.sep, '/')}")
    time.sleep(2)

    # Ensure onboarded
    driver.execute_script("if(!localStorage.getItem('kiloapp_onboarded')) { finishOnboarding(); }")
    time.sleep(1)

    screens = []

    # 1. Dashboard Top (Kilo Girişi & Özet)
    driver.execute_script("switchNavTab('dashboard'); window.scrollTo(0, 0);")
    time.sleep(1)
    s1 = os.path.join(OUTPUT_DIR, "raw_screen_1.png")
    driver.save_screenshot(s1)
    screens.append((s1, "EKRANIN BAŞINDA KİLO GİRİŞİ", "Açılır açılmaz tek tıkla kilonuzu kaydedin, hedefinizi izleyin"))

    # 2. Dynamic BMI Gauge
    driver.execute_script("window.scrollTo(0, 320);")
    time.sleep(1)
    s2 = os.path.join(OUTPUT_DIR, "raw_screen_2.png")
    driver.save_screenshot(s2)
    screens.append((s2, "DİNAMİK VKİ & İDEAL KİLO", "Dünya Sağlık Örgütü standartlarında ibreli hesaplama"))

    # 3. Water & Fasting
    driver.execute_script("window.scrollTo(0, 680);")
    time.sleep(1)
    s3 = os.path.join(OUTPUT_DIR, "raw_screen_3.png")
    driver.save_screenshot(s3)
    screens.append((s3, "SU TAKİBİ & ARALIKLI ORUÇ", "+200ml / +500ml hızlı su sayacı ve 16:8 canlı oruç evreleri"))

    # 4. Before & After Studio
    driver.execute_script("switchNavTab('photos'); window.scrollTo(0, 0);")
    time.sleep(1)
    s4 = os.path.join(OUTPUT_DIR, "raw_screen_4.png")
    driver.save_screenshot(s4)
    screens.append((s4, "ÖNCESİ / SONRASI STÜDYOSU", "İki yönlü kaydırmalı karşılaştırma ile değişiminizi görün"))

    # 5. Monthly & Doctor Report
    driver.execute_script("switchNavTab('monthly'); window.scrollTo(0, 0);")
    time.sleep(1)
    s5 = os.path.join(OUTPUT_DIR, "raw_screen_5.png")
    driver.save_screenshot(s5)
    screens.append((s5, "DİYETİSYEN SAĞLIK RAPORU", "Tek tıkla resmi sağlık raporu, PDF çıktısı ve WhatsApp paylaşımı"))

    driver.quit()
    return screens

def build_marketing_screenshot(index, raw_path, title, subtitle):
    w, h = 1080, 2400
    img = Image.new("RGBA", (w, h), (255, 255, 255, 255))
    draw = ImageDraw.Draw(img)

    # Dynamic vibrant gradient per screen
    gradients = [
        ((255, 87, 34), (255, 140, 0)),
        ((14, 165, 233), (56, 189, 248)),
        ((16, 185, 129), (5, 150, 105)),
        ((168, 85, 247), (217, 70, 239)),
        ((245, 158, 11), (234, 88, 12)),
    ]
    c1, c2 = gradients[(index - 1) % len(gradients)]

    for y in range(h):
        ratio = y / h
        r = int(c1[0] + (c2[0] - c1[0]) * ratio)
        g = int(c1[1] + (c2[1] - c1[1]) * ratio)
        b = int(c1[2] + (c2[2] - c1[2]) * ratio)
        draw.line([(0, y), (w, y)], fill=(r, g, b, 255))

    # Ambient glow
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gdraw = ImageDraw.Draw(glow)
    gdraw.ellipse([-150, -150, 600, 600], fill=(255, 255, 255, 40))
    gdraw.ellipse([500, 300, 1200, 1000], fill=(255, 255, 255, 25))
    glow = glow.filter(ImageFilter.GaussianBlur(80))
    img = Image.alpha_composite(img, glow)
    draw = ImageDraw.Draw(img)

    # Top typography
    f_badge = get_font(28, bold=True)
    f_title = get_font(60, bold=True)
    f_sub = get_font(34, bold=False)

    # App badge
    draw.rounded_rectangle([80, 110, 420, 168], radius=26, fill=(255, 255, 255, 230))
    draw.text((106, 122), "🔥 KİLOAPP PRO", font=f_badge, fill=(194, 65, 12))

    # Main Heading & Subtitle
    draw.text((80, 195), title, font=f_title, fill=(255, 255, 255))
    draw.text((82, 280), subtitle, font=f_sub, fill=(255, 245, 240))

    # Phone Mockup Frame
    pw, ph = 920, 1850
    px, py = (w - pw) // 2, 420
    phone = Image.new("RGBA", (pw, ph), (0, 0, 0, 0))
    pdraw = ImageDraw.Draw(phone)

    # Outer bezel with shiny border
    pdraw.rounded_rectangle([0, 0, pw, ph], radius=56, fill=(15, 23, 42), outline=(255, 255, 255, 140), width=4)

    # Speaker notch & Dynamic Island
    pdraw.rounded_rectangle([pw//2 - 90, 18, pw//2 + 90, 52], radius=18, fill=(0, 0, 0))

    # Put screenshot inside
    if os.path.exists(raw_path):
        sc = Image.open(raw_path).convert("RGBA")
        inner_w = pw - 24
        inner_h = ph - 70
        sc = sc.resize((inner_w, inner_h), Image.Resampling.LANCZOS)
        phone.paste(sc, (12, 60))

    # Phone drop shadow
    pshadow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pshadow.paste(phone, (px, py + 15), mask=phone.split()[3])
    pshadow = pshadow.filter(ImageFilter.GaussianBlur(35))
    img = Image.alpha_composite(img, pshadow)

    # Paste phone
    img.paste(phone, (px, py), mask=phone.split()[3])

    clean_title = title.replace('/', '_').replace(' ', '_').replace('&', 've')
    out_name = f"0{index + 2}_Ekran_{index}_{clean_title}.png"
    out_path = os.path.join(OUTPUT_DIR, out_name)
    img.convert("RGB").save(out_path, "JPEG", quality=95)
    print(f"[OK] Ekran {index} kaydedildi: {out_path}")
    return out_path

# -------------------------------------------------------------
# 4. TELEGRAM UPLOADER
# -------------------------------------------------------------
def send_to_telegram(file_path, caption):
    print(f"[*] Telegram'a gonderiliyor: {os.path.basename(file_path)}...")
    url = f"https://api.telegram.org/bot{BOT_TOKEN}/sendDocument"
    with open(file_path, "rb") as f:
        files = {"document": (os.path.basename(file_path), f)}
        data = {
            "chat_id": CHAT_ID,
            "caption": caption,
            "parse_mode": "HTML"
        }
        res = requests.post(url, data=data, files=files, timeout=60)
        if res.status_code == 200:
            print(f"[OK] Telegram'a iletildi: {os.path.basename(file_path)}")
        else:
            print(f"[ERR] Telegram gonderim hatasi: {res.text}")

if __name__ == "__main__":
    print("=== Google Play Gorselleri Olusturucu & Telegram Iletici ===")
    
    # 1. Simge
    icon_path = create_app_icon()
    send_to_telegram(icon_path, "✨ <b>KiloApp - Google Play 512x512 Uygulama Simgesi</b>%0A%0A• 512 x 512 piksel, 32-bit PNG, Google Play standartlarında tam uyumlu.")

    # 2. Özellik Grafiği
    fg_path = create_feature_graphic()
    send_to_telegram(fg_path, "🎨 <b>KiloApp - Google Play 1024x500 Özellik Grafiği (Feature Graphic)</b>%0A%0A• 1024 x 500 piksel, yüksek kaliteli tanıtım afişi.")

    # 3. Ekran Görüntüleri
    raw_screens = capture_app_screens()
    for idx, (raw_path, title, subtitle) in enumerate(raw_screens, 1):
        ss_path = build_marketing_screenshot(idx, raw_path, title, subtitle)
        send_to_telegram(ss_path, f"📱 <b>KiloApp - Google Play Ekran Görüntüsü {idx}/5</b>%0A%0A• <b>{title}</b>%0A• {subtitle}%0A• 1080 x 2400 piksel (9:16 oranında tam uyumlu).")

    print("[*] TUM GORSELLER BASARIYLA OLUSTURULDU VE TELEGRAM'A ILETILDI!")
