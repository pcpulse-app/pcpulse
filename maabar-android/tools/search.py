import itertools
exec(open('gen.py').read().split('# ---------- report ----------')[0])
res=[]
prey=[("الذئب",ANI,0),("العنزة",ANI,1),("الملفوف",PLT,0),("الكلب",ANI,8),("الديك",ANI,10)]
for k in (3,4):
    for combo in itertools.combinations(range(len(prey)),k):
        items=[FARM]+[prey[i] for i in combo]
        n=len(items)
        # all conflict graphs on the prey: each edge (a,b) with guard 0 (the farmer)
        edges=[(i,j) for i in range(1,n) for j in range(i+1,n)]
        for m in range(1,1<<len(edges)):
            pr=[edges[e]+(0,) for e in range(len(edges)) if m>>e&1]
            sol=solve(n,2,0,pr,None)
            if sol and len(sol)>=9:
                res.append((len(sol),tuple(combo),tuple(pr),len(sol)))
seen={}
for r in sorted(res):
    seen.setdefault((r[0],r[1]),r)
for r in sorted(seen.values())[:14]:
    print(r[0], [prey[i][0] for i in r[1]], r[2])
