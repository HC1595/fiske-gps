"""Lager signeringsnøkkelen til Android-appen fra et passord (hemmeligheten FISK_KEYSTORE_PASS i GitHub).

Nøkkelen lagres ingen steder: den regnes ut på nytt likt hver gang fra passordet. Samme passord gir alltid
samme nøkkel og sertifikat, så appen kan oppdateres. Uten passordet kan ingen lage en app med samme signatur.
Bruk: FISK_KEYSTORE_PASS=... python3 keygen.py ut.p12
"""
import datetime, hashlib, hmac, os, sys
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives.serialization import pkcs12
from cryptography.x509.oid import NameOID

pw = os.environ['FISK_KEYSTORE_PASS'].encode()
if len(pw) < 12:
    sys.exit('Passordet må være minst 12 tegn.')
# Treg nøkkelutledning, så passordet ikke kan gjettes raskt.
seed = hashlib.pbkdf2_hmac('sha256', pw, b'fiskeappen-android-v1', 600_000)


class Drbg:  # HMAC-DRBG (SHA-256)
    def __init__(self, s):
        self.k, self.v = b'\0' * 32, b'\1' * 32
        self._up(s)

    def _up(self, d=b''):
        self.k = hmac.new(self.k, self.v + b'\0' + d, 'sha256').digest(); self.v = hmac.new(self.k, self.v, 'sha256').digest()
        if d:
            self.k = hmac.new(self.k, self.v + b'\1' + d, 'sha256').digest(); self.v = hmac.new(self.k, self.v, 'sha256').digest()

    def bytes(self, n):
        out = b''
        while len(out) < n:
            self.v = hmac.new(self.k, self.v, 'sha256').digest(); out += self.v
        self._up()
        return out[:n]

    def int(self, bits):
        return int.from_bytes(self.bytes(bits // 8), 'big')


R = Drbg(seed)


def is_prime(n):
    if n < 2: return False
    for p in (2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37):
        if n % p == 0: return n == p
    d, r = n - 1, 0
    while d % 2 == 0: d //= 2; r += 1
    for _ in range(40):
        a = 2 + R.int(1024) % (n - 3)
        x = pow(a, d, n)
        if x in (1, n - 1): continue
        for _ in range(r - 1):
            x = pow(x, 2, n)
            if x == n - 1: break
        else:
            return False
    return True


def prime(bits, e=65537):
    while True:
        c = R.int(bits) | (3 << (bits - 2)) | 1
        if is_prime(c) and (c - 1) % e != 0: return c


e = 65537
p, q = prime(1536), prime(1536)
if p < q: p, q = q, p
n, phi = p * q, (p - 1) * (q - 1)
d = pow(e, -1, phi)
key = rsa.RSAPrivateNumbers(p, q, d, d % (p - 1), d % (q - 1), pow(q, -1, p), rsa.RSAPublicNumbers(e, n)).private_key()
name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, 'Fiskeappen')])
cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
        .serial_number(int.from_bytes(hashlib.sha256(b'serial' + seed).digest()[:16], 'big') >> 1)
        .not_valid_before(datetime.datetime(2026, 1, 1, tzinfo=datetime.timezone.utc))
        .not_valid_after(datetime.datetime(2076, 1, 1, tzinfo=datetime.timezone.utc))
        .sign(key, hashes.SHA256()))
open(sys.argv[1], 'wb').write(pkcs12.serialize_key_and_certificates(
    b'fiskeappen', key, cert, None, serialization.BestAvailableEncryption(pw)))
print('Sertifikat SHA-256:', cert.fingerprint(hashes.SHA256()).hex())
