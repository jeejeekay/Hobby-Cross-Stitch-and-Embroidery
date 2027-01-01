import glob,re,collections
g=collections.defaultdict(list)
for f in sorted(glob.glob('/home/claude/ports-logs/*.log')):
    j=f.split('/')[-1][:-4]; t=open(f).read()
    if '@@BEGIN\nOK' in t: continue
    b=t.split('@@BEGIN')[-1].split('@@END')[0]; L=b.split('\n'); n=0
    for i,l in enumerate(L):
        m=re.search(r'(?:^|/)([\w./-]*\.java):(\d+): error: (.*)',l)
        if m: n+=1; g[(m.group(1).split('/')[-1]+': '+m.group(3),L[i+1].strip()[:170],' | '.join(x.strip() for x in L[i+2:i+5] if re.search('symbol|location|reason|required',x))[:260])].append(j)
    if not n: g[('NO JAVA ERROR',j,'\n   '.join([x for x in L if x.strip()][:14])[:1500])].append(j)
for k,v in sorted(g.items(),key=lambda x:-len(x[1])): print(len(v),' '.join(v)); print('  ',*k,sep='\n   ')
