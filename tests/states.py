"""states.py ASSETS OUT: every block and every value of its properties, for BlockDataTest."""
import json, sys

assets, out = sys.argv[1:]
props = {p["hash_key"]: p for p in json.load(open(assets + "/properties.json"))}
lines = []
for b in json.load(open(assets + "/blocks.json"))["blocks"]:
    name = "minecraft:" + b["name"]
    lines.append(name)
    for h in b["properties"]:
        p = props[h]
        if p["type"] == "boolean":
            values = ["true", "false"]
        elif "min" in p:
            values = range(p["min"], p["max"] + 1)
        else:
            values = p["values"]
        lines += [f"{name}[{p['serialized_name']}={v}]" for v in values]
open(out, "w").write("\n".join(lines))
print(len(lines))
