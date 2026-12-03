import json, os, hashlib, urllib.request, time

TOK = open('/home/sandbox/.vault/github-pcpulse-release-token-5a6e43/password').read().strip()
REPO = 'pcpulse-app/pcpulse'
TAG = 'mwifi-windows-v1.0.0'
HEAD = open('/tmp/head_mwifi.txt').read().strip()
ZIP = os.path.expanduser('~/build/mwifiwin/dist/Mwifi-Windows-1.0.0.zip')
BODY = """M wifi للكمبيوتر 1.0.0

- بيعرض كل الأجهزة المتصلة بالراوتر من الكمبيوتر: IP، عنوان MAC، الماركة (قاعدة IEEE الرسمية)، اسم الجهاز، والنوع تخمينًا.
- كرت جهازك: IP، اسم الشبكة، قوة الإشارة، والمسافة التقريبية من الراوتر.
- الحظر: من صفحة الراوتر (البرنامج يفتحها وينسخ لك عنوان MAC).
- البرنامج بيشتغل محلي على جهازك: واجهة عربية في المتصفح على 127.0.0.1، مفيش إنترنت مطلوب.
- فك الضغط وشغّل Mwifi.exe. ويندوز ممكن يحذّر (برنامج غير موقّع) — More info ثم Run anyway.
- لم يُجرَّب على ويندوز حقيقي."""

def api(m, u, body=None, raw=None, ctype=None):
    data = raw if raw is not None else (None if body is None else json.dumps(body).encode())
    req = urllib.request.Request('https://api.github.com/repos/%s%s' % (REPO, u), method=m, data=data,
        headers={'Authorization': 'Bearer ' + TOK, 'Accept': 'application/vnd.github+json', 'User-Agent': 'mwifi'})
    if ctype: req.add_header('Content-Type', ctype)
    try:
        r = urllib.request.urlopen(req, timeout=60)
        d = r.read()
        return json.loads(d) if d else {}
    except urllib.error.HTTPError as e:
        print('HTTP', m, u, e.code, e.read()[:200]); return {}

old = api('GET', '/releases/tags/' + TAG)
if old:
    api('DELETE', '/releases/%d' % old['id'])
ref = api('GET', '/git/refs/tags/' + TAG)
if ref:
    api('DELETE', '/git/refs/tags/' + TAG)
api('POST', '/git/refs', {'ref': 'refs/tags/' + TAG, 'sha': HEAD})
rel = api('POST', '/releases', {'tag_name': TAG, 'name': 'M wifi للكمبيوتر v1.0.0', 'body': BODY, 'draft': False, 'prerelease': False, 'make_latest': 'false'})
print('release id', rel.get('id'), 'make_latest:', rel.get('make_latest'))
print('html_url', rel.get('html_url'))
apk = open(ZIP, 'rb').read()
print('local bytes', len(apk), 'sha256', hashlib.sha256(apk).hexdigest())
a = api('POST', rel['upload_url'].split('{')[0] + '?name=Mwifi-Windows-1.0.0.zip', raw=apk, ctype='application/zip')
print('asset', a.get('name'), a.get('size'), a.get('browser_download_url'))
print('size matches:', a.get('size') == len(apk))
for i in range(6):
    got = urllib.request.urlopen(a['browser_download_url']).read()
    if hashlib.sha256(got).hexdigest() == hashlib.sha256(apk).hexdigest():
        print('served bytes', len(got), 'identical: True'); break
    print('served bytes', len(got), 'identical: False (cache)'); time.sleep(8)
latest = api('GET', '/releases/latest')
print('repo latest is still:', latest.get('tag_name'))
