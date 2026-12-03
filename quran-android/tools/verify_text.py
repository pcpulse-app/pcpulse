#!/usr/bin/env python3
"""Integrity check of tools/tanzil_uthmani.txt (run: python3 verify_text.py).
1. 6236 ayahs; per-surah counts equal Tanzil's own metadata (quran-data.js), 114 surahs.
2. Cross-check against two other publishers' copies (alquran.cloud 'quran-uthmani', quran.com 'text_uthmani'):
   per ayah, letters-only skeleton must match (marks, tatweel and alef/yeh variants normalised).
   Also reports exact equality with alquran.cloud (a Tanzil mirror)."""
import json, re, hashlib, os
H = os.path.dirname(os.path.abspath(__file__))
raw = open(H + '/tanzil_uthmani.txt', encoding='utf-8').read()
lines = [l for l in raw.splitlines() if l and not l.startswith('#')]
js = open(H + '/quran-data.js', encoding='utf-8').read()
sura = re.search(r"QuranData\.Sura = \[(.*?)\n\];", js, re.S).group(1)
counts = [int(r[1]) for r in re.findall(r"\[(\d+), (\d+), (\d+), (\d+), '", sura)]
assert len(counts) == 114 and sum(counts) == 6236 == len(lines), (len(counts), sum(counts), len(lines))
ref = []
i = 0
for n in counts:
    ref.append(lines[i:i + n]); i += n
# Tanzil puts the basmala in front of ayah 1 of every surah except 1 and 9; split it off (first 4 words)
BASM_SKEL = None
def _sk(s):
    s = re.sub(r'[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u200c\u200d]', '', s)
    return s.replace('\u0671', '\u0627').replace(' ', '')
BASM_SKEL = _sk(ref[0][0])
basm = [False] * 114
body = [list(s) for s in ref]
for si in range(2, 115):
    if si == 9: continue
    w = ref[si - 1][0].split(' ')
    assert _sk(' '.join(w[:4])) == BASM_SKEL, si
    basm[si - 1] = True
    body[si - 1][0] = ' '.join(w[4:])
ref_with = ref
ref = body
def skel(s):
    s = re.sub(r'[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u200c\u200d]', '', s)
    s = re.sub(r'[\u0622\u0623\u0625\u0671]', '\u0627', s)
    s = s.replace('\u0649', '\u064a').replace('\u06cc', '\u064a').replace('\u0629', '\u0647')
    return s.replace(' ', '').replace('\u0621', '').replace('\ufeff', '')
BASM = 'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ'
aq = json.load(open(H + '/aq_uthmani.json'))['data']['surahs']
qc = json.load(open(H + '/qc_uthmani.json'))['verses']
assert len(aq) == 114 and [len(s['ayahs']) for s in aq] == counts, 'alquran.cloud counts differ'
qcm = {v['verse_key']: v['text_uthmani'] for v in qc}
exact = skel_aq = skel_qc = 0; bad = []
for si, s in enumerate(ref, 1):
    for ai, t in enumerate(s, 1):
        a = aq[si - 1]['ayahs'][ai - 1]['text']
        q = qcm['%d:%d' % (si, ai)]
        if re.sub(r'[\u06d6-\u06dc\u06de\u06e9 \ufeff]', '', a) == re.sub(r'[\u06d6-\u06dc\u06de\u06e9 ]', '', ref_with[si - 1][ai - 1]): exact += 1
        if skel(a) == skel(ref_with[si - 1][ai - 1]): skel_aq += 1
        if skel(q) == skel(t): skel_qc += 1
        else: bad.append(('qc', si, ai))
        if skel(a) != skel(ref_with[si - 1][ai - 1]): bad.append(('aq', si, ai))
print('basmala prefix split from %d surahs (all equal to 1:1 letters); 1 and 9 untouched' % sum(basm))
print('surahs 114, ayahs', len(lines), 'per-surah counts == Tanzil metadata: OK')
print('letters-skeleton equal to alquran.cloud: %d/6236, to quran.com: %d/6236' % (skel_aq, skel_qc))
print('equal to alquran.cloud ignoring waqf/sign marks: %d/6236' % exact)
print('sha256 of tanzil_uthmani.txt:', hashlib.sha256(open(H + '/tanzil_uthmani.txt', 'rb').read()).hexdigest())
print('mismatches:', bad[:30], len(bad))
