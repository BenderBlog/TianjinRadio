import base64
import json
import secrets
import sys
from pathlib import Path
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "lib"))
CONFIG = json.loads((ROOT / "config.json").read_text(encoding="utf-8"))
STATIONS = CONFIG["stations"]


def request(path, data=None):
    req = Request(CONFIG["API"] + path, data=data, headers=CONFIG["headers"])
    with urlopen(req, timeout=8) as response:
        return json.load(response)


def play_url(channel):
    import pyDes
    import rsa

    pem = request("/v3/fdl/crypt/getWise4PK", b"")["data"].strip()
    public = rsa.PublicKey.load_pkcs1_openssl_pem(pem.encode())
    key = secrets.token_hex(4)
    plain = f"{CONFIG['PKG']}|{key}|{channel}".encode()
    outer = pyDes.triple_des(CONFIG["OUTER_KEY"].encode(), padmode=pyDes.PAD_PKCS5)
    body = outer.encrypt(base64.b64encode(rsa.encrypt(plain, public))).hex()
    form = urlencode({"wise4ParaBody": body[4:] + body[:4]}).encode()
    data = request("/v3/fdl/crypt/getWise4Url", form)["data"]
    if str(data["status"]) != "0":
        raise ValueError("Stream unavailable")
    encrypted = data["url"]
    inner = outer.decrypt(bytes.fromhex(encrypted[-4:] + encrypted[:-4]))
    cipher = pyDes.triple_des(key.encode() * 3, padmode=pyDes.PAD_PKCS5)
    url = cipher.decrypt(bytes.fromhex(inner.decode())).decode().strip()
    parsed = urlsplit(url)
    if parsed.scheme not in ("http", "https") or not parsed.hostname or "|" in url:
        raise ValueError("Invalid stream URL")
    return url


def programs(kind, channel, day):
    result = request(f"/v3/{kind}/programs/show/{day}/{day}/{channel}/timestamp=0")
    if result.get("code") != 200:
        return
    for entry in (result.get("programslist") or {}).get("data", []):
        yield from entry["programs"]
