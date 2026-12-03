#!/usr/bin/env python3
"""Download the Quran text used by this app.

Source: Tanzil Project (https://tanzil.net) - "simple" (Imla'i) script, fully
vowelled, Hafs reading. The download form requires accepting the terms; the terms
allow verbatim copies in any application as long as the source is named, a link to
tanzil.net is given, the text is not changed, and the copyright notice is kept.
See tools/TANZIL_NOTICE.txt - it must stay in the app's about text and this repo.

Output: tools/tanzil_simple.txt, one ayah per line, 6236 ayahs, no comments.
"""
import os, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "tanzil_simple.txt")
NOTICE = os.path.join(HERE, "TANZIL_NOTICE.txt")
URL = "https://tanzil.net/pub/download/index.php?quranType=simple&outType=txt&agree=true"

NOTICE_TEXT = """Tanzil Quran Text
Copyright (C) 2007-2021 Tanzil Project
License: Creative Commons Attribution 3.0

This copy of the Quran text is carefully produced, highly verified and
continuously monitored by a group of specialists in Tanzil Project.

TERMS OF USE:
- Permission is granted to copy and distribute verbatim copies of this text,
  but CHANGING IT IS NOT ALLOWED.
- This Quran text can be used in any website or application, provided that its
  source (Tanzil Project) is clearly indicated, and a link is made to
  tanzil.net to enable users to keep track of changes.
- This copyright notice shall be included in all verbatim copies of the text,
  and shall be reproduced appropriately in all files derived from or
  containing substantial portion of this text.

Please check updates at: http://tanzil.net/updates/
"""


def main():
    req = urllib.request.Request(URL, headers={"User-Agent": "ruqyah-android/1.0"})
    with urllib.request.urlopen(req, timeout=60) as r:
        raw = r.read().decode("utf-8")
    lines = [l for l in raw.splitlines() if l and not l.startswith("#")]
    assert len(lines) == 6236, len(lines)
    open(OUT, "w", encoding="utf-8").write("\n".join(lines) + "\n")
    open(NOTICE, "w", encoding="utf-8").write(NOTICE_TEXT)
    print("ayahs", len(lines), "->", OUT)


if __name__ == "__main__":
    main()
