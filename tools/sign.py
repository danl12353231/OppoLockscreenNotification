"""APK Signature Scheme v2, RSA PKCS#1 v1.5 SHA-256. Preserve the key for updates."""
import sys, struct, hashlib, datetime
from pathlib import Path
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa,padding
from cryptography.x509.oid import NameOID
def u32(n):return struct.pack('<I',n)
def u64(n):return struct.pack('<Q',n)
def lp(b):return u32(len(b))+b
def readlp(b,p=0):
 n=struct.unpack_from('<I',b,p)[0];p+=4;assert p+n<=len(b);return b[p:p+n],p+n
def eocd(b):
 e=b.rfind(b'PK\x05\x06');assert e>=0 and e+22+struct.unpack_from('<H',b,e+20)[0]==len(b);return e,struct.unpack_from('<I',b,e+16)[0]
def digest(parts):
 ds=[]
 for part in parts:
  for off in range(0,len(part),1048576):
   chunk=part[off:off+1048576];ds.append(hashlib.sha256(b'\xa5'+u32(len(chunk))+chunk).digest())
 return hashlib.sha256(b'\x5a'+u32(len(ds))+b''.join(ds)).digest()
ALG=0x103
def keypair(keyfile):
 certfile=keyfile.with_suffix('.crt')
 if keyfile.exists():
  return serialization.load_pem_private_key(keyfile.read_bytes(),None),x509.load_pem_x509_certificate(certfile.read_bytes())
 key=rsa.generate_private_key(public_exponent=65537,key_size=2048)
 now=datetime.datetime.now(datetime.timezone.utc)
 name=x509.Name([x509.NameAttribute(NameOID.COMMON_NAME,'LockScreenNotificationFix')])
 cert=x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key()).serial_number(x509.random_serial_number()).not_valid_before(now-datetime.timedelta(days=2)).not_valid_after(now+datetime.timedelta(days=10000)).sign(key,hashes.SHA256())
 keyfile.write_bytes(key.private_bytes(serialization.Encoding.PEM,serialization.PrivateFormat.PKCS8,serialization.NoEncryption()));keyfile.chmod(0o600)
 certfile.write_bytes(cert.public_bytes(serialization.Encoding.PEM))
 return key,cert
def sign(b,key,cert):
 e,c=eocd(b);d=digest([b[:c],b[c:e],b[e:]])
 certder=cert.public_bytes(serialization.Encoding.DER)
 pub=key.public_key().public_bytes(serialization.Encoding.DER,serialization.PublicFormat.SubjectPublicKeyInfo)
 sd=lp(lp(u32(ALG)+lp(d)))+lp(lp(certder))+lp(b'')
 sig=key.sign(sd,padding.PKCS1v15(),hashes.SHA256())
 signer=lp(sd)+lp(lp(u32(ALG)+lp(sig)))+lp(pub)
 v=lp(lp(signer));pair=u64(len(v)+4)+u32(0x7109871a)+v
 block=u64(len(pair)+24)+pair+u64(len(pair)+24)+b'APK Sig Block 42'
 end=bytearray(b[e:]);struct.pack_into('<I',end,16,c+len(block))
 return b[:c]+block+b[c:e]+bytes(end)
def verify(b):
 e,c=eocd(b)
 assert b[c-16:c]==b'APK Sig Block 42'
 size=struct.unpack_from('<Q',b,c-24)[0];start=c-size-8
 assert struct.unpack_from('<Q',b,start)[0]==size
 plen=struct.unpack_from('<Q',b,start+8)[0];assert struct.unpack_from('<I',b,start+16)[0]==0x7109871a
 signers,p=readlp(b,start+20);assert p==start+16+plen==c-24
 signer,p=readlp(signers);assert p==len(signers)
 sd,p=readlp(signer);sigs,p=readlp(signer,p);pub,p=readlp(signer,p);assert p==len(signer)
 sigrec,p=readlp(sigs);assert p==len(sigs);assert struct.unpack_from('<I',sigrec)[0]==ALG
 sig,p=readlp(sigrec,4);assert p==len(sigrec)
 digests,p=readlp(sd);certs,p=readlp(sd,p);attrs,p=readlp(sd,p);assert p==len(sd)
 dr,p=readlp(digests);assert p==len(digests);assert struct.unpack_from('<I',dr)[0]==ALG
 dd,p=readlp(dr,4);assert p==len(dr)
 cd,p=readlp(certs);assert p==len(certs);cert=x509.load_der_x509_certificate(cd)
 pk=cert.public_key();assert pk.public_bytes(serialization.Encoding.DER,serialization.PublicFormat.SubjectPublicKeyInfo)==pub
 pk.verify(sig,sd,padding.PKCS1v15(),hashes.SHA256())
 end=bytearray(b[e:]);struct.pack_into('<I',end,16,start)
 assert digest([b[:start],b[c:e],bytes(end)])==dd
 fingerprint=cert.fingerprint(hashes.SHA256()).hex()
 print('APK v2 signature and ZIP-content digest verified. Certificate SHA256:',fingerprint)
 return fingerprint
if __name__=='__main__':
 key,cert=keypair(Path(sys.argv[3]));data=sign(Path(sys.argv[1]).read_bytes(),key,cert);verify(data);Path(sys.argv[2]).write_bytes(data)
