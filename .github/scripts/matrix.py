import json, sys
# which versions and loaders to test: all, or the ones named in the commit message as [test 1.21.1 26.4-fabric]
versions = json.load(open('versions.json')); only = sys.argv[1].split(); jobs = []
for v, info in versions.items():
    if v == 'all': continue
    for loader in ('forge' if v == '1.20.1' else 'neoforge', 'fabric'):
        if not only or {v, loader, f'{v}-{loader}'} & set(only): jobs.append(dict(v=v, loader=loader, java=str(info['java'])))
print('m=' + json.dumps(dict(include=jobs)))
