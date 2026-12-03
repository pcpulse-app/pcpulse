#!/usr/bin/env python3
"""Fetch the complete Hisn al-Muslim Arabic text from the publisher's API.

Source: https://www.hisnmuslim.com/api/ar/husn_ar.json returns 132 chapter ids and
titles; each chapter is then fetched from https://www.hisnmuslim.com/api/ar/<ID>.json
whose single key is the chapter title and whose items carry ID, ARABIC_TEXT, REPEAT.

The feed is UTF-8 with a BOM, hence utf-8-sig. Output: tools/husn_ar_merged.json
(a list of {id, title, items:[{t, r}]}) which tools/gen_data.py turns into Data.java.
"""
import json, os, sys, time, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "husn_ar_merged.json")
BASE = "https://www.hisnmuslim.com/api/ar/"


def get(url, tries=4):
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "hisn-android/1.0"})
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.loads(r.read().decode("utf-8-sig"))
        except Exception:
            if i == tries - 1:
                raise
            time.sleep(1.5 * (i + 1))


def main():
    index = get(BASE + "husn_ar.json")
    merged = []
    for entry in index:
        cid, title = entry[0], entry[1]
        data = get(BASE + "%s.json" % cid)
        items = []
        for key in data:
            for it in data[key]:
                items.append({"t": it["ARABIC_TEXT"], "r": int(it.get("REPEAT", 1) or 1)})
        merged.append({"id": int(cid), "title": title, "items": items})
        print("chapter %3s %-40s %2d" % (cid, title[:40], len(items)))
    json.dump(merged, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("chapters", len(merged), "adhkar", sum(len(c["items"]) for c in merged))


if __name__ == "__main__":
    main()
