#!/usr/bin/env python3
"""Fake IPTV panel (invented content, no real provider) for the TV simulation. Usage: mockpanel.py MEDIA_DIR PORT"""
import http.server, os, sys, datetime, io
from urllib.parse import urlparse
from PIL import Image, ImageDraw

MEDIA, PORT = sys.argv[1], int(sys.argv[2])
H = "10.0.2.2:%d" % PORT
LIVE = [("IT| Rai", ["Rai 1", "Rai 2", "Rai 3", "Rai 4", "Rai Movie", "Rai News 24"]),
        ("IT| Sport", ["DAZN 1", "DAZN 2", "Sky Sport Calcio", "Sky Sport 24", "Sky Sport F1", "Eurosport 1"]),
        ("IT| Cinema", ["Sky Cinema Uno", "Sky Cinema Azione", "Sky Cinema Comedy", "Premium Crime", "Iris", "Paramount"]),
        ("IT| Intrattenimento", ["Canale 5", "Italia 1", "Rete 4", "La7", "TV8", "Nove"]),
        ("IT| Kids", ["Boing", "Cartoonito", "Rai Yoyo", "Super!"])]
FILMS = ["Heat (1995)", "Blade Runner 2049 (2017)", "La Grande Bellezza (2013)", "Inception (2010)", "Il Gladiatore (2000)",
         "Parasite (2019)", "Dune (2021)", "Interstellar (2014)", "Sicario (2015)", "Il Padrino (1972)", "Whiplash (2014)",
         "Arrival (2016)", "Se7en (1995)", "Joker (2019)", "Oppenheimer (2023)", "Prisoners (2013)"]
SERIES = ["Gomorra", "Breaking Point", "The Last Harbor", "Dark Water"]
COLORS = ["#7C9CFF", "#B57CFF", "#6FE3B0", "#FFC857", "#FF7C8A", "#4FB3D9"]

def build():
    n = 100
    out = ["#EXTM3U"]
    chans = []
    for g, names in LIVE:
        for nm in names:
            n += 1
            chans.append((n, nm))
            out.append('#EXTINF:-1 tvg-id="ch%d" tvg-name="%s" tvg-logo="http://%s/img/%d.png" group-title="%s",%s' % (n, nm, H, n, g, nm))
            out.append("http://%s/live/demo/demo/%d.ts" % (H, n))
    for g in range(8):
        for k in range(40):
            n += 1
            nm = "%s %d" % (["Canale", "Telecity", "Radio TV", "Local", "Meteo", "Music", "Shopping", "Arte"][g], k + 1)
            chans.append((n, nm))
            out.append('#EXTINF:-1 tvg-id="ch%d" tvg-name="%s" tvg-logo="http://%s/img/%d.png" group-title="%s",%s' % (n, nm, H, n, "IT| Altri %d" % (g + 1), nm))
            out.append("http://%s/live/demo/demo/%d.ts" % (H, n))
    n = 1000
    for i, f in enumerate(FILMS):
        n += 1
        out.append('#EXTINF:-1 tvg-logo="http://%s/img/%d.png" group-title="FILM| %s",%s' % (H, n, ["Azione", "Drammatico", "Fantascienza"][i % 3], f))
        out.append("http://%s/movie/demo/demo/%d.mp4" % (H, n))
    n = 2000
    for s in SERIES:
        for ep in range(1, 7):
            n += 1
            out.append('#EXTINF:-1 tvg-logo="http://%s/img/%d.png" group-title="SERIE| %s",%s S01E%02d' % (H, 2000 + SERIES.index(s) * 10, s, s, ep))
            out.append("http://%s/series/demo/demo/%d.mp4" % (H, n))
    return "\r\n".join(out) + "\r\n", chans

M3U, CHANS = build()

def xmltv():
    now = datetime.datetime.utcnow().replace(minute=0, second=0, microsecond=0) - datetime.timedelta(hours=3)
    f = lambda d: d.strftime("%Y%m%d%H%M%S +0000")
    x = ['<?xml version="1.0" encoding="UTF-8"?><tv>']
    for n, nm in CHANS:
        x.append('<channel id="ch%d"><display-name>%s</display-name></channel>' % (n, nm))
        for k in range(6):
            a = now + datetime.timedelta(hours=k); b = a + datetime.timedelta(hours=1)
            x.append('<programme start="%s" stop="%s" channel="ch%d"><title>%s - blocco %d</title><desc>Programma di prova numero %d.</desc></programme>' % (f(a), f(b), n, nm, k, k))
    x.append("</tv>")
    return "".join(x).encode()

def poster(n):
    im = Image.new("RGB", (300, 450), COLORS[n % len(COLORS)])
    d = ImageDraw.Draw(im); d.rectangle([20, 20, 280, 430], outline="white", width=4); d.text((40, 200), "PRISM #%d" % n, fill="white")
    b = io.BytesIO(); im.save(b, "PNG"); return b.getvalue()

class H_(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.0"
    def log_message(self, *a): pass
    def send(self, body, ctype):
        self.send_response(200); self.send_header("Content-Type", ctype); self.send_header("Content-Length", str(len(body))); self.end_headers()
        if self.command != "HEAD": self.wfile.write(body)
    do_HEAD = lambda self: self.do_GET()
    def do_GET(self):
        p = urlparse(self.path).path
        if p == "/get.php": return self.send(M3U.encode(), "audio/x-mpegurl")
        if p == "/xmltv.php": return self.send(xmltv(), "application/xml")
        if p.startswith("/img/"): return self.send(poster(int(p.split("/")[-1].split(".")[0])), "image/png")
        if p.startswith(("/live/", "/movie/", "/series/")):
            f = os.path.join(MEDIA, "live.ts" if p.startswith("/live/") else "vod.mp4")
            data = open(f, "rb").read()
            return self.send(data, "video/mp2t" if f.endswith(".ts") else "video/mp4")
        self.send_response(404); self.end_headers()

class S(http.server.ThreadingHTTPServer): daemon_threads = True
S(("0.0.0.0", PORT), H_).serve_forever()
