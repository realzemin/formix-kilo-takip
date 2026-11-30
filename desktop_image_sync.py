import http.server
import socketserver
import json
import base64
import os
import time

PORT = 8199
SAVE_DIR = r"C:\Users\Administrator\Desktop\resimler"
os.makedirs(SAVE_DIR, exist_ok=True)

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
                
                # Clean filename
                fname = os.path.basename(fname).replace(' ', '_')
                target_path = os.path.join(SAVE_DIR, fname)
                with open(target_path, 'wb') as f:
                    f.write(img_bytes)
                
                print(f"[OK] Masaüstü resimler klasörüne kaydedildi: {target_path} ({len(img_bytes)} bytes)")
                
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
        # Clean logging
        print(f"[SyncServer] {self.address_string()} - {format%args}")

if __name__ == '__main__':
    print(f"[*] Resim Senkronizasyon Sunucusu Baslatiliyor: Port {PORT}")
    print(f"[*] Hedef Klasor: {SAVE_DIR}")
    with socketserver.TCPServer(("", PORT), SyncHandler) as httpd:
        print("[*] Sunucu aktif ve dinlemede...")
        httpd.serve_forever()
