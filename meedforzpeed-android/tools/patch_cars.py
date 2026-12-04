# Six extra cars built from his own sprites by recolour (no new art), appended to the
# garage as the expensive end of the ladder. The ten cars he already has keep their ids,
# names, prices and stock handling exactly; the new ones carry a speed and a handling
# multiplier that shows on the card and actually feeds the driving code.
# The car list itself lives in cars.json and is turned into JS by build_html.py, so the
# six rows are added there and the JS template is taught the two new fields.
# Executed inside build_html.py after patch_end.py (and before cars.json is read).

NEW_CARS = [
    {"id": "violet", "name": "البنفسجي الشبح",  "file": "car_violet.png", "price": 4800, "spd": 1.01, "grip": 1.06, "src": None},
    {"id": "lime",   "name": "الليموني الصاروخ", "file": "car_lime.png",   "price": 5500, "spd": 1.02, "grip": 1.08, "src": None},
    {"id": "pink",   "name": "الوردي المتوحش",  "file": "car_pink.png",   "price": 6300, "spd": 1.03, "grip": 1.10, "src": None},
    {"id": "gold",   "name": "الذهبي الملكي",   "file": "car_gold.png",   "price": 7200, "spd": 1.04, "grip": 1.12, "src": None},
    {"id": "ice",    "name": "الأزرق الجليدي",  "file": "car_ice.png",    "price": 8200, "spd": 1.05, "grip": 1.14, "src": None},
    {"id": "neon",   "name": "النيون الأخضر",   "file": "car_neon.png",   "price": 9500, "spd": 1.06, "grip": 1.16, "src": None}
]

CARS_CSS = """        .car-stat {
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 6px;
            font-size: 0.55rem;
            font-weight: 800;
            color: #7c8ba1;
            margin-top: 3px;
            flex-wrap: wrap;
        }
        .car-stat span { white-space: nowrap; }
        .car-stat .up { color: #4ade80; }
"""

# --- cars.json: append the six recolours once, keeping prices ascending ---
import json as _json
_cp = os.path.expanduser('~/build/mchase/cars.json')
_cars = _json.load(io.open(_cp, encoding='utf-8'))
_have = set(c['id'] for c in _cars)
_added = 0
for _c in NEW_CARS:
    if _c['id'] not in _have:
        _cars.append(_c)
        _added += 1
if _added:
    _json.dump(_cars, io.open(_cp, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
print('cars.json: +%d cars, now %d' % (_added, len(_cars)))
assert len(_cars) == 16 and [c['price'] for c in _cars] == sorted(c['price'] for c in _cars)

# --- what the chosen car does to the driving code ---
sub("""function playerImg() { return CAR_IMG[save.car] || CAR_IMG.black; }""",
    """function playerImg() { return CAR_IMG[save.car] || CAR_IMG.black; }
function carMul() {
    const c = CARS.find(function (x) { return x.id === save.car; }) || CARS[0];
    return { spd: c.spd || 1, grip: c.grip || 1 };
}""", 'car multiplier helper')

sub("""    const moveAccel = 0.9 * handleMul();""",
    """    const moveAccel = 0.9 * handleMul() * carMul().grip;""", 'car handling feeds driving')

sub("""    baseSpeed = (6 + Math.min(8.5, score / 420)) * speedMul();""",
    """    baseSpeed = (6 + Math.min(8.5, score / 420)) * speedMul() * carMul().spd;""", 'car speed feeds driving')

sub("""    baseSpeed = 6 * speedMul();""",
    """    baseSpeed = 6 * speedMul() * carMul().spd;""", 'car speed at run start')

# --- the card shows both numbers ---
sub("""        const st = document.createElement('div');
        st.className = 'car-state ' + (sel ? 'sel' : owned ? 'own' : 'price');
        st.textContent = sel ? 'مُختارة' : owned ? 'اختيار' : '🪙 ' + c.price;
        el.appendChild(img);
        el.appendChild(nm);
        el.appendChild(st);""",
    """        const st = document.createElement('div');
        st.className = 'car-state ' + (sel ? 'sel' : owned ? 'own' : 'price');
        st.textContent = sel ? 'مُختارة' : owned ? 'اختيار' : '🪙 ' + c.price;
        const stats = document.createElement('div');
        stats.className = 'car-stat';
        const spdPct = Math.round((c.spd || 1) * 100);
        const gripPct = Math.round((c.grip || 1) * 100);
        const s1 = document.createElement('span');
        s1.textContent = 'سرعة ' + spdPct + '%';
        if (spdPct > 100) s1.className = 'up';
        const s2 = document.createElement('span');
        s2.textContent = 'تحكم ' + gripPct + '%';
        if (gripPct > 100) s2.className = 'up';
        stats.appendChild(s1);
        stats.appendChild(s2);
        el.appendChild(img);
        el.appendChild(nm);
        el.appendChild(st);
        el.appendChild(stats);""", 'car stat line in the card')

# --- sixteen cars need the garage to scroll, and slightly shorter art helps ---
sub("""        #garage-screen { background: #090d16; backdrop-filter: none; -webkit-backdrop-filter: none; }""",
    """        #garage-screen {
            background: #090d16;
            backdrop-filter: none;
            -webkit-backdrop-filter: none;
            justify-content: flex-start;
            overflow-y: auto;
            -webkit-overflow-scrolling: touch;
        }
        #garage-screen .garage-card { flex: 0 0 auto; max-height: none; }
""" + CARS_CSS, 'garage scrolls with sixteen cars')

sub("""        .car-card img {
            height: 104px;""",
    """        .car-card img {
            height: 88px;""", 'shorter car art so sixteen fit the scroll better')

assert 'carMul().grip' in html and 'carMul().spd' in html and 'function carMul()' in html
assert 'car-stat' in html and 'overflow-y: auto' in html
