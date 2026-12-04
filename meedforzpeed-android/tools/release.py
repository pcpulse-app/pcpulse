import json, os, hashlib, urllib.request, urllib.error

TOK = open('/home/sandbox/.vault/github-pcpulse-release-token-5a6e43/password').read().strip()
REPO = 'pcpulse-app/pcpulse'
TAG = 'meedforzpeed-android-v1.0.7'
NAME = 'Meed for Zpeed v1.0.7'
HEAD = open('/tmp/head_mchase.txt').read().strip()
APK = os.path.expanduser('~/build/mchase/MeedForZpeed-1.0.7.apk')
ASSET = 'MeedForZpeed-1.0.7.apk'
BODY = """Meed for Zpeed 1.0.7

A top-down police chase game, made from the user's own HTML game, on the phone.

Fixed in 1.0.7
- A parked van that was painted into the night road art, standing on the right pavement,
  is gone. Nothing on the pavement now looks like traffic: the sidewalk reads as empty
  pavement with its paving lines, and the streetlamp, trees and buildings are untouched.
- Every moving car is clamped to the painted asphalt on spawn and on every frame, so the
  player, the traffic and the police cannot end up on the sidewalk.
- Checked both roads (night city and day highway) over a long run: no car-shaped thing
  outside the asphalt in the art, and no moving car outside the lanes.

Included from 1.0.6
- The arrow buttons are gone. You drive with your finger: touch anywhere on the road and
  drag, and the car follows your finger sideways one to one, so it sits under your thumb.
  Slide your finger up to speed up, down to brake, lift to coast.
- The road scrolls the right way: the ground moves behind the car the way it does when
  you drive forward, instead of reading as driving backwards.
- Fewer civilian cars: about two on the road at a time instead of five, capped at five.
- The five wanted stars sit inside their box, spaced and drawn as one row.
- The speed counter has the label on its own line and a live number with the unit beside it.
- The red "a police patrol is chasing you" alert is gone (since 1.0.3).
- His road art is the road: a night city street, tiled and scrolling under the traffic,
  with a daytime highway as a second road you can pick on the start screen.
- Civilian traffic uses his four road cars (yellow, grey, white, purple).
- Garage: ten cars, his artwork, from a free black sedan up to a 4200-coin armoured car.
- Five coin upgrades: top speed, handling, nitro, coin magnet, coin value.
- Police escalate with the wanted level: white cruiser, blue and white car, black SUV,
  armoured ram truck, SWAT truck. Tougher ones take more hits and drive faster.
- Vibration on a crash; no ads, no account, works offline; progress saved on the phone.
- Auto-update check against this repo.

Not tested on a real phone yet."""

def api(m, u, body=None, raw=None, ctype=None, ok404=False):
    full = u if u.startswith('http') else 'https://api.github.com/repos/%s%s' % (REPO, u)
    data = raw if raw is not None else (None if body is None else json.dumps(body).encode())
    req = urllib.request.Request(full, method=m, data=data,
        headers={'Authorization': 'Bearer ' + TOK, 'Accept': 'application/vnd.github+json', 'User-Agent': 'meedforzpeed'})
    if ctype: req.add_header('Content-Type', ctype)
    try:
        r = urllib.request.urlopen(req, timeout=180)
        d = r.read()
        return json.loads(d) if d else {}
    except urllib.error.HTTPError as e:
        if ok404 and e.code == 404:
            return None
        print('HTTP', m, u, e.code, e.read()[:300]); raise

old = api('GET', '/releases/tags/' + TAG, ok404=True)
if old:
    api('DELETE', '/releases/%d' % old['id'])
    print('deleted old release')
ref = api('GET', '/git/refs/tags/' + TAG, ok404=True)
if ref:
    api('DELETE', '/git/refs/tags/' + TAG)
    print('deleted old tag')
api('POST', '/git/refs', {'ref': 'refs/tags/' + TAG, 'sha': HEAD})
rel = api('POST', '/releases', {'tag_name': TAG, 'name': NAME, 'body': BODY,
                                'draft': False, 'prerelease': False, 'make_latest': 'false'})
print('release id', rel.get('id'), 'make_latest:', rel.get('make_latest'))
print('html_url', rel.get('html_url'))
apk = open(APK, 'rb').read()
print('local bytes', len(apk), 'sha256', hashlib.sha256(apk).hexdigest())
a = api('POST', rel['upload_url'].split('{')[0] + '?name=' + ASSET, raw=apk, ctype='application/vnd.android.package-archive')
print('asset', a['name'], a['size'], a['browser_download_url'])
print('size matches:', a['size'] == len(apk))
got = urllib.request.urlopen(a['browser_download_url']).read()
print('served bytes', len(got), 'identical:', hashlib.sha256(got).hexdigest() == hashlib.sha256(apk).hexdigest())
latest = api('GET', '/releases/latest')
print('repo latest is still:', latest['tag_name'])
