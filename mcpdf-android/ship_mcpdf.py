import json, subprocess, os, base64

VER = '1.0.0'
MSG = 'M Cpdf 1.0.0: offline document scanner to PDF for Android'
TAG = 'mcpdf-android-v' + VER
TOK = open(os.path.expanduser('~/.vault/github-pcpulse-release-token-5a6e43/password')).read().strip()
API = "https://api.github.com/repos/pcpulse-app/pcpulse"
src = os.path.expanduser('~/build/mcpdf/android')
APK = os.path.join(src, 'MCpdf-1.0.0.apk')


def _j(t):
    return json.loads(t) if t.strip() else {}


def curl(args, data=None, method=None):
    cmd = ["curl", "-s", "-H", "Authorization: token " + TOK, "-H", "Accept: application/vnd.github+json"]
    if method:
        cmd += ["-X", method]
    cmd += args
    if data is not None:
        with open('/tmp/ship_payload_mcpdf.json', 'w') as f:
            json.dump(data, f)
        cmd += ["-d", "@/tmp/ship_payload_mcpdf.json"]
    return subprocess.run(cmd, capture_output=True, text=True).stdout


names = [l.strip()[2:] for l in open('/tmp/mcpdf_files.txt') if l.strip()]
files = {'mcpdf-android/' + n: os.path.join(src, n) for n in names}

base = _j(curl([API + "/git/ref/heads/main"]))['object']['sha']
base_tree = _j(curl([API + "/git/commits/" + base]))['tree']['sha']
print("base", base[:12], flush=True)

entries = []
for path, local in files.items():
    data = open(local, 'rb').read()
    b = _j(curl([API + "/git/blobs"], {"content": base64.b64encode(data).decode(), "encoding": "base64"}))
    if 'sha' not in b:
        raise SystemExit("blob failed for %s: %s" % (path, b))
    entries.append({"path": path, "mode": "100644", "type": "blob", "sha": b['sha']})
print("blobs ok", len(entries), flush=True)

tree = _j(curl([API + "/git/trees"], {"base_tree": base_tree, "tree": entries}))
commit = _j(curl([API + "/git/commits"], {"message": MSG, "tree": tree['sha'], "parents": [base]}))
print("commit", commit['sha'][:12], flush=True)
curl([API + "/git/refs/heads/main"], {"sha": commit['sha']}, method="PATCH")

body = open('/tmp/body_mcpdf.md').read()
rel = _j(curl([API + "/releases"], {
    "tag_name": TAG,
    "name": "M Cpdf " + VER,
    "body": body,
    "draft": False,
    "prerelease": False,
    "make_latest": "false",
    "target_commitish": commit['sha'],
}))
print("release", rel.get('id'), rel.get('html_url'), flush=True)
if 'id' not in rel:
    raise SystemExit("release failed: %s" % rel)

up = curl(["-X", "POST", "--data-binary", "@" + APK,
           "-H", "Content-Type: application/vnd.android.package-archive",
           rel['upload_url'].split('{')[0] + "?name=MCpdf-1.0.0.apk"])
a = _j(up)
print("asset", a.get('id'), a.get('browser_download_url'), a.get('size'), flush=True)
