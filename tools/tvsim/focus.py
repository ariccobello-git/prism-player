import re, sys
t = open(sys.argv[1], encoding="utf-8").read()
nodes = re.findall(r'<node [^>]*>', t)
foc = [n for n in nodes if 'focused="true"' in n]
for n in foc:
    g = lambda k: (re.search(k + r'="([^"]*)"', n) or [None, ""])[1]
    print("FOCUS", g("class").split(".")[-1], repr(g("text")), g("content-desc"), g("bounds"))
txt = [m for m in re.findall(r'text="([^"]+)"', t)]
print("TEXTS", " | ".join(txt[:60]))
