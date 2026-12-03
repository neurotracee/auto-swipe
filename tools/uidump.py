import io
import re
import sys
from xml.etree import ElementTree as ET

path = sys.argv[1]
s = io.open(path, encoding="utf-8").read()
root = ET.fromstring(s)
for node in root.iter("node"):
    t = node.get("text") or ""
    d = node.get("content-desc") or ""
    b = node.get("bounds")
    clk = node.get("clickable")
    if t or d:
        print(f"{b}\tclick={clk}\t{t}\t{d}")
