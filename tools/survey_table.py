#!/usr/bin/env python3
"""survey_table.py survey.json: what stands between the most used plugins and a translation."""
import json, collections, sys
r=json.load(open(sys.argv[1])); r.sort(key=lambda x:-x["downloads"])
C=collections.Counter(); W=collections.Counter(); EV=collections.Counter(); dl=collections.Counter(); act=[]
for x in r:
    p=collections.defaultdict(dict, x["report"])
    if p["verdict"]=="accepted": act.append((x["slug"],x["downloads"],x["license"])); c="now"
    elif not p["classes"]: c="unreadable: "+str(str(p["reason"]))[:60]
    elif p["internals"] or p["generates_code"]: c="internals"
    elif p["loads_classes"] or p["native_or_processes"] or p["libraries"] or "paper-plugin.yml" in str(p["reason"]): c="loaders"
    else:
        n=len({**p["missing_api"],**p["without_effect"]})+len(p["missing_events"])
        c="api only "+("<=10" if n<=10 else "<=40" if n<=40 else ">40")
        for k in {**p["missing_api"],**p["without_effect"]}: W[k]+=1
        for k in p["missing_events"]: EV[k]+=1
    C[c]+=1; dl[c]+=x["downloads"]; x["c"]=c
print(C, dl); print("now:", act)
print(W.most_common(60)); print(EV.most_common(50))
I=collections.Counter(k for x in r for k in (x["report"].get("internals") or {}))
print(I.most_common(25))
for x in r[:45]: print(x["slug"],x["downloads"],x["license"],"|",x["c"],"|",x["report"].get("reason","")[:170])
