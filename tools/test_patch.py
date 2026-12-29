"""Structural and targeted bytecode checks. Not an Android runtime test."""
import sys,struct,hashlib,zlib,zipfile
from pathlib import Path
from patch import *
from sign import verify
def load(path):
 with zipfile.ZipFile(path) as z:return Dex(z.read('classes.dex')),z.read('AndroidManifest.xml')
def code_map(d):return {d.methods[i]:k for c in d.classes for i,a,k,g in d.members(c)[1] if k}
def handlers(d,off):
 r,i,o,t,dbg,u=d.code(off)
 if not t:return []
 p=off+16+2*len(u)+(2 if len(u)%2 else 0);hp=p+t*8
 n,q=d.leb(hp);hd={}
 for _ in range(n):
  ho=q-hp;num,q=read_sleb(d.b,q);pairs=[]
  for _ in range(abs(num)):
   ty,q=d.leb(q);a,q=d.leb(q);pairs.append((d.types[ty],a))
  ca=None
  if num<=0:ca,q=d.leb(q)
  hd[ho]=(pairs,ca)
 out=[]
 for j in range(t):
  a,n,h=struct.unpack_from('<IHH',d.b,p+8*j);out.append((a,n,*hd[h]))
 return out
def symbolic(d,u):
 result=[]
 for p,o,a in instructions(u):
  a=list(a)
  if o==0x1a:a[1]=d.strings[a[1]]
  elif o==0x1b:a[1:]=[d.strings[a[1]+(a[2]<<16)]]
  elif o in (0x1c,0x1f,0x20,0x22,0x23,0x24,0x25):a[1]=d.types[a[1]]
  elif 0x52<=o<=0x6d:a[1]=d.fields[a[1]]
  elif 0x6e<=o<=0x72 or 0x74<=o<=0x78:a[1]=d.methods[a[1]]
  result.append(a)
 return result
def shift_handlers(src,delta):
 return [(a+delta,n,[(t,p+delta) for t,p in pairs],ca+delta if ca is not None else None) for a,n,pairs,ca in src]
def check_branches(d,off):
 u=d.code(off)[5];starts={p for p,o,a in instructions(u)}
 for p,o,a in instructions(u):
  if o==0x28:target=p+signed(a[0]>>8,8)
  elif o==0x29 or 0x32<=o<=0x3d:target=p+signed(a[1],16)
  elif o in (0x2a,0x2b,0x2c,0x26):target=p+signed(a[1]+(a[2]<<16),32)
  else:continue
  assert target in starts,(p,o,target)
  if o in (0x2b,0x2c,0x26):assert target%2==0

def vm(d,cm,m,regs,mode=0,telecom=False,enabled=True,limit=None,interactive=False,locked=True):
 """Interpret actual patched guard instructions with mocked platform calls."""
 off=cm[m];r,i,o,t,dbg,u=d.code(off);pc=0;result=None;trace=[]
 starts={p:(op,a) for p,op,a in instructions(u)}
 while pc!=limit:
  op,a=starts[pc];nextpc=pc+len(a);x=a[0]>>8;lo=x&15;hi=x>>4
  try:
   if op==0x00:pass
   elif op==0x12:regs[lo]=signed(hi,4)
   elif op==0x1a:regs[x]=d.strings[a[1]]
   elif op==0x16:regs[x]=signed(a[1],16);regs[x+1]=0
   elif op==0x22:regs[x]={}
   elif op in (0x52,0x54):regs[lo]=regs[hi][d.fields[a[1]].split('->')[1].split(':')[0]]
   elif op==0x59:regs[hi][d.fields[a[1]].split('->')[1].split(':')[0]]=regs[lo]
   elif op==0x1f:pass
   elif op in (0x6e,0x70,0x71):
    q=a[2];rr=[q&15,q>>4&15,q>>8&15,q>>12,lo][:hi];args=[regs[v] for v in rr];name=d.methods[a[1]];trace.append(name)
    if name in HELPERS:result=vm(d,cm,name,[None,None,None,args[0]],mode,telecom,enabled,interactive=interactive,locked=locked)[0]
    elif name==INTERACTIVE:
     if isinstance(interactive,Exception):raise interactive
     result=interactive
    elif name==LOCKED:
     if isinstance(locked,Exception):raise locked
     result=locked
    elif name==BCON:args[0].update(worker=args[1],operation=args[2])
    elif name==POST:
     assert args[2]==250 and args[3]==0
     args[0].append(args[1]);result=True
    elif name==REMOVE:
     result=args[1] in args[0];args[0].discard(args[1])
    elif name==LOCK:
     rr=[None]*9;rr[7],rr[8]=args
     result=vm(d,cm,LOCK,rr,mode,telecom,enabled,limit=sizes[LOCK],interactive=interactive,locked=locked)
     trace.append(result[0])
    elif name==GET:result=args[1] if args[0] is not None else None
    elif name==MODE:
     if isinstance(mode,Exception):raise mode
     result=mode
    elif name==INCALL:
     if isinstance(telecom,Exception):raise telecom
     result=telecom
    elif name.endswith('->getAction()Ljava/lang/String;'):result=args[0]
    elif name.endswith('->equals(Ljava/lang/Object;)Z'):result=args[0]==args[1]
    elif name==UTIL+'->enabled('+CTX+')Z':result=enabled
    else:raise AssertionError(name)
   elif op in (0xa,0xc):regs[x]=result
   elif op==0xd:regs[x]=None
   elif op==0x38:
    if regs[x] is None or isinstance(regs[x],(bool,int)) and regs[x]==0:nextpc=pc+signed(a[1],16)
   elif op==0x39:
    if not (regs[x] is None or isinstance(regs[x],(bool,int)) and regs[x]==0):nextpc=pc+signed(a[1],16)
   elif op==0x3d:
    if regs[x]<=0:nextpc=pc+signed(a[1],16)
   elif op==0x29:nextpc=pc+signed(a[1],16)
   elif op==0xe:return 'blocked',trace
   elif op==0xf:return regs[x],trace
   else:raise AssertionError((pc,op))
  except RuntimeError:
   catch=next((c for p,n,_,c in handlers(d,off) if p<=pc<p+n),None)
   if catch is None:raise
   nextpc=catch
  pc=nextpc
 return 'passed',trace

