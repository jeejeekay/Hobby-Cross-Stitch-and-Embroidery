#!/bin/bash
# push.sh "<message>" [only: space separated job filter like "1.20.1-forge 26.4-fabric"] [task]
cd /home/claude/ports; (cd ../src && python3 generate.py /home/claude/ports/v >/dev/null) || exit 1
python3 - "$2" "${3:-build}" <<'P'
import json,sys
V=json.load(open('/home/claude/src/versions.json')); only=sys.argv[1].split()
inc=[]
for v,i in V.items():
    if v=='all': continue
    for l in (('forge' if v=='1.20.1' else 'neoforge'),'fabric'):
        if not only or f'{v}-{l}' in only or v in only or l in only: inc.append(dict(v=v,loader=l,java=str(i['java'])))
json.dump(dict(task=sys.argv[2],include=inc),open('/home/claude/ports/matrix.json','w'))
print(len(inc),'jobs')
P
git add -A; git commit -qm "$1"; git push -q origin ci/ports 2>&1 | tail -3; git rev-parse --short HEAD
