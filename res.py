import glob,re,base64,sys,os
os.makedirs('/home/claude/ports-shots',exist_ok=True)
for f in sorted(glob.glob('/home/claude/ports-logs/*.log')):
    j=f.split('/')[-1][:-4]; t=open(f).read()
    s=''.join(re.findall(r'(?m)^@@SHOT (\S+)',t))
    if s: open(f'/home/claude/ports-shots/{j}.jpg','wb').write(base64.b64decode(s))
    b=t.split('@@BEGIN')[-1].split('@@END')[0] if '@@BEGIN' in t else ''
    c=b.split('@@NOTES')[0]
    print('==',j,'OK' if '\nOK\n' in b[:10] else '--','pass',len(re.findall('(?m)^PASS',c)),'fail',len(re.findall('(?m)^FAIL',c)),'shots' if s else 'NO SHOTS')
    for l in c.split('\n'):
        if l.startswith('FAIL') or l.startswith('    ') and '.java:' not in l[:60]: print('   ',l[:400])
