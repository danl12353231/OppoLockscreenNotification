"""Rebuild v8 DEX with call and confirmed-lock guards. Preserves original methods and resources."""
import hashlib, zlib, struct, zipfile, sys
from pathlib import Path
from inspect_dex import Dex
from disasm import instructions, signed

def p16(*v):return struct.pack('<'+'H'*len(v),*v)
def p32(*v):return struct.pack('<'+'I'*len(v),*v)
def leb(v):
 assert v>=0
 b=bytearray()
 while v>=128:b.append((v&127)|128);v>>=7
 b.append(v);return bytes(b)
def sleb(v):
 b=bytearray()
 while True:
  x=v&127;v>>=7
  if (v==0 and not x&64) or (v==-1 and x&64):b.append(x);return bytes(b)
  b.append(x|128)
def read_sleb(b,p):
 v=s=0
 while True:
  n=b[p];p+=1;v|=(n&127)<<s;s+=7
  if not n&128:return (v-(1<<s) if n&64 else v),p
def aligned(b):b.extend(b'\0'*(-len(b)%4))
PK='Lapp/lockscreennotificationfix/'
UTIL=PK+'Util;';WORK=PK+'RestoreWorker;';LIST=PK+'LockListener;'
CTX='Landroid/content/Context;'; AUDIO='Landroid/media/AudioManager;';TEL='Landroid/telecom/TelecomManager;'
CALL=UTIL+'->callActive('+CTX+')Z'
GET=CTX+'->getSystemService(Ljava/lang/String;)Ljava/lang/Object;'
MODE=AUDIO+'->getMode()I';INCALL=TEL+'->isInCall()Z'
LOCK=WORK+'->lockEvent(Ljava/lang/String;)V'
START=WORK+'->startRestore(Ljava/lang/String;)V'
EVENT=LIST+'->event(Landroid/content/Intent;)V'
OFF=UTIL+'->screenOff('+CTX+')Z'
CONFIRM=UTIL+'->confirmedLocked('+CTX+')Z'
LOCKED=UTIL+'->locked('+CTX+')Z'
POWER='Landroid/os/PowerManager;'
INTERACTIVE=POWER+'->isInteractive()Z'
BRIDGE=PK+'BridgeTask;'
BRUN=BRIDGE+'->run()V'
BCON=BRIDGE+'-><init>('+WORK+'Ljava/lang/String;)V'
SNOOZE=WORK+'->snoozeOne(Ljava/lang/String;)V'
RETRY='Deferred keyguard check'
EQUALS='Ljava/lang/String;->equals(Ljava/lang/Object;)Z'
POST='Landroid/os/Handler;->postDelayed(Ljava/lang/Runnable;J)Z'
REMOVE='Ljava/util/HashSet;->remove(Ljava/lang/Object;)Z'
HELPERS=[CALL,OFF,CONFIRM]
class Builder:
 def __init__(self,d):
  self.d=d
  newstrings=['audio','telecom',AUDIO,TEL,'getMode','isInCall','callActive','screenOff','confirmedLocked',RETRY]
  self.strings=sorted(set(d.strings+newstrings),key=lambda s:s.encode('utf-16be'))
  self.s={s:i for i,s in enumerate(self.strings)};self.sm=[self.s[s] for s in d.strings]
  self.types=sorted(set(d.types+[AUDIO,TEL]),key=self.s.get)
  self.t={t:i for i,t in enumerate(self.types)};self.tm=[self.t[t] for t in d.types]
  def tl(p):return tuple(self.tm[d.u2(p+4+2*j)] for j in range(d.u4(p))) if p else ()
  self.oldtl=tl
  origpro=[]
  for i in range(d.pron):
   sh,r,ps=struct.unpack_from('<III',d.b,d.proo+12*i)
   origpro.append((self.tm[r],tl(ps),self.sm[sh]))
  self.protos=sorted(origpro);self.pm=[self.protos.index(x) for x in origpro]
  origfields=[]
  for i in range(d.fldn):
   c,t,n=struct.unpack_from('<HHI',d.b,d.fldo+8*i)
   origfields.append((self.tm[c],self.sm[n],self.tm[t]))
  self.fields=sorted(origfields);self.fm=[self.fields.index(x) for x in origfields]
  self.f={f:self.fm[i] for i,f in enumerate(d.fields)}
  origmethods=[]
  for i in range(d.metn):
   c,p,n=struct.unpack_from('<HHI',d.b,d.meto+8*i)
   origmethods.append((self.tm[c],self.sm[n],self.pm[p]))
  newmethods=[(self.t[cl],self.s[n],self.pm[d.protos.index(pr)]) for cl,n,pr in [(UTIL,'callActive','('+CTX+')Z'),(AUDIO,'getMode','()I'),(TEL,'isInCall','()Z'),(UTIL,'screenOff','('+CTX+')Z'),(UTIL,'confirmedLocked','('+CTX+')Z')]]
  self.methods=sorted(origmethods+newmethods)
  self.mm=[self.methods.index(x) for x in origmethods]
  self.m={m:self.mm[i] for i,m in enumerate(d.methods)}
  self.m.update({key:self.methods.index(x) for key,x in zip([CALL,MODE,INCALL,OFF,CONFIRM],newmethods)})
  self.codeoffs={};self.prefixes={}
 def remap(self,units):
  units=list(units)
  for p,o,a in instructions(units):
   if o==0x1a:units[p+1]=self.sm[a[1]]
   elif o==0x1b:
    x=self.sm[a[1]+(a[2]<<16)];units[p+1:p+3]=[x&65535,x>>16]
   elif o in (0x1c,0x1f,0x20,0x22,0x23,0x24,0x25):units[p+1]=self.tm[a[1]]
   elif 0x52<=o<=0x6d:units[p+1]=self.fm[a[1]]
   elif 0x6e<=o<=0x72 or 0x74<=o<=0x78:units[p+1]=self.mm[a[1]]
   else:assert o<0xe3
  return units
 def assembler(self):return Asm(self)
 def prefix(self,m):
  a=self.assembler()
  if m in (LOCK,START):
   w=7 if m==LOCK else 11
   if m==LOCK:
    a.field(0x52,0,w,WORK+'->autoEnabled:I');a.branch(0x38,0,'old')
   a.field(0x54,0,w,WORK+'->shellContext:'+CTX)
   a.invoke(0x71,[0],CALL);a.emit(0x000a);a.branch(0x39,0,'blocked')
   a.field(0x54,0,w,WORK+'->shellContext:'+CTX)
   a.invoke(0x71,[0],OFF);a.emit(0x000a);a.branch(0x38,0,'blocked')
   a.field(0x54,0,w,WORK+'->shellContext:'+CTX)
   a.invoke(0x71,[0],CONFIRM);a.emit(0x000a);a.branch(0x39,0,'old')
   if m==LOCK:
    # On the first screen-off event only, allow the keyguard time to engage.
    a.string(0,RETRY);a.invoke(0x6e,[0,8],EQUALS);a.emit(0x010a);a.branch(0x39,1,'blocked')
    a.field(0x54,1,w,WORK+'->handler:Landroid/os/Handler;');a.branch(0x38,1,'blocked')
    a.emit(0x0222,self.t[BRIDGE]);a.invoke(0x70,[2,w,0],BCON)
    a.emit(0x0316,250);a.invoke(0x6e,[1,2,3,4],POST)
   a.label('blocked');a.emit(0x0012);a.field(0x59,0,w,WORK+'->queuedLock:I');a.emit(0x000e)
  elif m==BRUN:
   # A delayed check must not replay the app screen-off broadcast or mutate screen state.
   a.field(0x54,0,5,BRIDGE+'->operation:Ljava/lang/String;')
   a.string(1,RETRY);a.invoke(0x6e,[1,0],EQUALS);a.emit(0x000a);a.branch(0x38,0,'old')
   a.field(0x54,0,5,BRIDGE+'->worker:'+WORK);a.invoke(0x6e,[0,1],LOCK);a.emit(0x000e)
  elif m==SNOOZE:
   # Do not snooze further notifications if the screen has woken or keyguard has gone.
   # The key was just added to pending; remove it if we skip the snooze.
   a.field(0x54,0,4,WORK+'->shellContext:'+CTX);a.invoke(0x71,[0],OFF);a.emit(0x000a);a.branch(0x38,0,'blocked')
   a.field(0x54,0,4,WORK+'->shellContext:'+CTX);a.invoke(0x71,[0],CONFIRM);a.emit(0x000a);a.branch(0x39,0,'old')
   a.label('blocked');a.field(0x54,0,4,WORK+'->pending:Ljava/util/HashSet;')
   a.branch(0x38,0,'return');a.invoke(0x6e,[0,5],REMOVE)
   a.label('return');a.emit(0x000e)
  elif m==EVENT:
   a.invoke(0x6e,[7],'Landroid/content/Intent;->getAction()Ljava/lang/String;');a.emit(0x000c)
   a.string(1,'android.intent.action.SCREEN_OFF')
   a.invoke(0x6e,[1,0],'Ljava/lang/String;->equals(Ljava/lang/Object;)Z');a.emit(0x000a);a.branch(0x38,0,'old')
   a.invoke(0x71,[6],UTIL+'->enabled('+CTX+')Z');a.emit(0x000a);a.branch(0x38,0,'old')
   a.invoke(0x71,[6],CALL);a.emit(0x000a);a.branch(0x38,0,'old')
   a.emit(0x000e)
  else:return []
  if len(a.u)%2:a.emit(0)
  a.label('old')
  return a.finish()
 def helper(self):
  a=self.assembler()
  a.branch(0x38,3,'false')
  a.label('audio')
  a.string(0,'audio');a.invoke(0x6e,[3,0],GET);a.emit(0x000c)
  a.emit(0x001f,self.t[AUDIO]);a.branch(0x38,0,'telecom')
  a.invoke(0x6e,[0],MODE);a.emit(0x000a);a.branch(0x3d,0,'telecom')
  a.emit(0x1012,0x000f)
  a.label('audioEnd')
  a.label('audioCatch');a.emit(0x000d);a.goto('telecom')
  a.label('telecom')
  a.string(0,'telecom');a.invoke(0x6e,[3,0],GET);a.emit(0x000c)
  a.emit(0x001f,self.t[TEL]);a.branch(0x38,0,'false')
  a.invoke(0x6e,[0],INCALL);a.emit(0x000a,0x000f)
  a.label('telecomEnd')
  a.label('telecomCatch');a.emit(0x000d)
  a.label('false');a.emit(0x0012,0x000f)
  u=a.finish();labels=a.labels
  tries=[(labels['audio'],labels['audioEnd']-labels['audio'],0),(labels['telecom'],labels['telecomEnd']-labels['telecom'],1)]
  handlers=[([],labels['audioCatch']),([],labels['telecomCatch'])]
  return self.encode_code(4,1,2,u,tries,handlers)
 def lock_helper(self,m):
  # Fail closed if the keyguard or display service cannot be queried.
  a=self.assembler()
  a.branch(0x38,3,'false');a.label('try')
  if m==OFF:
   a.string(0,'power');a.invoke(0x6e,[3,0],GET);a.emit(0x000c)
   a.emit(0x001f,self.t[POWER]);a.branch(0x38,0,'false')
   a.invoke(0x6e,[0],INTERACTIVE);a.emit(0x000a);a.branch(0x39,0,'false')
   a.emit(0x1012,0x000f)
  else:
   a.invoke(0x71,[3],LOCKED);a.emit(0x000a,0x000f)
  a.label('end');a.label('catch');a.emit(0x000d)
  a.label('false');a.emit(0x0012,0x000f)
  u=a.finish();l=a.labels
  return self.encode_code(4,1,2,u,[(l['try'],l['end']-l['try'],0)],[([],l['catch'])])
 def encode_code(self,r,i,o,units,tries,handlers):
  b=bytearray(struct.pack('<4H2I',r,i,o,len(tries),0,len(units))+p16(*units))
  if tries:
   if len(units)%2:b.extend(b'\0\0')
   hs=bytearray(leb(len(handlers)));offsets=[]
   for pairs,catchall in handlers:
    offsets.append(len(hs));hs.extend(sleb(-len(pairs) if catchall is not None else len(pairs)))
    for t,addr in pairs:hs.extend(leb(t)+leb(addr))
    if catchall is not None:hs.extend(leb(catchall))
   for addr,count,h in tries:b.extend(struct.pack('<IHH',addr,count,offsets[h]))
   b.extend(hs)
  return bytes(b)
 def original(self,m,off):
  d=self.d;r,i,o,t,dbg,u=d.code(off);assert dbg==0
  prefix=self.prefix(m);self.prefixes[m]=len(prefix);delta=len(prefix)
  tries=[];handlers=[]
  if t:
   p=off+16+2*len(u)+(2 if len(u)%2 else 0);hp=p+t*8
   n,q=d.leb(hp);ids={}
   for j in range(n):
    ids[q-hp]=j;ncatch,q=read_sleb(d.b,q);pairs=[]
    for _ in range(abs(ncatch)):
     ty,q=d.leb(q);addr,q=d.leb(q);pairs.append((self.tm[ty],addr+delta))
    ca=None
    if ncatch<=0:ca,q=d.leb(q);ca+=delta
    handlers.append((pairs,ca))
   for j in range(t):
    addr,count,h=struct.unpack_from('<IHH',d.b,p+j*8);tries.append((addr+delta,count,ids[h]))
  return self.encode_code(r,i,max(o,4) if m==LOCK else o,prefix+self.remap(u),tries,handlers)
 def build(self):
  d=self.d
  ss=[len(self.strings),len(self.types),len(self.protos),len(self.fields),len(self.methods),d.clsn]
  widths=[4,4,12,8,8,32];offsets=[];p=112
  for n,w in zip(ss,widths):offsets.append(p);p+=n*w
  b=bytearray(p);aligned(b);dataoff=len(b)
  maps=[(0,1,0)]+[(i+1,n,p) for i,(n,p) in enumerate(zip(ss,offsets))]
  tlist=set(q for _,q,_ in self.protos if q)
  tlist.update(self.oldtl(c[3]) for c in d.classes.values() if c[3])
  tlo={():0}
  maps.append((0x1001,len(tlist),len(b)))
  for q in sorted(tlist):
   aligned(b);tlo[q]=len(b);b.extend(p32(len(q))+p16(*q))
  maps.append((0x2002,len(self.strings),len(b)));sos=[]
  oldstr={s:i for i,s in enumerate(d.strings)}
  for s in self.strings:
   sos.append(len(b))
   if s in oldstr:
    off=d.u4(d.stro+4*oldstr[s]);_,st=d.leb(off);end=d.b.index(b'\0',st)+1;b.extend(d.b[off:end])
   else:b.extend(leb(len(s.encode('utf-16le'))//2)+s.encode('utf8')+b'\0')
  aligned(b); maps.append((0x2001,len(HELPERS)+sum(bool(k) for c in d.classes for _,_,k,_ in d.members(c)[1]),len(b)))
  for c in d.classes:
   for idx,acc,k,group in d.members(c)[1]:
    if not k:continue
    aligned(b);self.codeoffs[self.mm[idx]]=len(b);b.extend(self.original(d.methods[idx],k))
  for m in HELPERS:
   aligned(b);self.codeoffs[self.m[m]]=len(b);b.extend(self.helper() if m==CALL else self.lock_helper(m))
  maps.append((0x2000,d.clsn,len(b)));classdata={}
  for c in sorted(d.classes,key=self.t.get):
   assert d.classes[c][6]
   fields,methods=d.members(c)
   groups=[[(self.fm[i],acc,0) for i,acc,g in fields if g==group] for group in range(2)]
   groups += [[(self.mm[i],acc,self.codeoffs.get(self.mm[i],0)) for i,acc,k,g in methods if g==group] for group in (2,3)]
   if c==UTIL:groups[2].extend((self.m[m],0x9,self.codeoffs[self.m[m]]) for m in HELPERS)
   classdata[c]=len(b);b.extend(b''.join(leb(len(g)) for g in groups))
   for j,g in enumerate(groups):
    last=0
    for i,acc,off in sorted(g):
     b.extend(leb(i-last)+leb(acc));last=i
     if j>=2:b.extend(leb(off))
  aligned(b);mapoff=len(b);maps.append((0x1000,1,mapoff));b.extend(p32(len(maps)))
  for t,n,o in sorted(maps,key=lambda x:x[2]):b.extend(struct.pack('<HHII',t,0,n,o))
  strings,types,protos,fields,methods,classes=offsets
  b[strings:types]=p32(*sos)
  b[types:protos]=p32(*(self.s[t] for t in self.types))
  b[protos:fields]=b''.join(p32(sh,ret,tlo[q]) for ret,q,sh in self.protos)
  b[fields:methods]=b''.join(struct.pack('<HHI',c,t,n) for c,n,t in self.fields)
  b[methods:classes]=b''.join(struct.pack('<HHI',c,pro,n) for c,n,pro in self.methods)
  defs=[]
  for c in sorted(d.classes,key=self.t.get):
   old=d.classes[c];assert old[5]==old[7]==0
   defs.append(p32(self.tm[old[0]],old[1],self.tm[old[2]] if old[2]!=0xffffffff else old[2],tlo[self.oldtl(old[3])],self.sm[old[4]] if old[4]!=0xffffffff else old[4],0,classdata[c],0))
  b[classes:classes+32*d.clsn]=b''.join(defs)
  b[:8]=d.b[:8]
  b[32:112]=p32(len(b),112,0x12345678,0,0,mapoff,*[x for ns,off in zip(ss,offsets) for x in (ns,off)],len(b)-dataoff,dataoff)
  b[12:32]=hashlib.sha1(b[32:]).digest();b[8:12]=p32(zlib.adler32(b[12:])&0xffffffff)
  return bytes(b)
class Asm:
 def __init__(self,b): self.b=b;self.u=[];self.labels={};self.fixes=[]
 def emit(self,*u):self.u.extend(u)
 def field(self,op,a,b,s):self.emit(op|(a<<8)|(b<<12),self.b.f[s])
 def string(self,r,s):self.emit(0x1a|(r<<8),self.b.s[s])
 def invoke(self,op,r,s):
  regs=r+[0]*(5-len(r));self.emit(op|len(r)<<12|regs[4]<<8,self.b.m[s],sum(regs[j]<<(4*j) for j in range(4)))
 def label(self,name):self.labels[name]=len(self.u)
 def branch(self,op,r,label):self.fixes.append((len(self.u),label));self.emit(op|(r<<8),0)
 def goto(self,label):self.fixes.append((len(self.u),label));self.emit(0x29,0)
 def finish(self):
  for p,l in self.fixes:
   v=self.labels[l]-p;assert v!=0 and -32768<=v<=32767;self.u[p+1]=v&65535
  return self.u

def manifest(b):
 b=bytearray(b);p=8;strings=[]
 while p<len(b):
  t,h,n=struct.unpack_from('<HHI',b,p)
  if t==1:
   count,styles,flags,start,sty=struct.unpack_from('<5I',b,p+8);assert not flags&256 and styles==0 and sty==0
   offsets=[struct.unpack_from('<I',b,p+h+i*4)[0] for i in range(count)]
   dat=bytearray();new_offsets=[]
   for off in offsets:
    o=p+start+off;ln=struct.unpack_from('<H',b,o)[0]
    txt=b[o+2:o+2+2*ln].decode('utf-16le');strings.append(txt)
    if txt=='8.0':txt='10.0'
    enc=txt.encode('utf-16le');new_offsets.append(len(dat));dat.extend(p16(len(enc)//2)+enc+b'\0\0')
   aligned(dat)
   chunk=bytearray(b[p:p+start]);chunk.extend(dat);struct.pack_into('<I',chunk,4,len(chunk))
   for i,off in enumerate(new_offsets):struct.pack_into('<I',chunk,h+i*4,off)
   b[p:p+n]=chunk;n=len(chunk);struct.pack_into('<I',b,4,len(b))
  elif t==0x102:
   _,nm,astart,asize,acount=struct.unpack_from('<IIHHH',b,p+16)
   if strings[nm]=='manifest':
    for j in range(acount):
     off=p+16+astart+j*asize;ns,an,raw,ts,res0,typ,val=struct.unpack_from('<IIIHBBI',b,off)
     if strings[an]=='versionCode':assert val==8;struct.pack_into('<I',b,off+16,10)
  p+=n
 return bytes(b)

if __name__=='__main__':
 inp,out=sys.argv[1:3];z=zipfile.ZipFile(inp)
 builder=Builder(Dex(z.read('classes.dex')));dex=builder.build()
 with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED) as z2:
  z2.writestr('AndroidManifest.xml',manifest(z.read('AndroidManifest.xml')))
  z2.writestr('classes.dex',dex)
 print('Patched', {k:v for k,v in builder.prefixes.items() if v},'DEX bytes',len(dex))
