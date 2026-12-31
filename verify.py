"""Check packaged emulator and conversion against the original webOS Archive OVA."""
from pathlib import Path
import hashlib
import tarfile
import subprocess
import sys
import tempfile

base=Path(__file__).resolve().parent / 'out'
lib=base/'lib/arm64-v8a'
boards=subprocess.check_output(['qemu-aarch64',lib/'libplayer.so','-M','help'])
assert b'pc-i440fx' in boards
devices=subprocess.check_output(['qemu-aarch64',lib/'libplayer.so','-device','help'])
assert b'card-tablet' in devices and b'usb-tablet' in devices
for name in ('bios-256k','vgabios-stdvga','kvmvapic'):
    assert (base/'assets'/f'{name}.bin').is_file()
print('i440FX and BIOS files OK')
if len(sys.argv)==2:
    with open(sys.argv[1],'rb') as src:
        assert hashlib.file_digest(src,'sha256').hexdigest()=='8bd51ac2595aa4bc319ac7f5afa3615f821b4ac7d5a4f7c2c38b4dc6cf240e38'
    with tarfile.open(sys.argv[1]) as tar, tempfile.TemporaryDirectory() as tmp:
        ovf,disk,boot,manifest=tar.getmembers()
        assert (disk.offset_data,disk.size)==(11264,229628928)
        assert (boot.offset_data,boot.size)==(229640704,661504)
        iso=tar.extractfile(boot).read()
        for i in [233420,245717]:
            assert iso[i:i+7]==b'vga=864'
        img=Path(tmp)/'image.vmdk'
        img.write_bytes(tar.extractfile(disk).read())
        raw=Path(tmp)/'disk'
        subprocess.run(['qemu-aarch64',lib/'libconvert.so','convert','-f','vmdk','-O','raw',img,raw],check=True)
        assert raw.stat().st_size==838926336
        with raw.open('rb') as data:
            assert hashlib.file_digest(data,'sha256').hexdigest()=='83ee014eb1cc3c733cfc32072cac705a789b37429c7a87b62cbcd24f699bf03a'
        print('OVA offsets, boot modes and raw disk OK')
