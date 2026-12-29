import zipfile,struct,re,sys
from functools import cached_property
class Dex:
 def __init__(self,b):
  self.b=b;self.strn,self.stro,self.typen,self.typeo,self.pron,self.proo,self.fldn,self.fldo,self.metn,self.meto,self.clsn,self.clso=struct.unpack_from('<12I',b,56)
 def u4(self,p):return struct.unpack_from('<I',self.b,p)[0]
 def u2(self,p):return struct.unpack_from('<H',self.b,p)[0]
 def leb(self,p):
  v=s=0
  while True:
   n=self.b[p];p+=1;v|=(n&127)<<s
   if not n&128:return v,p
   s+=7
 @cached_property
 def strings(self):
  out=[]
  for i in range(self.strn):
   _,p=self.leb(self.u4(self.stro+4*i));q=self.b.index(b'\0',p);out.append(self.b[p:q].decode('utf8',errors='replace'))
  return out
 @cached_property
 def types(self):return [self.strings[self.u4(self.typeo+4*i)] for i in range(self.typen)]
 @cached_property
 def protos(self):
  out=[]
  for i in range(self.pron):
   _,ret,ps=struct.unpack_from('<III',self.b,self.proo+12*i)
   out.append('('+''.join(self.types[self.u2(ps+4+2*j)] for j in range(self.u4(ps)))+')'+self.types[ret] if ps else '()'+self.types[ret])
  return out
 @cached_property
 def methods(self):
  out=[]
  for i in range(self.metn):
   cls,pro,n=struct.unpack_from('<HHI',self.b,self.meto+8*i);out.append(self.types[cls]+'->'+self.strings[n]+self.protos[pro])
  return out
 @cached_property
 def fields(self):
  out=[]
  for i in range(self.fldn):
   cls,t,n=struct.unpack_from('<HHI',self.b,self.fldo+8*i);out.append(self.types[cls]+'->'+self.strings[n]+':'+self.types[t])
  return out
 @cached_property
 def classes(self):
  return {self.types[self.u4(self.clso+i*32)]:struct.unpack_from('<8I',self.b,self.clso+i*32) for i in range(self.clsn)}
 def members(self,c):
  p=self.classes[c][6];fields=[];methods=[]
  if not p:return fields,methods
  counts=[]
  for _ in range(4):v,p=self.leb(p);counts.append(v)
  for group,n in enumerate(counts):
   idx=0
   for j in range(n):
    v,p=self.leb(p);idx+=v;a,p=self.leb(p)
    if group>=2:
     k,p=self.leb(p);methods.append((idx,a,k,group))
    else:fields.append((idx,a,group))
  return fields,methods
 def code(self,p):
  r,i,o,t,d,n=struct.unpack_from('<4H2I',self.b,p);return r,i,o,t,d,list(struct.unpack_from('<'+'H'*n,self.b,p+16))
if __name__=='__main__':
 d=Dex(zipfile.ZipFile(sys.argv[1]).read('classes.dex'))
 print('header',d.strn,d.typen,d.pron,d.fldn,d.metn,d.clsn)
 for c in d.classes:
  print(c)
  for idx,a,group in d.members(c)[0]:print(' F',d.fields[idx])
  for idx,a,k,g in d.members(c)[1]:print(' M',hex(k),d.methods[idx],d.code(k)[:5] if k else '')
 print('audio/telecom refs:')
 for i,m in enumerate(d.methods):
  if re.search(r'AudioManager|Telecom|Telephony|getSystemService|isInCall|isKeyguard|isInteractive|isDeviceLocked|isScreenOn',m):print(i,m)
 print('map:')
 mo=d.u4(52)
 for i in range(d.u4(mo)):
  print(struct.unpack_from('<HHII',d.b,mo+4+i*12))
