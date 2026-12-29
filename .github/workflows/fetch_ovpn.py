import base64
import json
import os
import re
import urllib.request

API_URL = "https://proxyfreeonly.com/api/free-vpn-list?limit=500&page=1&country=SA"
OUT_DIR = "saudi_ovpn"
HEADERS = {"User-Agent": "Mozilla/5.0"}

os.makedirs(OUT_DIR, exist_ok=True)

def looks_like_ovpn(text):
    if not isinstance(text, str) or len(text) < 40:
        return False
    low = text.lower()
    has_remote = "remote " in low
    has_core = ("client" in low) or ("dev tun" in low) or ("proto " in low)
    has_tls = ("<ca>" in low) or ("cipher " in low) or ("begin certificate" in low)
    return has_remote and has_core and has_tls

def try_decode_b64(val):
    if not isinstance(val, str):
        return None
    s = "".join(val.split()).replace("-", "+").replace("_", "/")
    if len(s) < 60 or not re.fullmatch(r"[A-Za-z0-9+/=]+", s):
        return None
    s += "=" * (-len(s) % 4)
    try:
        decoded = base64.b64decode(s).decode("utf-8", errors="ignore")
        if looks_like_ovpn(decoded):
            return decoded
    except Exception:
        pass
    return None

def walk_json(obj, found_ovpn, found_urls, keys_seen):
    if isinstance(obj, dict):
        for k, v in obj.items():
            keys_seen.add(str(k))
            walk_json(v, found_ovpn, found_urls, keys_seen)
    elif isinstance(obj, list):
        for item in obj:
            walk_json(item, found_ovpn, found_urls, keys_seen)
    elif isinstance(obj, str):
        text = obj.strip()
        if looks_like_ovpn(text):
            found_ovpn.append(text)
        else:
            decoded = try_decode_b64(text)
            if decoded:
                found_ovpn.append(decoded)
        if text.startswith(("http://", "https://")):
            low = text.lower()
            if ".ovpn" in low or "do_openvpn.aspx" in low or "openvpn" in low:
                found_urls.append(text)

req = urllib.request.Request(API_URL, headers=HEADERS)
with urllib.request.urlopen(req, timeout=25) as resp:
    raw = resp.read().decode("utf-8", errors="ignore")

data = json.loads(raw)
found_ovpn, found_urls, keys_seen = [], [], set()
walk_json(data, found_ovpn, found_urls, keys_seen)

print("Keys found:", sorted(keys_seen)[:40])
print(f"Embedded OVPN configs: {len(found_ovpn)}")
print(f"OVPN download links: {len(found_urls)}")

saved = 0
seen_content = set()

for content in found_ovpn:
    if content not in seen_content:
        seen_content.add(content)
        saved += 1
        path = os.path.join(OUT_DIR, f"saudi_{saved}.ovpn")
        with open(path, "w", encoding="utf-8") as f:
            f.write(content)
        print(f"Saved: {path}")

for url in sorted(set(found_urls)):
    print("Link:", url)
    if url.lower().endswith(".ovpn") or ".ovpn?" in url.lower():
        try:
            r = urllib.request.Request(url, headers=HEADERS)
            with urllib.request.urlopen(r, timeout=20) as resp:
                txt = resp.read().decode("utf-8", errors="ignore")
            if looks_like_ovpn(txt) and txt not in seen_content:
                seen_content.add(txt)
                saved += 1
                path = os.path.join(OUT_DIR, f"saudi_{saved}.ovpn")
                with open(path, "w", encoding="utf-8") as f:
                    f.write(txt)
                print(f"Downloaded: {path}")
        except Exception as e:
            print(f"Download failed ({url}): {e}")

if saved == 0:
    print("No .ovpn saved. Preview:", raw[:800])

print(f"Total saved .ovpn files: {saved}")
