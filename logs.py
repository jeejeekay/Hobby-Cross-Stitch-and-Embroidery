#!/usr/bin/env python3
"""logs.py [pattern]: waits for the newest ci/ports run, then prints each job's result and the lines between its @@ marks."""
import subprocess,json,sys,time,re,os
R='repos/jeejeekay/Lillians-Cross-Stitch/actions'
def api(p): return subprocess.run(['gh','api',p],capture_output=True,text=True).stdout
sha=subprocess.run(['git','-C','/home/claude/ports','rev-parse','HEAD'],capture_output=True,text=True).stdout.strip()
end=time.time()+float(os.environ.get('WAIT','540'))
while True:
    r=[x for x in json.loads(api(R+'/runs?branch=ci/ports&per_page=5'))['workflow_runs'] if x['head_sha']==sha]
    if r and r[0]['status']=='completed' or time.time()>end: break
    time.sleep(15)
if not r: sys.exit('no run yet')
jobs=[]
for pg in (1,2):
    jobs+=json.loads(api(f"{R}/runs/{r[0]['id']}/jobs?per_page=100&page={pg}"))['jobs']
os.makedirs('/home/claude/ports-logs',exist_ok=True)
print(r[0]['status'],r[0]['id'],{c:sum(1 for j in jobs if j['conclusion']==c) for c in {j['conclusion'] for j in jobs}})
for j in jobs:
    if j['status']!='completed' or j['name']=='plan': continue
    t=api(f"{R}/jobs/{j['id']}/logs"); t=re.sub(r'(?m)^\d{4}-\S+Z ','',t)
    open(f"/home/claude/ports-logs/{j['name']}.log",'w').write(t)
    print('==',j['name'],j['conclusion'])
