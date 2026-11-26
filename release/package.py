"""Package only verified committed source; never install or publish."""
from pathlib import Path
import sys,subprocess,json,hashlib,zipfile,shutil,datetime
ROOT=Path(__file__).resolve().parents[1];sys.path.insert(0,str(ROOT/'tools'))
from make_example_pack import create
TARGETS=['1.20.1','1.21.1','26.1.2','26.2']
def git(*args):return subprocess.check_output(['git',*args],cwd=ROOT,text=True).strip()
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def classes(t):return {p.relative_to(ROOT/'build'/t/'classes/java/main').as_posix():sha(p) for p in (ROOT/'build'/t/'classes/java/main').rglob('*.class')}
assert not git('status','--porcelain'), 'Commit source/evidence before packaging'
revision=git('rev-parse','HEAD');dist=ROOT/'dist';dist.mkdir(exist_ok=True)
manifest={'mod':'Complicated Trees','version':'0.1.0','source_commit':revision,'created_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'installed':False,'published':False,'runtime':'Dedicated development servers plus connected development clients; production jars inspected, not separately launched in Prism','targets':[]}
manifest['source_repository']=ROOT.as_posix()
manifest['source_branch']=git('branch','--show-current')
for t in TARGETS:
 reports={}
 for phase in ['server','disk','client','client-server']:
  path=ROOT/'evidence'/f'{phase}-{t}.json';o=json.loads(path.read_text())
  if phase in ['server','disk']:assert o['passed'] and not o['failed'],(t,phase,o)
  else:assert o['checks'] and all(o['checks'].values()),(t,phase,o)
  reports[phase]=o
 expected=reports['server']['java_classes_sha256']
 assert expected==reports['disk']['java_classes_sha256'],f'{t}: server/restart code differed'
 log=ROOT/f'logs-package-{t}.log'
 with log.open('w') as f:subprocess.run([sys.executable,'-B','tools/build.py',t,'build'],cwd=ROOT,stdout=f,stderr=subprocess.STDOUT,check=True)
 assert classes(t)==expected,f'{t}: production compilation differs from tested main code'
 jars=list((ROOT/'build'/t/'libs').glob('*.jar'));jars=[p for p in jars if not p.name.endswith(('-sources.jar','-javadoc.jar'))];assert len(jars)==1,jars
 jar=jars[0]
 with zipfile.ZipFile(jar) as z:
  names=z.namelist();assert not any('/validation/' in n or 'QuietGuard' in n or n.startswith('org/objectweb/asm') for n in names)
  assert ('Source-Revision: '+revision).encode() in z.read('META-INF/MANIFEST.MF')
  for name in names:
   if name.endswith('.json'):json.loads(z.read(name))
   if name.endswith('.class'):assert int.from_bytes(z.read(name)[6:8],'big')==({'1.20.1':61,'1.21.1':65}.get(t,69)),name
  for name,digest in expected.items():
   assert name in names
   if t!='1.20.1':assert hashlib.sha256(z.read(name)).hexdigest()==digest,name
  if t=='1.20.1':assert json.loads(z.read('complicated_trees.refmap.json'))['mappings'],'Missing Forge refmap'
  assert sum(n.startswith('data/complicated_trees/complicated_trees/species/') and n.endswith('.json') for n in names)==4
  assert sum(n.startswith('data/complicated_trees/complicated_trees/breeding/') and n.endswith('.json') for n in names)==2
 destination=dist/t/jar.name;destination.parent.mkdir(exist_ok=True)
 if destination.exists():assert sha(destination)==sha(jar),'Refusing to replace a different release jar'
 else:shutil.copy2(jar,destination)
 example=create(t,dist/t/f'complicated-trees-example-orchard-{t}.zip')
 manifest['targets'].append({'minecraft':t,'loader':json.loads((ROOT/'docs/dependencies.json').read_text())['loaders'][t],'source_commit':revision,'artifact':str(destination.relative_to(dist)).replace('\\','/'),'sha256':sha(destination),'example_pack':str(example.relative_to(dist)).replace('\\','/'),'example_sha256':sha(example),'build_command':f'python -B tools/build.py {t} build','build':'passed','packaging':'passed','server_assertions':len(reports['server']['passed']),'disk_assertions':len(reports['disk']['passed']),'client_checks':len(reports['client']['checks']),'client_server_checks':len(reports['client-server']['checks']),'installed':False})
(dist/'release-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n');(ROOT/'evidence/release-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
lines=[]
for item in manifest['targets']:
 for key,h in [('artifact','sha256'),('example_pack','example_sha256')]:lines.append(item[h]+'  '+item[key])
(dist/'SHA256SUMS.txt').write_text('\n'.join(lines)+'\n')
(dist/'README.md').write_text('# Complicated Trees 0.1.0\n\nChoose the JAR matching your Minecraft version and loader, alongside the matching Complicated Bees dependency.\n\nSee [playing and dependency instructions](../README.md), [datapack authoring](../docs/datapacks.md), and [verification limits](../docs/implementation-status.md). Optional orchard example ZIPs go in a world\'s datapacks folder.\n\nThe release manifest records source commit, artifact SHA-256 and build/test status. The checksums file covers all JARs and example ZIPs.\n')
print(json.dumps({'source_commit':revision,'targets':[{'minecraft':o['minecraft'],'sha256':o['sha256']} for o in manifest['targets']]},indent=2))
