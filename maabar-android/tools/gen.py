import itertools, collections

def valid(mask,n,pairs,groups):
    for (a,b,g) in pairs:
        if (mask>>a&1) and (mask>>b&1) and (g<0 or not (mask>>g&1)): return False
    if groups:
        c0=c1=0
        for i in range(n):
            if mask>>i&1:
                if groups[i]==0: c0+=1
                else: c1+=1
        if c0>0 and c1>c0: return False
    return True

def solve(n,cap,rower,pairs,groups):
    full=(1<<n)-1; start=(full,0); goal=(0,1)
    prev={start:None}; q=collections.deque([start])
    while q:
        st=q.popleft()
        if st==goal:
            path=[]; s=st
            while prev[s]: path.append(prev[s][1]); s=prev[s][0]
            return list(reversed(path))
        mask,side=st
        bank=[i for i in range(n) if ((mask>>i)&1)==(1 if side==0 else 0)]
        for k in range(1,cap+1):
            for sub in itertools.combinations(bank,k):
                if rower>=0 and rower not in sub: continue
                nm=mask
                for i in sub: nm^=(1<<i)
                ns=(nm,1-side)
                if ns in prev: continue
                if not valid(nm,n,pairs,groups): continue
                if not valid(full^nm,n,pairs,groups): continue
                prev[ns]=(st,sub); q.append(ns)
    return None

MAN='man'; ANI='animal'; PLT='plant'
cands=[]
def add(title,rule,cap,rower,items,pairs=(),groups=None,family=''):
    sol=solve(len(items),cap,rower,list(pairs),groups)
    if sol: cands.append(dict(title=title,rule=rule,cap=cap,rower=rower,items=items,pairs=list(pairs),groups=groups,min=len(sol),family=family))

FARM=("الفلاح",MAN,0)
# ---------- farmer-style: rower + prey, cap 2 ----------
farm_sets=[
 ("الذئب والعنزة والملفوف","الذئب يأكل العنزة، والعنزة تأكل الملفوف",
  [FARM,("الذئب",ANI,0),("العنزة",ANI,1),("الملفوف",PLT,0)],[(1,2,0),(2,3,0)]),
 ("النمر والغزال والبرسيم","النمر يفترس الغزال، والغزال يأكل البرسيم",
  [("الراعي",MAN,1),("النمر",ANI,2),("الغزال",ANI,3),("البرسيم",PLT,1)],[(1,2,0),(2,3,0)]),
 ("التمساح والقرد والموز","التمساح يفترس القرد، والقرد يأكل الموز",
  [("الصياد",MAN,1),("التمساح",ANI,4),("القرد",ANI,5),("الموز",PLT,2)],[(1,2,0),(2,3,0)]),
 ("الجمل والقمح والحمار","الجمل يأكل القمح، والحمار يأكل القمح",
  [("الراعي",MAN,1),("الجمل",ANI,6),("القمح",PLT,3),("الحمار",ANI,7)],[(1,2,0),(3,2,0)]),
 ("الديك والقمح والثعلب","الثعلب يأكل الديك، والديك يأكل القمح",
  [FARM,("الثعلب",ANI,9),("الديك",ANI,10),("القمح",PLT,3)],[(1,2,0),(2,3,0)]),
 ("الكلب والذئب والعنزة","الكلب يطارد الذئب، والذئب يأكل العنزة",
  [FARM,("الكلب",ANI,8),("الذئب",ANI,0),("العنزة",ANI,1)],[(1,2,0),(2,3,0)]),
]
for t,r,it,pr in farm_sets: add(t,r,2,0,it,pr,family='farm')

# 5-item farmer puzzles: enumerate extra prey with a conflict edge, keep solvable ones
base=[FARM,("الذئب",ANI,0),("العنزة",ANI,1),("الملفوف",PLT,0)]
extra=[("الكلب",ANI,8),("الديك",ANI,10),("الحمار",ANI,7)]
seen=set()
for e in extra:
    for edges in [[(1,2,0),(2,3,0),(4,2,0)],[(1,2,0),(2,3,0),(4,1,0)],[(1,2,0),(2,3,0),(1,4,0)]]:
        it=base+[e]
        key=(tuple(x[0] for x in it),tuple(edges))
        if key in seen: continue
        seen.add(key)
        add("خمسة على المعبر","الذئب يأكل العنزة، والعنزة تأكل الملفوف، وهناك عداوة أخرى",2,0,it,edges,family='farm5')

# ---------- guards and thieves ----------
G=("الحارس",MAN,6); T=("اللص",MAN,7)
for n,cap in [(2,2),(3,2),(3,3),(4,2),(2,3),(4,3)]:
    items=[]; groups=[]
    for i in range(n): items+= [G,T]; groups+=[0,1]
    add(f"{n} حراس و{n} لصوص" if n>2 else "حارسان ولصّان",
        "لا يزيد عدد اللصوص على عدد الحراس في أي ضفة",cap,-1,items,(),groups,'mc')

# ---------- jealous couples ----------
def couples(n):
    items=[]; pairs=[]
    for i in range(n): items+=[(f"رجل {i+1}",MAN,2),(f"امرأة {i+1}",MAN,3)]
    for i in range(n):
        for j in range(n):
            if i!=j: pairs.append((2*i+1,2*j,2*i))
    return items,pairs
for n,cap in [(2,2),(3,2),(4,2),(3,3)]:
    it,pr=couples(n)
    add("زوجان غيوران" if n==2 else f"{n} أزواج غيورون",
        "لا تبقى امرأة مع رجل آخر إلا بحضور زوجها",cap,-1,it,pr,family='jel')

# ---------- family ----------
fam=[("الأب",MAN,2),("الأم",MAN,3),("الابن",MAN,0),("الابنة",MAN,4),("الشرطي",MAN,6),("اللص",MAN,7)]
add("العائلة واللص","الأب لا يبقى مع ابنته بغير الأم، والأم لا تبقى مع ابنها بغير الأب، واللص لا يبقى مع أحد بغير الشرطي",
    2,-1,fam,[(0,3,1),(1,2,0),(5,0,4),(5,1,4),(5,2,4),(5,3,4)],family='fam')
fam8=[("الأب",MAN,2),("الأم",MAN,3),("الابن",MAN,0),("الابنة",MAN,4),("الطفل",MAN,5),("الشرطي",MAN,6),("اللص",MAN,7)]
add("عائلة أكبر","الأب لا يبقى مع ابنته بغير الأم، والأم لا تبقى مع ابنها بغير الأب، واللص لا يبقى مع أحد بغير الشرطي",
    2,-1,fam8,[(0,3,1),(1,2,0),(1,4,0),(6,0,5),(6,1,5),(6,2,5),(6,3,5),(6,4,5)],family='fam8')

# ---------- report ----------
cands.sort(key=lambda c:(c['min'],c['title']))
for c in cands:
    print(f"{c['min']:3d}  {c['family']:5s} cap={c['cap']} n={len(c['items'])}  {c['title']}")
