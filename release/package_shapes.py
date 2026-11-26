"""Preserve the previous release; package an explicitly limited shape review build."""
from pathlib import Path
import subprocess,sys,json,hashlib,zipfile,shutil,datetime
ROOT=Path(__file__).resolve().parents[1]
VERSION='0.2.0-shapes.3';TARGETS=['1.20.1','1.21.1','26.1.2','26.2']
def git(*args):return subprocess.check_output(['git',*args],cwd=ROOT,text=True).strip()
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def copy(source,dest):
 dest.parent.mkdir(parents=True,exist_ok=True)
 if dest.exists():assert sha(dest)==sha(source),f'Refusing to overwrite a different review artifact: {dest}'
 else:shutil.copy2(source,dest)
assert not git('status','--porcelain'),'Commit completed source/evidence first'
revision=git('rev-parse','HEAD');dest=ROOT/'dist'/f'shape-preview-{VERSION}'
manifest={'mod':'Complicated Trees','mod_id':'complicated_trees','version':VERSION,'source_commit':revision,'source_repository':ROOT.as_posix(),'source_branch':git('branch','--show-current'),'created_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'stage':'Generator shape review; textures pending user approval','installed':False,'published':False,'limitations':['Temporary vanilla materials, no custom textures','Fantasy fruit/thermal/light/animation/product behaviors not implemented','Fantasy wild spawning and breeding progression pending','Ulun uses a supported planted variant, not underside terrain attachment','Production jars inspected and matched to tested development code; no Prism launch'],'targets':[],'previews':[]}
planner=json.loads((ROOT/'evidence/shape-planner.json').read_text());assert planner['passed'];manifest['planner_checks']=planner
for t in TARGETS:
 report=json.loads((ROOT/'evidence'/f'shapes-server-{t}.json').read_text());assert report['checks'] and all(report['checks'].values()) and report['gradle_exit']==0
 log=ROOT/f'logs-shape-package-{t}.log'
 with log.open('w') as f:subprocess.run([sys.executable,'-B','tools/build.py',t,'build'],cwd=ROOT,stdout=f,stderr=subprocess.STDOUT,check=True)
 actual={p.relative_to(ROOT/'build'/t/'classes/java/main').as_posix():sha(p) for p in (ROOT/'build'/t/'classes/java/main').rglob('*.class')}
 assert actual==report['java_classes_sha256'],f'{t}: compilation differs from runtime evidence'
 name=f'complicated-trees-{"forge" if t=="1.20.1" else "neoforge"}-{VERSION}+{t}.jar';jar=ROOT/'build'/t/'libs'/name
 with zipfile.ZipFile(jar) as z:
  names=z.namelist();assert not any('/validation/' in n or 'QuietGuard' in n or n.startswith('org/objectweb/asm') for n in names)
  assert ('Source-Revision: '+revision).encode() in z.read('META-INF/MANIFEST.MF')
  species=[n for n in names if n.startswith('data/complicated_trees/complicated_trees/species/') and n.endswith('.json')];assert len(species)==36
  assert sum(json.loads(z.read(n))['growth']['type']=='complicated_trees:fantastical' for n in species)==32
  for n in names:
   if n.endswith('.json'):json.loads(z.read(n))
   if n.endswith('.class'):assert int.from_bytes(z.read(n)[6:8],'big')=={'1.20.1':61,'1.21.1':65,'26.1.2':69,'26.2':69}[t]
  for n,digest in actual.items():
   assert n in names
   if t!='1.20.1':assert hashlib.sha256(z.read(n)).hexdigest()==digest
  if t=='1.20.1':assert json.loads(z.read('complicated_trees.refmap.json'))['mappings']
 copy(jar,dest/t/name)
 manifest['targets'].append({'minecraft':t,'loader':json.loads((ROOT/'docs/dependencies.json').read_text())['loaders'][t],'source_commit':revision,'artifact':f'{t}/{name}','sha256':sha(jar),'build_command':f'python -B tools/build.py {t} build','build':'passed','packaging':'passed','shape_server_checks':len(report['checks']),'installed':False})
extra={}
for phase in ['server','disk','client','client-server']:
 report=json.loads((ROOT/'evidence'/f'{phase}-26.1.2.json').read_text());passed=bool(report.get('passed')) and not report.get('failed') if phase in ['server','disk'] else bool(report.get('checks')) and all(report['checks'].values());assert passed
 extra[phase]={'count':len(report['passed'] if phase in ['server','disk'] else report['checks']),'evidence_sha256':sha(ROOT/'evidence'/f'{phase}-26.1.2.json'),'evidence_scope':'Fresh regression, restart or connected-client check of this source revision','source_commit':revision}
manifest['additional_26_1_2_checks']=extra
manifest['client_quiet_guard']='hidden, unfocused, master volume zero verified'
previews=json.loads((ROOT/'evidence/shape-preview-manifest.json').read_text())
for o in previews['sheets']:
 source=Path(o['path']);assert sha(source)==o['sha256'];relative='previews/'+source.name;copy(source,dest/relative);manifest['previews'].append({'artifact':relative,'sha256':sha(source),'species':o['species']})
for source in [ROOT/'runs/26.1.2/client/screenshots/fantasy-26.1.2.png']:
 relative='previews/'+source.name;copy(source,dest/relative);manifest['previews'].append({'artifact':relative,'sha256':sha(source),'type':'Actual connected 26.1.2 client screenshot; temporary vanilla materials'})
dest.mkdir(parents=True,exist_ok=True)
(dest/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n');(ROOT/'evidence/shape-build-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
(dest/'SHA256SUMS.txt').write_text('\n'.join(o['sha256']+'  '+o['artifact'] for o in manifest['targets']+manifest['previews'])+'\n')
(dest/'README.txt').write_text('Complicated Trees '+VERSION+' — generator shape review\nAll 32 forms with seeded variants. Textures and fantasy behaviors are unfinished.\nSee manifest.json for source commit, target, hashes and exact verification limits.\nInstall only the JAR matching Minecraft/loader with its matching Complicated Bees dependency.\nThis build has not been installed into Prism or published.\n')
print(json.dumps({'source_commit':revision,'destination':str(dest),'targets':[{'minecraft':o['minecraft'],'sha256':o['sha256']} for o in manifest['targets']]},indent=2))
