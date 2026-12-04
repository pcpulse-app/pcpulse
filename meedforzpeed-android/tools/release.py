import json, os, hashlib, urllib.request, urllib.error

TOK = open('/home/sandbox/.vault/github-pcpulse-release-token-5a6e43/password').read().strip()
REPO = 'pcpulse-app/pcpulse'
TAG = 'meedforzpeed-android-v1.0.3'
NAME = 'Meed for Zpeed v1.0.3'
HEAD = open('/tmp/head_mchase.txt').read().strip()
APK = os.path.expanduser('~/build/mchase/MeedForZpeed-1.0.3.apk')
ASSET = 'MeedForZpeed-1.0.3.apk'
BODY = """Meed for Zpeed 1.0.3

A top-down police chase game, made from the user's own HTML game, on the phone.

- The red "a police patrol is chasing you" alert is gone from the game. The five-star
  wanted box, the siren, and the police cars are all unchanged.
- The sound button moved into the top row of counters, so nothing floats over a number
  any more.
- His road art is the road: a night city street with buildings, streetlights and a
  crosswalk, tiled and scrolling under the traffic. A daytime highway is a second road
  you can pick on the start screen; the choice is saved.
- The painted lanes in the art drive the game's lane positions, so the lane lines sit
  under the cars instead of drifting.
- Civilian traffic uses his four road cars (yellow, grey, white, purple).
- Garage: ten cars, his artwork. Black sedan free and default; red 350, yellow 550,
  orange 800, blue 1100, green Lamborghini 1500, teal race car 2000, dark red carbon 2600,
  black and blue hypercar 3300, grey armoured car 4200 coins.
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
