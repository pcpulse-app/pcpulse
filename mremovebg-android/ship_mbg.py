import json, subprocess, os, base64, time, hashlib

VER = '1.0.0'
MSG = 'M remove BG 1.0.0: offline on-device background remover for Android'
TAG = 'mremovebg-android-v' + VER
TOK = open(os.path.expanduser('~/.vault/github-pcpulse-release-token-5a6e43/password')).read().strip()
API = "https://api.github.com/repos/pcpulse-app/pcpulse"
src = os.path.expanduser('~/build/mremovebg')
APK = os.path.join(src, 'MRemoveBG-1.0.0.apk')


def _j(t):
    return json.loads(t) if t.strip() else {}


def curl(args, data=None, method=None):
    cmd = ["curl", "-s", "-H", "Authorization: token " + TOK, "-H", "Accept: application/vnd.github+json"]
    if method:
        cmd += ["-X", method]
    cmd += args
    if data is not None:
        with open('/tmp/ship_payload.json', 'w') as f:
            json.dump(data, f)
        cmd += ["-d", "@/tmp/ship_payload.json"]
    return subprocess.run(cmd, capture_output=True, text=True).stdout


names = open('/tmp/mbg_files.txt').read().split()
files = {'mremovebg-android/' + n: src + '/' + n for n in names}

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

body = open('/tmp/body_mbg.md').read()
rel = _j(curl([API + "/releases"], {
    "tag_name": TAG,
    "name": "M remove BG " + VER,
    "body": body,
    "draft": False,
    "prerelease": False,
    "make_latest": "false",
    "target_commitish": commit['sha'],
}))
print("release", rel.get('id'), rel.get('html_url'), flush=True)
if 'id' not in rel:
    raise SystemExit("release failed: %s" % rel)

up = subprocess.run(["curl", "-s", "-X", "POST",
                     "-H", "Authorization: token " + TOK,
                     "-H", "Content-Type: application/vnd.android.package-archive",
                     "--data-binary", "@" + APK,
                     "https://uploads.github.com/repos/pcpulse-app/pcpulse/releases/%d/assets?name=%s"
                     % (rel['id'], os.path.basename(APK))], capture_output=True, text=True)
print(up.stdout[:400], flush=True)
print("sha256", hashlib.sha256(open(APK, 'rb').read()).hexdigest())
