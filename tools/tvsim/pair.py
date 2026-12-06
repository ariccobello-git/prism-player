#!/usr/bin/env python3
"""Reads the pairing address and code from a uiautomator dump and prints 'PORT CODE'."""
import re, sys
t = open(sys.argv[1], encoding="utf-8").read()
m = re.search(r"http://[0-9.]+:(\d+)", t)
c = re.search(r'text="([A-HJ-NP-Z2-9]{4}[ \-]?[A-HJ-NP-Z2-9]{4})"', t)
if not (m and c): sys.exit(1)
print(m.group(1), re.sub(r"[ \-]", "", c.group(1)))
