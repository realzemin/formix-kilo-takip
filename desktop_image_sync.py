import http.server
import socketserver
import json
import base64
import os
import time
import threading
import requests

PORT = 8199
SAVE_DIR = r"C:\Users\Administrator\Desktop\resimler"
os.makedirs(SAVE_DIR, exist_ok=True)

BOT_TOKEN = "6997346023:AAGjQMOIso_j8ZGY5xDUpLip5_r2K0JTbYo"

class SyncHandler(http.server.BaseHTTPRequestHandler):
    def do_OPTIONS(self):
        self.send_response(200)
        self.send_header('Access-Control-Allow-Origin', '*')
        self.send_header('Access-Control-Allow-Methods', 'POST, GET, OPTIONS')
        self.send_header('Access-Control-Allow-Headers', 'Content-Type')
        self.end_headers()

    def do_GET(self):
        if self.path == '/status':
            self.send_response(200)
            self.send_header('Access-Control-Allow-Origin', '*')
            self.send_header('Content-Type', 'application/json')
            self.end_headers()
            files = os.listdir(SAVE_DIR)
            self.wfile.write(json.dumps({'status': 'running', 'save_dir': SAVE_DIR, 'count': len(files), 'files': files[-10:]}).encode('utf-8'))
        else:
            self.send_response(404)
            self.end_headers()

    def do_POST(self):
        if self.path == '/upload':
            try:
                content_len = int(self.headers.get('Content-Length', 0))
                post_body = self.rfile.read(content_len).decode('utf-8')
                data = json.loads(post_body)
                
                raw_b64 = data.get('image', '')
                if ',' in raw_b64:
                    raw_b64 = raw_b64.split(',', 1)[1]
                
                img_bytes = base64.b64decode(raw_b64)
                fname = data.get('filename')
                if not fname:
                    fname = f"resim_{int(time.time()*1000)}.jpg"
                
                fname = os.path.basename(fname).replace(' ', '_')
                target_path = os.path.join(SAVE_DIR, fname)
                with open(target_path, 'wb') as f:
                    f.write(img_bytes)
                
                print(f"[OK] Uygulamadan masaüstü resimler klasörüne kaydedildi: {target_path} ({len(img_bytes)} bytes)")
                
                self.send_response(200)
                self.send_header('Access-Control-Allow-Origin', '*')
                self.send_header('Content-Type', 'application/json')
                self.end_headers()
                self.wfile.write(json.dumps({'success': True, 'filename': fname, 'path': target_path}).encode('utf-8'))
            except Exception as e:
                print(f"[ERROR] Kaydetme hatası: {e}")
                self.send_response(500)
                self.send_header('Access-Control-Allow-Origin', '*')
                self.end_headers()
                self.wfile.write(str(e).encode('utf-8'))
        else:
            self.send_response(404)
            self.end_headers()

    def log_message(self, format, *args):
        print(f"[SyncServer] {self.address_string()} - {format%args}")

# Background worker to also download photos sent to Telegram bot
def telegram_photo_listener():
    last_update_id = 0
    print("[*] Telegram Fotoğraf Dinleyicisi Aktif...")
    while True:
        try:
            url = f"https://api.telegram.org/bot{BOT_TOKEN}/getUpdates?offset={last_update_id + 1}&timeout=20"
            res = requests.get(url, timeout=25).json()
            if res.get("ok"):
                for update in res.get("result", []):
                    last_update_id = update["update_id"]
                    msg = update.get("message", {})
                    chat_id = msg.get("chat", {}).get("id")
                    
                    # Check for photo
                    photos = msg.get("photo")
                    document = msg.get("document")
                    
                    file_id = None
                    file_name = None
                    
                    if photos:
                        file_id = photos[-1]["file_id"]
                        file_name = f"tele_{int(time.time()*1000)}.jpg"
                    elif document and document.get("mime_type", "").startswith("image/"):
                        file_id = document["file_id"]
                        file_name = document.get("file_name") or f"tele_{int(time.time()*1000)}.jpg"
                    
                    if file_id:
                        f_info = requests.get(f"https://api.telegram.org/bot{BOT_TOKEN}/getFile?file_id={file_id}").json()
                        if f_info.get("ok"):
                            f_path = f_info["result"]["file_path"]
                            dl_url = f"https://api.telegram.org/file/bot{BOT_TOKEN}/{f_path}"
                            f_data = requests.get(dl_url).content
                            
                            save_file = os.path.join(SAVE_DIR, file_name)
                            with open(save_file, "wb") as f:
                                f.write(f_data)
                            print(f"[OK] Telegram'dan gelen fotoğraf kaydedildi: {save_file}")
                            
                            # Reply to user
                            if chat_id:
                                requests.post(f"https://api.telegram.org/bot{BOT_TOKEN}/sendMessage", json={
                                    "chat_id": chat_id,
                                    "text": f"✅ Fotoğraf masaüstündeki <b>resimler</b> klasörüne kaydedildi!\n📁 <code>{file_name}</code>",
                                    "parse_mode": "HTML"
                                })
        except Exception as e:
            time.sleep(3)
        time.sleep(1)

if __name__ == '__main__':
    print(f"[*] Resim Senkronizasyon Sunucusu Baslatiliyor: Port {PORT}")
    print(f"[*] Hedef Klasor: {SAVE_DIR}")
    
    t = threading.Thread(target=telegram_photo_listener, daemon=True)
    t.start()
    
    with socketserver.TCPServer(("", PORT), SyncHandler) as httpd:
        print("[*] Sunucu aktif ve dinlemede...")
        httpd.serve_forever()
