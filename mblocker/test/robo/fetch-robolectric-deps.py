import os, subprocess, xml.etree.ElementTree as ET
BASE = "https://repo1.maven.org/maven2/"
OUT = os.path.expanduser("~/build/mblocker/robo/libs")
os.makedirs(OUT, exist_ok=True)
NS = "{http://maven.apache.org/POM/4.0.0}"
seen, jars = set(), []

def get(url):
    r = subprocess.run(["curl", "-sL", "--max-time", "60", url], capture_output=True)
    return r.stdout

def resolve(group, artifact, version, depth=0):
    key = (group, artifact, version)
    if key in seen or depth > 6:
        return
    seen.add(key)
    path = group.replace('.', '/') + "/" + artifact + "/" + version + "/" + artifact + "-" + version
    f = os.path.join(OUT, artifact + "-" + version + ".jar")
    if os.path.exists(f) and os.path.getsize(f) > 0:
        jars.append(f)
    else:
        jar = get(BASE + path + ".jar")
        if jar[:2] == b'PK':
            open(f, "wb").write(jar)
            jars.append(f)
        else:
            print("no jar", key, flush=True)
    pom = get(BASE + path + ".pom")
    if not pom:
        print("no pom", key, flush=True); return
    try:
        root = ET.fromstring(pom)
    except Exception as e:
        print("bad pom", key, e, flush=True); return
    for dep in root.iter(NS + "dependency"):
        def t(tag):
            el = dep.find(NS + tag)
            return el.text.strip() if el is not None and el.text else None
        scope = t("scope") or "compile"
        if scope in ("test", "provided", "system") or t("optional") == "true":
            continue
        ver = t("version")
        if not ver or ver.startswith("${"):
            continue
        resolve(t("groupId"), t("artifactId"), ver, depth + 1)

resolve("org.robolectric", "robolectric", "4.14.1")
resolve("junit", "junit", "4.13.2")
print("DONE jars:", len(jars), flush=True)
