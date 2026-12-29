from inspect_dex import *
names={0x00:'nop',0x01:'move',0x02:'move/from16',0x03:'move/16',0x04:'move-wide',0x05:'move-wide/from16',0x06:'move-wide/16',0x07:'move-object',0x08:'move-object/from16',0x09:'move-object/16',0x0a:'move-result',0x0b:'move-result-wide',0x0c:'move-result-object',0x0d:'move-exception',0x0e:'return-void',0x0f:'return',0x10:'return-wide',0x11:'return-object',0x12:'const/4',0x13:'const/16',0x14:'const',0x15:'const/high16',0x16:'const-wide/16',0x17:'const-wide/32',0x18:'const-wide',0x19:'const-wide/high16',0x1a:'const-string',0x1b:'const-string/jumbo',0x1c:'const-class',0x1d:'monitor-enter',0x1e:'monitor-exit',0x1f:'check-cast',0x20:'instance-of',0x21:'array-length',0x22:'new-instance',0x23:'new-array',0x24:'filled-new-array',0x25:'filled-new-array/range',0x26:'fill-array-data',0x27:'throw',0x28:'goto',0x29:'goto/16',0x2a:'goto/32',0x2b:'packed-switch',0x2c:'sparse-switch'}
for k,seq in [(0x2d,'cmpl-float cmpg-float cmpl-double cmpg-double cmp-long'),(0x32,'if-eq if-ne if-lt if-ge if-gt if-le if-eqz if-nez if-ltz if-gez if-gtz if-lez'),(0x44,'aget aget-wide aget-object aget-boolean aget-byte aget-char aget-short aput aput-wide aput-object aput-boolean aput-byte aput-char aput-short'),(0x52,'iget iget-wide iget-object iget-boolean iget-byte iget-char iget-short iput iput-wide iput-object iput-boolean iput-byte iput-char iput-short'),(0x60,'sget sget-wide sget-object sget-boolean sget-byte sget-char sget-short sput sput-wide sput-object sput-boolean sput-byte sput-char sput-short'),(0x6e,'invoke-virtual invoke-super invoke-direct invoke-static invoke-interface'),(0x74,'invoke-virtual/range invoke-super/range invoke-direct/range invoke-static/range invoke-interface/range'),(0x7b,'neg-int not-int neg-long not-long int-to-long int-to-float int-to-double long-to-int long-to-float long-to-double float-to-int float-to-long float-to-double double-to-int double-to-long double-to-float int-to-byte int-to-char int-to-short'),(0x90,'add-int sub-int mul-int div-int rem-int and-int or-int xor-int shl-int shr-int ushr-int add-long sub-long mul-long div-long rem-long and-long or-long xor-long shl-long shr-long ushr-long add-float sub-float mul-float div-float rem-float add-double sub-double mul-double div-double rem-double')]:
 for i,n in enumerate(seq.split()):names[k+i]=n
for i in range(32):names[0xb0+i]=names[0x90+i]+'/2addr'
for k,n in enumerate('add-int rsub-int mul-int div-int rem-int and-int or-int xor-int'.split()):names[0xd0+k]=n+'/lit16'
for k,n in enumerate('add-int rsub-int mul-int div-int rem-int and-int or-int xor-int shl-int shr-int ushr-int'.split()):names[0xd8+k]=n+'/lit8'
width={}
for x in [0x00,0x01,0x04,0x07,0x0a,0x0b,0x0c,0x0d,0x0e,0x0f,0x10,0x11,0x12,0x1d,0x1e,0x21,0x27,0x28,*range(0x7b,0x90),*range(0xb0,0xd0)]:width[x]=1
for x in [0x02,0x05,0x08,0x13,0x15,0x16,0x19,0x1a,0x1c,0x1f,0x20,0x22,0x23,0x29,*range(0x2d,0x32),*range(0x32,0x3e),*range(0x44,0x6e),*range(0x90,0xb0),*range(0xd0,0xe3),0xfe,0xff]:width[x]=2
for x in [0x03,0x06,0x09,0x14,0x17,0x1b,0x24,0x25,0x26,0x2a,0x2b,0x2c,*range(0x6e,0x73),*range(0x74,0x79),0xfc,0xfd]:width[x]=3
width.update({0x18:5,0xfa:4,0xfb:4})
def signed(v,b):return v-(1<<b) if v&(1<<(b-1)) else v
def instructions(u):
 p=0
 while p<len(u):
  a=u[p];o=a&255
  if a==0x0100:w=4+2*u[p+1]
  elif a==0x0200:w=2+4*u[p+1]
  elif a==0x0300:w=4+(u[p+1]*(u[p+2]+(u[p+3]<<16))+1)//2
  else:w=width[o]
  assert p+w<=len(u)
  yield p,o,u[p:p+w];p+=w
def disasm(d,u):
 for p,o,a in instructions(u):
  x=a[0]>>8;lo=x&15;hi=x>>4;s=''
  if o in (0x6e,0x6f,0x70,0x71,0x72):
   q=a[2];regs=[q&15,q>>4&15,q>>8&15,q>>12,lo][:hi];s=f'{regs} {d.methods[a[1]]}'
  elif 0x74<=o<=0x78:s=f'v{a[2]}..v{a[2]+x-1} {d.methods[a[1]]}'
  elif 0x52<=o<=0x5f:s=f'v{lo},v{hi}, {d.fields[a[1]]}'
  elif 0x60<=o<=0x6d:s=f'v{x}, {d.fields[a[1]]}'
  elif o in (0x1a,0x1b):s=f'v{x}, {d.strings[a[1]+((a[2]<<16) if o==0x1b else 0)]!r}'
  elif o in (0x1c,0x1f,0x22):s=f'v{x}, {d.types[a[1]]}'
  elif o in (0x20,0x23):s=f'v{lo},v{hi}, {d.types[a[1]]}'
  elif o==0x12:s=f'v{lo}, {signed(hi,4)}'
  elif o in (0x13,0x16):s=f'v{x}, {signed(a[1],16)}'
  elif o in (0x14,0x17):s=f'v{x}, {signed(a[1]+(a[2]<<16),32)}'
  elif o==0x28:s=f'{p+signed(x,8):04x}'
  elif o==0x29:s=f'{p+signed(a[1],16):04x}'
  elif 0x32<=o<=0x37:s=f'v{lo},v{hi}, {p+signed(a[1],16):04x}'
  elif 0x38<=o<=0x3d:s=f'v{x}, {p+signed(a[1],16):04x}'
  elif o in (0x01,0x04,0x07,0x21,*range(0x7b,0x90),*range(0xb0,0xd0)):s=f'v{lo},v{hi}'
  elif o in (*range(0x0a,0x0e),0x0f,0x10,0x11,0x27):s=f'v{x}'
  elif o in [*range(0x2d,0x32),*range(0x90,0xb0),*range(0x44,0x52)]:s=f'v{x},v{a[1]&255},v{a[1]>>8}'
  else:s=' '.join(f'{v:04x}' for v in a)
  print(f'{p:04x} {names.get(o,hex(o)):<25} {s}')
if __name__=='__main__':
 d=Dex(zipfile.ZipFile(sys.argv[1]).read('classes.dex'))
 for c in d.classes:
  for i,a,k,g in d.members(c)[1]:
   if k and any(s in d.methods[i] for s in sys.argv[2:]):
    print(d.methods[i],d.code(k)[:5]);disasm(d,d.code(k)[5])
