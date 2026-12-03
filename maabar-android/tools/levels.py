import itertools, collections, json, sys

def valid(mask, n, pairs, groups):
    items=[i for i in range(n) if mask>>i & 1]
    for (a,b,g) in pairs:
        if (mask>>a & 1) and (mask>>b & 1) and (g<0 or not (mask>>g & 1)):
            return False
    if groups:
        c0=sum(1 for i in items if groups[i]==0); c1=sum(1 for i in items if groups[i]==1)
        if c0>0 and c1>c0: return False
    return True

def solve(n, cap, rower, pairs, groups):
    full=(1<<n)-1
    start=(full,0); goal=(0,1)
    def moves(mask, side):
        # items on the boat's bank
        bank=[i for i in range(n) if ((mask>>i)&1)==(1 if side==0 else 0)]
        for k in range(1,cap+1):
            for sub in itertools.combinations(bank,k):
                if rower>=0 and rower not in sub: continue
                yield sub
    prev={start:None}; q=collections.deque([start])
    while q:
        st=q.popleft()
        if st==goal:
            path=[]; s=st
            while prev[s]: path.append(prev[s][1]); s=prev[s][0]
            return list(reversed(path))
        mask,side=st
        for sub in moves(mask,side):
            nm=mask
            for i in sub: nm ^= (1<<i)
            ns=(nm,1-side)
            if ns in prev: continue
            if not valid(nm,n,pairs,groups): continue
            if not valid(full^nm,n,pairs,groups): continue
            prev[ns]=(st,sub); q.append(ns)
    return None

# ---------------- level pool ----------------
# item: (name, icon kind, variant)
MAN='man'; ANI='animal'; PLT='plant'
def lv(title,rule,cap,rower,items,pairs=(),groups=None):
    return dict(title=title,rule=rule,cap=cap,rower=rower,items=items,pairs=list(pairs),groups=groups)

FARM=("الفلاح",MAN,0)
levels=[]
# --- farmer family ---
levels.append(lv("العنزة والذئب","الذئب يأكل العنزة لو تُركا وحديهما",2,0,
   [FARM,("الذئب",ANI,0),("العنزة",ANI,1)],[(1,2,0)]))
levels.append(lv("الذئب والعنزة والملفوف","الذئب يأكل العنزة، والعنزة تأكل الملفوف",2,0,
   [FARM,("الذئب",ANI,0),("العنزة",ANI,1),("الملفوف",PLT,0)],[(1,2,0),(2,3,0)]))
levels.append(lv("النمر والغزال والبرسيم","النمر يفترس الغزال، والغزال يأكل البرسيم",2,0,
   [("الراعي",MAN,1),("النمر",ANI,2),("الغزال",ANI,3),("البرسيم",PLT,1)],[(1,2,0),(2,3,0)]))
levels.append(lv("الكلب والعنزة والملفوف","الكلب يطارد العنزة، والعنزة تأكل الملفوف",2,0,
   [FARM,("الكلب",ANI,8),("العنزة",ANI,1),("الملفوف",PLT,0)],[(1,2,0),(2,3,0)]))
levels.append(lv("أربعة على المعبر","الذئب يأكل العنزة، والعنزة تأكل الملفوف، والكلب يطارد الذئب",2,0,
   [FARM,("الذئب",ANI,0),("العنزة",ANI,1),("الملفوف",PLT,0),("الكلب",ANI,8)],
   [(1,2,0),(2,3,0),(4,1,0)]))
levels.append(lv("التمساح والقرد","التمساح يفترس القرد، والقرد يأكل الموز",2,0,
   [("الصياد",MAN,1),("التمساح",ANI,4),("القرد",ANI,5),("الموز",PLT,2)],[(1,2,0),(2,3,0)]))
levels.append(lv("الجمل والقمح","الجمل يأكل القمح، والراعي لا يتركه وحده",2,0,
   [("الراعي",MAN,1),("الجمل",ANI,6),("القمح",PLT,3),("الحمار",ANI,7)],[(1,2,0),(3,2,0)]))
# --- guards and thieves (missionaries / cannibals) ---
G=("الحارس",MAN,6); T=("اللص",MAN,7)
levels.append(lv("حارسان ولصّان","لا يزيد اللصوص على الحراس في أي ضفة",2,-1,
   [G,T,G,T],groups=[0,1,0,1]))
levels.append(lv("ثلاثة حراس وثلاثة لصوص","لا يزيد اللصوص على الحراس في أي ضفة",2,-1,
   [G,T,G,T,G,T],groups=[0,1,0,1,0,1]))
levels.append(lv("أربعة حراس وأربعة لصوص","لا يزيد اللصوص على الحراس في أي ضفة",2,-1,
   [G,T,G,T,G,T,G,T],groups=[0,1,0,1,0,1,0,1]))
levels.append(lv("حارس وثلاثة لصوص","لا يزيد اللصوص على الحراس في أي ضفة",3,-1,
   [G,T,T,T],groups=[0,1,1,1]))
levels.append(lv("حارسان وثلاثة لصوص","لا يزيد اللصوص على الحراس في أي ضفة",2,-1,
   [G,G,T,T,T],groups=[0,0,1,1,1]))
# --- jealous couples ---
def couples(n,cap=2):
    items=[]; names=[("رجل",MAN,2),("امرأة",MAN,3)]
    for i in range(n):
        items.append((f"رجل {i+1}",MAN,2)); items.append((f"امرأة {i+1}",MAN,3))
    pairs=[]
    for i in range(n):
        for j in range(n):
            if i!=j: pairs.append((2*i+1, 2*j, 2*i))   # wife i with man j needs husband i
    return items,pairs
it,pr=couples(2); levels.append(lv("زوجان غيوران","لا تبقى امرأة مع رجل آخر إلا بحضور زوجها",2,-1,it,pr))
it,pr=couples(3); levels.append(lv("ثلاثة أزواج غيورة","لا تبقى امرأة مع رجل آخر إلا بحضور زوجها",2,-1,it,pr))
# --- family ---
fam=[("الأب",MAN,2),("الأم",MAN,3),("الابن",MAN,0),("الابنة",MAN,4),("الشرطي",MAN,6),("اللص",MAN,7)]
fam_pairs=[(0,3,1),(1,2,0),(5,0,4),(5,1,4),(5,2,4),(5,3,4)]
levels.append(lv("العائلة واللص","الأب لا يبقى مع ابنته بغير الأم، والأم لا تبقى مع ابنها بغير الأب، واللص لا يبقى مع أحد بغير الشرطي",2,-1,fam,fam_pairs))

out=[]
for i,L in enumerate(levels):
    n=len(L['items'])
    sol=solve(n,L['cap'],L['rower'],L['pairs'],L['groups'])
    out.append((i+1,L['title'],n,L['cap'],'OK' if sol else 'UNSOLVED', len(sol) if sol else -1))
for o in out: print(o)
