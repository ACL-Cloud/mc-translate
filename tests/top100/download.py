import json,re,os,urllib.request,urllib.parse,subprocess,hashlib,zipfile
UA={'User-Agent':'mc-research/1.0'}
def get(u,t=120): return urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=t).read()
def J(u): return json.loads(get(u))
bs={x['name']:x['servers'] for x in sorted([x for x in json.load(open('dt.json')) if x['softwareUrl']=='bukkit'],key=lambda x:x['servers'])}
os.makedirs('jars',exist_ok=True); out=[]
def key(n): return re.sub(r'[^a-z0-9]+','-',n.lower()).strip('-')
for l in open('src.txt'):
    n,sv,basis,src=l.rstrip('\n').split('|'); e={'name':n,'key':key(n),'servers':int(sv or bs[n]),'basis':basis or 'bstats','source':src}
    p=f"jars/{e['key']}.jar"; old={x['name']:x for x in json.load(open('list.json'))} if os.path.exists('list.json') else {}
    if os.path.exists(p) and n in old and old[n]['source']==src: out.append(old[n]); continue
    try:
        u=None; ver=''
        if src.startswith('mr:'):
            s=src[3:]; v=J(f'https://api.modrinth.com/v2/project/{s}/version?loaders='+urllib.parse.quote('["paper","spigot","bukkit","folia","purpur"]'))
            good=[x for x in v if x['version_type']=='release' and '26.4.1' in x['game_versions']] or [x for x in v if '26.4.1' in x['game_versions']] or [x for x in v if x['version_type']=='release'] or v
            x=good[0]; ver=x['version_number']; e['mc']=x['game_versions'][-1]; f=next((f for f in x['files'] if f['primary']),x['files'][0]); u=f['url']
        elif src.startswith('gh:'):
            repo,rx=src[3:].split(':'); r=[r for r in J(f'https://api.github.com/repos/{repo}/releases?per_page=8')]
            for x in r:
                a=[a for a in x['assets'] if re.fullmatch(rx,a['name']) and not re.search('sources|javadoc|api',a['name'])]
                if a: u=a[0]['browser_download_url']; ver=x['tag_name']; break
        elif src.startswith('sp:'):
            i=src[3:]; ver=J(f'https://api.spiget.org/v2/resources/{i}/versions/latest').get('name',''); u=f'https://api.spiget.org/v2/resources/{i}/download'
        elif src.startswith('url:'):
            u=src[4:]
            if u.endswith('/'):
                h=get(u).decode(); m=re.findall(r'href="([^"/]+\.jar)"',h); u+=m[0]
        if u:
            b=get(u); 
            if b[:2]!=b'PK': raise Exception('not a jar: '+repr(b[:60]))
            open(p,'wb').write(b); z=zipfile.ZipFile(p); e.update(version=ver,size=len(b),sha256=hashlib.sha256(b).hexdigest(),url=u,yml=[y for y in ('plugin.yml','paper-plugin.yml') if y in z.namelist()])
    except Exception as x: e['error']=str(x)[:150]
    out.append(e); print(e.get('version'),e.get('mc'),e.get('size'),e.get('yml'),e.get('error'),n,sep=' | ',flush=True)
out.sort(key=lambda e:-e['servers'])
for i,e in enumerate(out,1): e['rank']=i
json.dump(out,open('list.json','w'),indent=1)
