"""uiautomator dökümünde "ana ekrana ekle" düğmesini bulup merkez koordinatını yazar."""
import re, sys
import xml.etree.ElementTree as ET

try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(0)
cands = []
for n in root.iter("node"):
    t = (n.get("text") or "").strip()
    desc = (n.get("content-desc") or "").strip()
    label = t or desc
    if not label:
        continue
    lo = label.lower()
    score = 0
    if lo in ("add to home screen", "add automatically", "ana ekrana ekle", "otomatik olarak ekle"):
        score = 3
    elif re.search(r"\badd\b|ekle", lo) and "cancel" not in lo:
        score = 1
    if score:
        m = re.findall(r"\d+", n.get("bounds") or "")
        if len(m) == 4:
            x1, y1, x2, y2 = map(int, m)
            cands.append((score, (x1 + x2) // 2, (y1 + y2) // 2, label))
if cands:
    cands.sort(key=lambda c: -c[0])
    print(cands[0][1], cands[0][2])
    print("button:", cands[0][3], file=sys.stderr)
