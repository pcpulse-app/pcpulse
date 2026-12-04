import json, hashlib, base64, urllib.request, os, glob

TOK = open('/home/sandbox/.vault/github-pcpulse-release-token-5a6e43/password').read().strip()
REPO = 'pcpulse-app/pcpulse'
ROOT = os.path.expanduser('~/build/mchase')
PKG = 'src/com/mdibrahim/meedforzpeed/'
PREFIX = 'meedforzpeed-android/'

def api(method, url, data=None):
    req = urllib.request.Request('https://api.github.com' + url, method=method)
    req.add_header('Authorization', 'token ' + TOK)
    req.add_header('Accept', 'application/vnd.github+json')
    if data is not None:
        req.data = json.dumps(data).encode()
        req.add_header('Content-Type', 'application/json')
    with urllib.request.urlopen(req, timeout=120) as r:
        return json.load(r)

def blob_sha(b):
    return hashlib.sha1(b'blob %d\0' % len(b) + b).hexdigest()

tree = api('GET', '/repos/%s/git/trees/main?recursive=1' % REPO)['tree']
remote = {e['path']: e['sha'] for e in tree if e['type'] == 'blob'}

locals_ = ['AndroidManifest.xml', 'build.sh', 'cars.json', 'police.json', 'traffic.json', 'roads.json']
locals_ += [PKG + f for f in ['MainActivity.java', 'ApkProvider.java']]
locals_ += ['assets/index.html', 'assets/cairo.ttf'] + sorted(glob.glob('assets/*.png')) + sorted(glob.glob('assets/*.jpg'))
locals_ += ['res/values/styles.xml', 'res/mipmap-anydpi-v26/ic_launcher.xml']
locals_ += sorted(glob.glob('res/mipmap-*/*.png'))
locals_ += sorted(glob.glob('tools/*.py'))
locals_ += ['assets/music1.mp3', 'assets/music2.mp3', 'assets/music3.mp3', 'assets/siren.mp3', 'assets/coin.mp3', 'assets/engine.mp3']

for lp in locals_:
    if lp.startswith(PKG):
        rpath = PREFIX + 'src/' + lp[len(PKG):]
    else:
        rpath = PREFIX + lp
    content = open(os.path.join(ROOT, lp), 'rb').read()
    if remote.get(rpath) == blob_sha(content):
        print('same   ', rpath)
        continue
    body = {'message': 'meed for zpeed 1.0.11: ' + lp.split('/')[-1], 'content': base64.b64encode(content).decode()}
    if rpath in remote:
        body['sha'] = remote[rpath]
    try:
        api('PUT', '/repos/%s/contents/%s' % (REPO, rpath), body)
        print('pushed ', rpath)
    except Exception as e:
        print('SKIPPED', rpath, e)

head = api('GET', '/repos/%s/git/refs/heads/main' % REPO)['object']['sha']
print('head', head)
open('/tmp/head_mchase.txt', 'w').write(head)
