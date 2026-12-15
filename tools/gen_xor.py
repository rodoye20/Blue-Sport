#!/usr/bin/env python3
"""يولّد byte arrays مشفّرة بـ XOR للـ URLs"""

KEY = 0x5A

URLS = {
    "ENC_DATA_URL": "https://a.api.rodoye.com/data.json",
    "ENC_MATCH_CONFIG": "https://a.api.rodoye.com/match.json",
    "ENC_GAME_DETAIL": "https://webws.365scores.com/web/game/",
    "ENC_TEAM_LOGO_BASE": (
        "https://imagecache.365scores.com/image/upload/"
        "f_png,w_128,h_128,c_limit,q_auto:eco,dpr_3,"
        "d_Competitors:default1.png/v3/Competitors/"
    ),
}

def xor_encode(s: str, key: int) -> list:
    return [b ^ key for b in s.encode("ascii")]

for name, url in URLS.items():
    enc = xor_encode(url, KEY)
    print(f"static const unsigned char {name}[] = {{")
    for i in range(0, len(enc), 8):
        row = ", ".join(f"0x{b:02X}" for b in enc[i:i + 8])
        print(f"    {row},")
    print("};\n")

# للتحقق
print("// Verification:")
for name, url in URLS.items():
    enc = xor_encode(url, KEY)
    decoded = bytes(b ^ KEY for b in enc).decode("ascii")
    print(f"// {name}: {decoded} ({'OK' if decoded == url else 'FAIL'})")