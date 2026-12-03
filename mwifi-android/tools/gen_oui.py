import csv, struct, re

rows = []
with open('/tmp/oui.csv', newline='', encoding='utf-8', errors='replace') as f:
    for r in csv.DictReader(f):
        if r['Registry'] != 'MA-L':
            continue
        p = int(r['Assignment'], 16)
        name = r['Organization Name'].strip()
        rows.append((p, name))

STRIP = [
    (r'(?i)\s*Co\.,?\s*Ltd\.?$', ''), (r'(?i)\s*Co\.,?\s*Ltd\.$', ''), (r'(?i),?\s*Ltd\.?$', ''),
    (r'(?i),?\s*Inc\.?$', ''), (r'(?i),?\s*Corporation$', ''), (r'(?i),?\s*Corp\.?$', ''),
    (r'(?i),?\s*Company$', ''), (r'(?i),?\s*GmbH$', ''), (r'(?i),?\s*s\.?a\.?$', ''),
    (r'(?i)\s*Technologies\b', ''), (r'(?i)\s*Technology\b', ''), (r'(?i)\s*Electronics\b', ''),
    (r'(?i)\s*Electronic\b', ''), (r'(?i)\s*Communications\b', ''), (r'(?i)\s*Communication\b', ''),
    (r'(?i)\s*International\b', ''), (r'(?i)\s*Systems\b', ''), (r'(?i)\s*System\b', ''),
    (r'(?i)\s*Networks\b', ''), (r'(?i)\s*Network\b', ''), (r'(?i)\s*Devices\b', ''),
    (r'(?i)\s*Computers?\b', ''), (r'(?i)\s*Mobile\b', ''), (r'(?i)\s*GROUP$', ''),
    (r'(?i)\s*CO\.$', ''), (r'(?i)\s*LTD\.$', ''),
]
KNOWN = {
    'apple': 'Apple', 'samsung': 'Samsung', 'huawei': 'Huawei', 'xiaomi': 'Xiaomi',
    'oppo': 'OPPO', 'vivo': 'vivo', 'realme': 'realme', 'oneplus': 'OnePlus',
    'google': 'Google', 'microsoft': 'Microsoft', 'intel': 'Intel', 'honor': 'HONOR',
    'tp-link': 'TP-Link', 'tplink': 'TP-Link', 'd-link': 'D-Link', 'netgear': 'NETGEAR',
    'asus': 'ASUS', 'asustek': 'ASUS', 'lenovo': 'Lenovo', 'hp ': 'HP', 'hewlett': 'HP',
    'dell': 'Dell', 'lg ': 'LG', 'sony': 'Sony', 'espressif': 'Espressif', 'tuya': 'Tuya',
    'amazon': 'Amazon', 'nokia': 'Nokia', 'zte': 'ZTE', 'tcl': 'TCL', 'infinix': 'Infinix',
    'tecno': 'TECNO', 'itel': 'itel', 'motorola': 'Motorola', 'raspberry': 'Raspberry Pi',
    'qihoo': '360', 'guangdong': '', 'liteon': 'Lite-On', 'azurewave': 'AzureWave',
    'murata': 'Murata', 'broadcom': 'Broadcom', 'qualcomm': 'Qualcomm', 'mediatek': 'MediaTek',
}
def short(name):
    low = name.lower()
    for k, v in KNOWN.items():
        if k in low and v:
            return v
    s = name
    for _ in range(3):
        for pat, rep in STRIP:
            s = re.sub(pat, rep, s)
        s = s.strip(' ,.-')
    s = re.sub(r'\s+', ' ', s).strip()
    if len(s) > 24:
        s = s[:24].rsplit(' ', 1)[0]
    return s if s else name[:24]

out = {}
for p, n in rows:
    out[p] = short(n)
items = sorted(out.items())
blob = bytearray()
offs = []
for p, n in items:
    offs.append(len(blob))
    blob += n.encode('utf-8') + b'\0'
with open('assets/oui.dat', 'wb') as f:
    f.write(struct.pack('>I', len(items)))
    for p, _ in items:
        f.write(struct.pack('>I', p))
    for o in offs:
        f.write(struct.pack('>I', o))
    f.write(blob)
print('entries', len(items), 'blob', len(blob))
import os
print('file', os.path.getsize('assets/oui.dat'))
# sanity lookups
def lookup(mac_prefix):
    lo, hi = 0, len(items)-1
    while lo <= hi:
        mid = (lo+hi)//2
        if items[mid][0] == mac_prefix: return items[mid][1]
        if items[mid][0] < mac_prefix: lo = mid+1
        else: hi = mid-1
    return None
print(lookup(0x3C5A37), lookup(0xF0D1A9), lookup(0x286FB9))