old,om=load(sys.argv[1]);new,nm=load(sys.argv[2]);oc=code_map(old);nc=code_map(new)
assert set(nc)==set(oc)|set(HELPERS)
sizes={LOCK:54,START:28,EVENT:26,BRUN:16,SNOOZE:24}
for m,k in oc.items():
 oldcode=old.code(k);newcode=new.code(nc[m]);delta=sizes.get(m,0)
 assert oldcode[:2]==newcode[:2] and oldcode[3:5]==newcode[3:5]
 assert newcode[2]==(4 if m==LOCK else oldcode[2])
 assert symbolic(old,oldcode[5])==symbolic(new,newcode[5][delta:]),m
 assert shift_handlers(handlers(old,k),delta)==handlers(new,nc[m]),m
 check_branches(new,nc[m])
for m in HELPERS:check_branches(new,nc[m])
assert new.b[12:32]==hashlib.sha1(new.b[32:]).digest()
assert new.u4(8)==zlib.adler32(new.b[12:])&0xffffffff
assert new.u4(32)==len(new.b)
assert '10.0'.encode('utf-16le') in nm
for mode,telecom,want in [(0,False,False),(0,True,True),(1,False,True),(2,False,True),(3,False,True),(4,False,True),(0,RuntimeError(),False),(RuntimeError(),True,True),(RuntimeError(),RuntimeError(),False)]:
 r,_=vm(new,nc,CALL,[None,None,None,'context'],mode,telecom)
 assert bool(r)==want,(mode,telecom,r)
 for name,w,nreg in [(LOCK,7,9),(START,11,13)]:
  regs=[None]*nreg;worker={'autoEnabled':1,'shellContext':'context','queuedLock':1,'handler':[]};regs[w]=worker;regs[-1]='App screen-off event'
  r,_=vm(new,nc,name,regs,mode,telecom,limit=sizes[name])
  assert r==('blocked' if want else 'passed')
  if want:assert worker['queuedLock']==0
 for action in ['android.intent.action.SCREEN_OFF','android.intent.action.SCREEN_ON','android.intent.action.USER_PRESENT']:
  regs=[None]*8;regs[6]='context';regs[7]=action
  r,_=vm(new,nc,EVENT,regs,mode,telecom,limit=sizes[EVENT])
  assert r==('blocked' if want and action.endswith('SCREEN_OFF') else 'passed')
# No new snooze on home, a waking display, or an unknown lock state.
states=[(False,True,True),(True,False,False),(True,True,False),(False,False,False),(False,RuntimeError(),False),(RuntimeError(),True,False)]
for interactive,locked,want in states:
 for name,w,nreg in [(LOCK,7,9),(START,11,13),(SNOOZE,4,6)]:
  regs=[None]*nreg;worker={'autoEnabled':1,'shellContext':'context','queuedLock':1,'handler':[],'pending':{'notification'}};regs[w]=worker
  regs[-1]='notification' if name==SNOOZE else 'App screen-off event'
  r,trace=vm(new,nc,name,regs,limit=sizes[name],interactive=interactive,locked=locked)
  assert r==('passed' if want else 'blocked'),(name,interactive,locked,r)
  if name==SNOOZE:assert ('notification' in worker['pending'])==want
  if name==LOCK:
   assert len(worker['handler'])==(1 if interactive is False and not want else 0)
   if worker['handler']:
    task=worker['handler'].pop();assert task['operation']==RETRY
    for later_i,later_l,later_want in [(False,True,True),(True,False,False),(False,False,False)]:
     r,trace=vm(new,nc,BRUN,[None]*5+[task],limit=sizes[BRUN],interactive=later_i,locked=later_l)
     assert r=='blocked' and trace[-1]==('passed' if later_want else 'blocked')
     assert not worker['handler'],'Retry must never reschedule itself'
# Old bridge tasks must still use the original dispatch.
r,_=vm(new,nc,BRUN,[None]*5+[{'operation':'screen_on'}],limit=sizes[BRUN])
assert r=='passed'
print(f'All {len(oc)} original method bodies preserved; 5 guarded paths; 9 call states and 6 display/keyguard cases, deferred retry and interrupted snooze checks passed.')
verify(Path(sys.argv[2]).read_bytes())
