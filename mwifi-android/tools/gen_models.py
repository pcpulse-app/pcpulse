import csv, struct, re, collections

BRANDS = {
    'samsung': 'Samsung', 'apple': 'Apple', 'xiaomi': 'Xiaomi', 'oppo': 'OPPO', 'vivo': 'vivo',
    'realme': 'realme', 'honor': 'Honor', 'huawei': 'Huawei', 'google': 'Google', 'oneplus': 'OnePlus',
    'nokia': 'Nokia', 'infinix': 'Infinix', 'tecno': 'TECNO', 'motorola': 'Motorola', 'sony': 'Sony',
    'asus': 'ASUS', 'lenovo': 'Lenovo', 'zte': 'ZTE', 'meizu': 'Meizu', 'nubia': 'nubia',
    'blackshark': 'Black Shark', 'iqoo': 'iQOO', 'redmi': 'Redmi', 'poco': 'POCO',
}

# Chinese words that appear in the dataset's model names
TR = [
    ('一加手机', 'OnePlus'), ('一加', 'OnePlus'), ('真我', 'realme'), ('红米', 'Redmi'), ('小米', 'Xiaomi'),
    ('华为', 'Huawei'), ('荣耀', 'Honor'), ('魅族', 'Meizu'), ('努比亚', 'nubia'), ('中兴', 'ZTE'),
    ('联想', 'Lenovo'), ('摩托罗拉', 'Motorola'), ('诺基亚', 'Nokia'), ('三星', 'Samsung'), ('苹果', 'Apple'),
    ('手机', ''), ('平板', 'Pad'), ('手表', 'Watch'), ('手环', 'Band'), ('青春版', 'Lite'), ('至尊版', 'Ultimate'),
    ('标准版', ''), ('全网通', ''), ('移动版', ''), ('联通版', ''), ('电信版', ''), ('公开版', ''),
    ('国际版', ''), ('中国大陆', ''), ('版', ''), ('（', '('), ('）', ')'), ('，', ','), ('、', ','),
]
CJK = re.compile(r'[\u4e00-\u9fff]+')

def clean_name(raw):
    s = raw.strip()
    for a, b in TR:
        s = s.replace(a, b)
    s = CJK.sub('', s)
    s = re.sub(r'\(.*?\)', '', s)
    s = re.sub(r'\s+', ' ', s).strip(' ,-')
    return s

rows = list(csv.DictReader(open('tools/models_src.csv', encoding='utf-8-sig')))
by_code = {}
for r in rows:
    if r['dtype'] not in ('mob', 'pad'):
        continue
    brand_key = (r['brand'] or '').strip().lower()
    brand = BRANDS.get(brand_key)
    if not brand:
        continue
    name = clean_name(r['model_name'] or '')
    if not name:
        continue
    if not name.lower().startswith(brand.lower().replace(' ', '')):
        name = brand + ' ' + name
    code = (r['model'] or '').strip()
    if not code:
        continue
    key = code.upper().replace(' ', '')
    if len(key) < 4 or len(key) > 24:
        continue
    # keep the shortest/cleanest display for each code
    if key not in by_code or len(name) < len(by_code[key]):
        by_code[key] = name[:44]

print('codes', len(by_code))
items = sorted(by_code.items())
blob = bytearray()
offs = []
for code, name in items:
    offs.append(len(blob))
    blob += name.encode('utf-8') + b'\0'
with open('assets/models.dat', 'wb') as f:
    f.write(struct.pack('>I', len(items)))
    for code, _ in items:
        f.write(struct.pack('>I', len(code)))
    for code, _ in items:
        f.write(code.encode('ascii'))
    for o in offs:
        f.write(struct.pack('>I', o))
    f.write(blob)
import os
print('file', os.path.getsize('assets/models.dat'))
for c in ['SM-G991B', 'SM-S911B', 'CPH2451', 'RMX3085', 'V2207', 'M2101K7AG', 'G011A', 'TA-1053', 'XT1570', 'SM-A525F']:
    print(c, '->', by_code.get(c))
