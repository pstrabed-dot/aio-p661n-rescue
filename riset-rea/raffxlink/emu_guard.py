#!/usr/bin/env python3
"""Emulate libraffprjkt_guard.so (RaffXLink) under Unicorn: run JNI_OnLoad,
capture RegisterNatives, then call nativeOpen(ciphertext, component, signerHash)
with a minimal JNI/libc shim to decrypt assets/rfx/*.rfx offline."""
import sys, struct
from unicorn import *
from unicorn.arm64_const import *
from elftools.elf.elffile import ELFFile

SO = 'x/lib/arm64-v8a/libraffprjkt_guard.so'
data = open(SO, 'rb').read()
elf = ELFFile(open(SO, 'rb'))

IMG_END = 0x50000
STACK_BASE, STACK_SIZE = 0x7F000000, 0x200000
HEAP_BASE, HEAP_SIZE = 0x40000000, 0x8000000
HOOK_BASE, HOOK_SIZE = 0x11000000, 0x10000
SCRATCH = 0x12000000           # misc scratch (errno, __sF, TLS)
FAKE_OBJ = 0x13000000          # fake JNI objects region

mu = Uc(UC_ARCH_ARM64, UC_MODE_ARM)
mu.mem_map(0, IMG_END)
for s in elf.iter_segments():
    if s['p_type'] == 'PT_LOAD':
        mu.mem_write(s['p_vaddr'], s.data())
mu.mem_map(STACK_BASE, STACK_SIZE)
mu.mem_map(HEAP_BASE, HEAP_SIZE)
mu.mem_map(HOOK_BASE, HOOK_SIZE)
mu.mem_map(SCRATCH, 0x100000)
mu.mem_map(FAKE_OBJ, 0x100000)

# ---- relocations ----
dynsym = elf.get_section_by_name('.dynsym')
rela = elf.get_section_by_name('.rela.dyn')
for r in rela.iter_relocations():
    t = r['r_info_type']
    if t == 1027:  # RELATIVE
        mu.mem_write(r['r_offset'], struct.pack('<Q', r['r_addend']))
    elif t == 1025:  # GLOB_DAT
        mu.mem_write(r['r_offset'], struct.pack('<Q', SCRATCH + 0x8000))

# ---- hook dispatch table ----
hook_fns = {}   # addr -> (name, callable)
_hook_counter = [0]
def alloc_hook(name, fn):
    addr = HOOK_BASE + _hook_counter[0] * 0x10
    _hook_counter[0] += 1
    mu.mem_write(addr, struct.pack('<I', 0xd65f03c0))  # RET
    hook_fns[addr] = (name, fn)
    return addr

# ---- libc emulation state ----
heap_ptr = [HEAP_BASE]
def h_alloc(n, align=16):
    p = (heap_ptr[0] + align - 1) & ~(align - 1)
    heap_ptr[0] = p + n
    return p

fds = {}   # fd -> [content_bytes, pos]
next_fd = [100]
def new_fake_file(content):
    fd = next_fd[0]; next_fd[0] += 1
    fds[fd] = [content, 0]
    return fd

tls_store = {}
next_tls_key = [1]
captured = {'natives': {}, 'output': None, 'exception': None, 'log': []}

def ret_from_hook(uc, val=None):
    if val is not None:
        uc.reg_write(UC_ARM64_REG_X0, val)
    uc.reg_write(UC_ARM64_REG_PC, uc.reg_read(UC_ARM64_REG_LR))

def mk(name):
    def deco(fn):
        alloc_hook(name, fn)
        return fn
    return deco

# ---------- libc ----------
@mk('malloc')
def f(uc): ret_from_hook(uc, h_alloc(uc.reg_read(UC_ARM64_REG_X0) or 16))
@mk('calloc')
def f(uc):
    n = uc.reg_read(UC_ARM64_REG_X0) * uc.reg_read(UC_ARM64_REG_X1)
    p = h_alloc(n or 16); mu.mem_write(p, b'\0' * n); ret_from_hook(uc, p)
@mk('realloc')
def f(uc):
    old, n = uc.reg_read(UC_ARM64_REG_X0), uc.reg_read(UC_ARM64_REG_X1)
    p = h_alloc(n or 16)
    if old:
        try: mu.mem_write(p, bytes(mu.mem_read(old, min(n, 0x100000))))
        except UcError: pass
    ret_from_hook(uc, p)
@mk('free')
def f(uc): ret_from_hook(uc, 0)
@mk('posix_memalign')
def f(uc):
    p = h_alloc(uc.reg_read(UC_ARM64_REG_X2) or 16, uc.reg_read(UC_ARM64_REG_X1) or 16)
    mu.mem_write(uc.reg_read(UC_ARM64_REG_X0), struct.pack('<Q', p)); ret_from_hook(uc, 0)
@mk('memcpy')
def f(uc):
    d, s, n = (uc.reg_read(r) for r in (UC_ARM64_REG_X0, UC_ARM64_REG_X1, UC_ARM64_REG_X2))
    if n: mu.mem_write(d, bytes(mu.mem_read(s, n)))
    ret_from_hook(uc, d)
@mk('memmove')
def f(uc):
    d, s, n = (uc.reg_read(r) for r in (UC_ARM64_REG_X0, UC_ARM64_REG_X1, UC_ARM64_REG_X2))
    if n: mu.mem_write(d, bytes(mu.mem_read(s, n)))
    ret_from_hook(uc, d)
@mk('memset')
def f(uc):
    d, v, n = (uc.reg_read(r) for r in (UC_ARM64_REG_X0, UC_ARM64_REG_X1, UC_ARM64_REG_X2))
    if n: mu.mem_write(d, bytes([v & 0xff]) * n)
    ret_from_hook(uc, d)
@mk('memcmp')
def f(uc):
    a, b, n = (uc.reg_read(r) for r in (UC_ARM64_REG_X0, UC_ARM64_REG_X1, UC_ARM64_REG_X2))
    ba, bb = bytes(mu.mem_read(a, n)), bytes(mu.mem_read(b, n))
    ret_from_hook(uc, 0 if ba == bb else (1 if ba > bb else 0xFFFFFFFF))
@mk('strlen')
def f(uc):
    p = uc.reg_read(UC_ARM64_REG_X0); n = 0
    while mu.mem_read(p + n, 1) != b'\0': n += 1
    ret_from_hook(uc, n)
@mk('__errno')
def f(uc): ret_from_hook(uc, SCRATCH + 0x100)
@mk('getpid')
def f(uc): ret_from_hook(uc, 1234)
@mk('gettid')
def f(uc): ret_from_hook(uc, 1234)
@mk('getenv')
def f(uc): ret_from_hook(uc, 0)
@mk('abort')
def f(uc): raise RuntimeError('abort() called by guest')
@mk('dl_iterate_phdr')
def f(uc): ret_from_hook(uc, 0)
@mk('pthread_key_create')
def f(uc):
    k = next_tls_key[0]; next_tls_key[0] += 1
    mu.mem_write(uc.reg_read(UC_ARM64_REG_X0), struct.pack('<I', k)); ret_from_hook(uc, 0)
@mk('pthread_key_delete')
def f(uc): ret_from_hook(uc, 0)
@mk('pthread_getspecific')
def f(uc): ret_from_hook(uc, tls_store.get(uc.reg_read(UC_ARM64_REG_X0), 0))
@mk('pthread_setspecific')
def f(uc):
    tls_store[uc.reg_read(UC_ARM64_REG_X0)] = uc.reg_read(UC_ARM64_REG_X1); ret_from_hook(uc, 0)
@mk('pthread_rwlock_rdlock')
def f(uc): ret_from_hook(uc, 0)
@mk('pthread_rwlock_wrlock')
def f(uc): ret_from_hook(uc, 0)
@mk('pthread_rwlock_unlock')
def f(uc): ret_from_hook(uc, 0)
@mk('__cxa_finalize')
def f(uc): ret_from_hook(uc, 0)
@mk('__cxa_atexit')
def f(uc): ret_from_hook(uc, 0)
@mk('__register_atfork')
def f(uc): ret_from_hook(uc, 0)
@mk('mmap')
def f(uc):
    n = uc.reg_read(UC_ARM64_REG_X1)
    ret_from_hook(uc, h_alloc(n or 0x1000, 0x1000))
@mk('munmap')
def f(uc): ret_from_hook(uc, 0)
@mk('open')
def f(uc):
    p = uc.reg_read(UC_ARM64_REG_X0)
    path = bytes(mu.mem_read(p, 256)).split(b'\0')[0].decode('utf-8', 'replace')
    return open_impl(uc, path)
@mk('openat')
def f(uc):
    p = uc.reg_read(UC_ARM64_REG_X1)
    path = bytes(mu.mem_read(p, 256)).split(b'\0')[0].decode('utf-8', 'replace')
    return open_impl(uc, path)
def open_impl(uc, path):
    captured['log'].append('open: ' + path)
    if 'status' in path:
        return ret_from_hook(uc, new_fake_file(b'Name:\tguard\nState:\tS (sleeping)\nTracerPid:\t0\nUid:\t1000\n'))
    if 'maps' in path:
        return ret_from_hook(uc, new_fake_file(b'00400000-00480000 r-xp 00000000 00:00 0 /data/app/libraffprjkt_guard.so\n'))
    if 'urandom' in path or 'random' in path:
        return ret_from_hook(uc, new_fake_file(bytes(range(256)) * 64))
    ret_from_hook(uc, 0xFFFFFFFFFFFFFFFF)
@mk('read')
def f(uc):
    fd, buf, n = (uc.reg_read(r) for r in (UC_ARM64_REG_X0, UC_ARM64_REG_X1, UC_ARM64_REG_X2))
    if fd in fds:
        content, pos = fds[fd]
        chunk = content[pos:pos + n]
        if chunk: mu.mem_write(buf, chunk)
        fds[fd][1] = pos + len(chunk)
        return ret_from_hook(uc, len(chunk))
    ret_from_hook(uc, 0xFFFFFFFFFFFFFFFF)
@mk('close')
def f(uc): ret_from_hook(uc, 0)
@mk('lseek64')
def f(uc): ret_from_hook(uc, 0)
@mk('fstat')
def f(uc):
    mu.mem_write(uc.reg_read(UC_ARM64_REG_X1), b'\0' * 128); ret_from_hook(uc, 0)
@mk('stat')
def f(uc):
    mu.mem_write(uc.reg_read(UC_ARM64_REG_X1), b'\0' * 128); ret_from_hook(uc, 0)
@mk('getcwd')
def f(uc):
    buf, n = uc.reg_read(UC_ARM64_REG_X0), uc.reg_read(UC_ARM64_REG_X1)
    mu.mem_write(buf, b'/\0'); ret_from_hook(uc, buf)
@mk('realpath')
def f(uc):
    src, dst = uc.reg_read(UC_ARM64_REG_X0), uc.reg_read(UC_ARM64_REG_X1)
    s = bytes(mu.mem_read(src, 256)).split(b'\0')[0]
    out = dst if dst else h_alloc(4096)
    mu.mem_write(out, s + b'\0'); ret_from_hook(uc, out)
@mk('readlink')
def f(uc): ret_from_hook(uc, 0xFFFFFFFFFFFFFFFF)
@mk('strerror_r')
def f(uc):
    mu.mem_write(uc.reg_read(UC_ARM64_REG_X1), b'unknown error\0'); ret_from_hook(uc, 0)
@mk('write')
def f(uc): ret_from_hook(uc, uc.reg_read(UC_ARM64_REG_X2))
@mk('writev')
def f(uc): ret_from_hook(uc, 0)
@mk('fflush')
def f(uc): ret_from_hook(uc, 0)
@mk('fprintf')
def f(uc): ret_from_hook(uc, 0)
@mk('fwrite')
def f(uc): ret_from_hook(uc, uc.reg_read(UC_ARM64_REG_X2))
@mk('syscall')
def f(uc):
    num = uc.reg_read(UC_ARM64_REG_X0)
    captured['log'].append('syscall: %d' % num)
    if num == 278:  # getrandom
        buf, n = uc.reg_read(UC_ARM64_REG_X1), uc.reg_read(UC_ARM64_REG_X2)
        mu.mem_write(buf, bytes((i * 7 + 3) & 0xff for i in range(n)))
        return ret_from_hook(uc, n)
    if num == 56:  # openat
        p = uc.reg_read(UC_ARM64_REG_X2)
        path = bytes(mu.mem_read(p, 256)).split(b'\0')[0].decode('utf-8', 'replace')
        return open_impl(uc, path)
    if num == 63:  # read
        uc.reg_write(UC_ARM64_REG_X0, uc.reg_read(UC_ARM64_REG_X1))
        return f_read_dispatch(uc)
    ret_from_hook(uc, 0)
def f_read_dispatch(uc):
    fd, buf, n = (uc.reg_read(r) for r in (UC_ARM64_REG_X1, UC_ARM64_REG_X2, UC_ARM64_REG_X3))
    if fd in fds:
        content, pos = fds[fd]
        chunk = content[pos:pos + n]
        if chunk: mu.mem_write(buf, chunk)
        fds[fd][1] = pos + len(chunk)
        return ret_from_hook(uc, len(chunk))
    ret_from_hook(uc, 0xFFFFFFFFFFFFFFFF)

# map GOT entries of PLT imports to hooks
name2addr = {v[0]: k for k, v in hook_fns.items()}
relaplt = elf.get_section_by_name('.rela.plt')
missing = []
for r in relaplt.iter_relocations():
    sym = dynsym.get_symbol(r['r_info_sym'])
    if sym.name in name2addr:
        mu.mem_write(r['r_offset'], struct.pack('<Q', name2addr[sym.name]))
    else:
        missing.append(sym.name)
if missing: print('MISSING HOOKS:', missing)

# ---------- JNI ----------
jni_arrays = {}   # fake array obj addr -> bytearray
next_obj = [FAKE_OBJ]
def new_jni_array(content):
    addr = next_obj[0]; next_obj[0] += 0x1000
    jni_arrays[addr] = bytearray(content)
    return addr

jni_fns = {}
def jni(name):
    def deco(fn):
        jni_fns[name] = alloc_hook('jni:' + name, fn)
        return fn
    return deco

@jni('GetVersion')
def f(uc): ret_from_hook(uc, 0x10006)
@jni('FindClass')
def f(uc): ret_from_hook(uc, FAKE_OBJ + 0x80000)
@jni('GetMethodID')
def f(uc): ret_from_hook(uc, FAKE_OBJ + 0x81000)
@jni('GetStaticMethodID')
def f(uc): ret_from_hook(uc, FAKE_OBJ + 0x81000)
@jni('GetFieldID')
def f(uc): ret_from_hook(uc, FAKE_OBJ + 0x82000)
@jni('RegisterNatives')
def f(uc):
    # (env, clazz, methods, nMethods)
    methods, n = uc.reg_read(UC_ARM64_REG_X2), uc.reg_read(UC_ARM64_REG_X3)
    for i in range(n):
        name_p, sig_p, fn_p = struct.unpack('<QQQ', bytes(mu.mem_read(methods + i * 24, 24)))
        nm = bytes(mu.mem_read(name_p, 64)).split(b'\0')[0].decode()
        sg = bytes(mu.mem_read(sig_p, 64)).split(b'\0')[0].decode()
        captured['natives'][nm] = fn_p
        captured['log'].append('RegisterNatives: %s %s -> %#x' % (nm, sg, fn_p))
    ret_from_hook(uc, 0)
@jni('GetArrayLength')
def f(uc):
    arr = uc.reg_read(UC_ARM64_REG_X1)
    ret_from_hook(uc, len(jni_arrays.get(arr, b'')))
@jni('GetByteArrayRegion')
def f(uc):
    arr, start, length, buf = (uc.reg_read(r) for r in (UC_ARM64_REG_X1, UC_ARM64_REG_X2, UC_ARM64_REG_X3, UC_ARM64_REG_X4))
    content = jni_arrays.get(arr, b'')
    mu.mem_write(buf, bytes(content[start:start + length]))
    ret_from_hook(uc, None)
@jni('GetByteArrayElements')
def f(uc):
    arr = uc.reg_read(UC_ARM64_REG_X1)
    content = jni_arrays.get(arr, b'')
    p = h_alloc(len(content) or 16)
    if content: mu.mem_write(p, bytes(content))
    jni_arrays[('elem', arr)] = p
    ret_from_hook(uc, p)
@jni('ReleaseByteArrayElements')
def f(uc): ret_from_hook(uc, None)
@jni('NewByteArray')
def f(uc):
    n = uc.reg_read(UC_ARM64_REG_X1)
    addr = next_obj[0]; next_obj[0] += 0x1000
    jni_arrays[addr] = bytearray(n)
    ret_from_hook(uc, addr)
@jni('SetByteArrayRegion')
def f(uc):
    arr, start, length, buf = (uc.reg_read(r) for r in (UC_ARM64_REG_X1, UC_ARM64_REG_X2, UC_ARM64_REG_X3, UC_ARM64_REG_X4))
    jni_arrays[arr][start:start + length] = mu.mem_read(buf, length)
    if len(jni_arrays[arr]) > 1000:
        captured['output'] = bytes(jni_arrays[arr])
    ret_from_hook(uc, None)
@jni('ThrowNew')
def f(uc):
    msg_p = uc.reg_read(UC_ARM64_REG_X2)
    try: msg = bytes(mu.mem_read(msg_p, 128)).split(b'\0')[0].decode('utf-8', 'replace')
    except Exception: msg = '?'
    captured['exception'] = msg
    captured['log'].append('ThrowNew: ' + msg)
    ret_from_hook(uc, 0)
@jni('ExceptionCheck')
def f(uc): ret_from_hook(uc, 1 if captured['exception'] else 0)
@jni('ExceptionClear')
def f(uc): captured['exception'] = None; ret_from_hook(uc, None)
@jni('ExceptionOccurred')
def f(uc): ret_from_hook(uc, FAKE_OBJ + 0x83000)
@jni('NewStringUTF')
def f(uc): ret_from_hook(uc, FAKE_OBJ + 0x84000)
@jni('GetStringUTFChars')
def f(uc): ret_from_hook(uc, uc.reg_read(UC_ARM64_REG_X1))
@jni('ReleaseStringUTFChars')
def f(uc): ret_from_hook(uc, None)
@jni('GetObjectClass')
def f(uc): ret_from_hook(uc, FAKE_OBJ + 0x80000)
@jni('IsInstanceOf')
def f(uc): ret_from_hook(uc, 1)
@jni('EnsureLocalCapacity')
def f(uc): ret_from_hook(uc, 0)
@jni('PushLocalFrame')
def f(uc): ret_from_hook(uc, 0)
@jni('PopLocalFrame')
def f(uc): ret_from_hook(uc, uc.reg_read(UC_ARM64_REG_X1))
@jni('NewLocalRef')
def f(uc): ret_from_hook(uc, uc.reg_read(UC_ARM64_REG_X1))
@jni('DeleteLocalRef')
def f(uc): ret_from_hook(uc, None)

# JNIEnv function table: standard JNI index order (partial, by index)
JNI_ORDER = ['reserved0','reserved1','reserved2','reserved3','GetVersion','DefineClass','FindClass',
 'FromReflectedMethod','FromReflectedField','ToReflectedMethod','GetSuperclass','IsAssignableFrom',
 'ToReflectedField','Throw','ThrowNew','ExceptionOccurred','ExceptionDescribe','ExceptionClear',
 'FatalError','PushLocalFrame','PopLocalFrame','NewGlobalRef','DeleteGlobalRef','DeleteLocalRef',
 'IsSameObject','NewLocalRef','EnsureLocalCapacity','AllocObject','NewObject','NewObjectV','NewObjectA',
 'GetObjectClass','IsInstanceOf','GetMethodID','CallObjectMethod','CallObjectMethodV','CallObjectMethodA']
# We only need indices up to what the guard uses; build a 256-entry table defaulting to a trap hook.
trap_addr = alloc_hook('jni:TRAP', lambda uc: (_ for _ in ()).throw(RuntimeError('unimplemented JNI fn called')))
env_table = SCRATCH + 0x10000
for i in range(256):
    mu.mem_write(env_table + i * 8, struct.pack('<Q', trap_addr))
for idx, nm in enumerate(JNI_ORDER):
    if nm in jni_fns:
        mu.mem_write(env_table + idx * 8, struct.pack('<Q', jni_fns[nm]))
# Byte-array functions live at indices 176..184 in the standard table:
# 176 GetArrayLength? Standard: GetArrayLength=171... use canonical numbering:
CANON = {'GetArrayLength': 171, 'NewObjectArray': 172, 'GetObjectArrayElement': 173,
 'SetObjectArrayElement': 174, 'NewBooleanArray': 175, 'NewByteArray': 176, 'NewCharArray': 177,
 'NewShortArray': 178, 'NewIntArray': 179, 'NewLongArray': 180, 'NewFloatArray': 181, 'NewDoubleArray': 182,
 'GetBooleanArrayElements': 183, 'GetByteArrayElements': 184, 'GetCharArrayElements': 185,
 'GetShortArrayElements': 186, 'GetIntArrayElements': 187, 'GetLongArrayElements': 188,
 'GetFloatArrayElements': 189, 'GetDoubleArrayElements': 190, 'ReleaseBooleanArrayElements': 191,
 'ReleaseByteArrayElements': 192, 'ReleaseCharArrayElements': 193, 'ReleaseShortArrayElements': 194,
 'ReleaseIntArrayElements': 195, 'ReleaseLongArrayElements': 196, 'ReleaseFloatArrayElements': 197,
 'ReleaseDoubleArrayElements': 198, 'GetBooleanArrayRegion': 199, 'GetByteArrayRegion': 200,
 'GetCharArrayRegion': 201, 'GetShortArrayRegion': 202, 'GetIntArrayRegion': 203, 'GetLongArrayRegion': 204,
 'GetFloatArrayRegion': 205, 'GetDoubleArrayRegion': 206, 'SetBooleanArrayRegion': 207,
 'SetByteArrayRegion': 208, 'SetCharArrayRegion': 209, 'SetShortArrayRegion': 210, 'SetIntArrayRegion': 211,
 'SetLongArrayRegion': 212, 'SetFloatArrayRegion': 213, 'SetDoubleArrayRegion': 214,
 'GetPrimitiveArrayCritical': 222, 'ReleasePrimitiveArrayCritical': 223,
 'GetStringUTFChars': 169, 'ReleaseStringUTFChars': 170, 'RegisterNatives': 215, 'UnregisterNatives': 216,
 'GetJavaVM': 219, 'ExceptionCheck': 228}
for nm, idx in CANON.items():
    if nm in jni_fns:
        mu.mem_write(env_table + idx * 8, struct.pack('<Q', jni_fns[nm]))
# env struct: first word points to table
ENV = SCRATCH + 0x20000
mu.mem_write(ENV, struct.pack('<Q', env_table))
# JavaVM: GetEnv at index 6 of JavaVM table
vm_table = SCRATCH + 0x30000
for i in range(16):
    mu.mem_write(vm_table + i * 8, struct.pack('<Q', trap_addr))
def vm_getenv(uc):
    # JavaVM::GetEnv(vm=X0, penv=X1, version=X2)
    mu.mem_write(uc.reg_read(UC_ARM64_REG_X1), struct.pack('<Q', ENV))
    ret_from_hook(uc, 0)
mu.mem_write(vm_table + 6 * 8, struct.pack('<Q', alloc_hook('vm:GetEnv', vm_getenv)))
VM = SCRATCH + 0x31000
mu.mem_write(VM, struct.pack('<Q', vm_table))

# ---- hook execution ----
def code_hook(uc, address, size, user_data):
    if address in hook_fns:
        name, fn = hook_fns[address]
        try:
            fn(uc)
        except UcError:
            raise
        except Exception as e:
            print('HOOK ERROR in %s: %r' % (name, e))
            raise
mu.hook_add(UC_HOOK_CODE, code_hook, begin=HOOK_BASE, end=HOOK_BASE + HOOK_SIZE)

def call(addr, *args, max_insn=200_000_000):
    for i, a in enumerate(args):
        mu.reg_write(UC_ARM64_REG_X0 + i, a)
    mu.reg_write(UC_ARM64_REG_SP, STACK_BASE + STACK_SIZE - 0x1000)
    mu.reg_write(UC_ARM64_REG_TPIDR_EL0, SCRATCH + 0x40000)
    ret_sentinel = HOOK_BASE + HOOK_SIZE - 0x10
    mu.mem_write(ret_sentinel, struct.pack('<I', 0xd65f03c0))
    mu.reg_write(UC_ARM64_REG_LR, ret_sentinel)
    mu.emu_start(addr, ret_sentinel, count=max_insn)
    return mu.reg_read(UC_ARM64_REG_X0)

# locate JNI_OnLoad
symtab = {s.name: s['st_value'] for s in dynsym.iter_symbols() if s.name}
onload = symtab.get('JNI_OnLoad')
print('JNI_OnLoad @', hex(onload))
r = call(onload, VM, 0)
print('JNI_OnLoad returned', hex(r))
print('natives captured:', list(captured['natives'].keys()))
for line in captured['log'][:20]: print(' ', line)

if 'nativeOpen' in captured['natives'] and len(sys.argv) >= 3:
    blob = open(sys.argv[1], 'rb').read()
    component = int(sys.argv[2])
    signer = bytes.fromhex('ff7041d242bb144c242647d06db825b1306eaf64d619b7cef60a3c537f6f3a88')
    arr_blob = new_jni_array(blob)
    arr_signer = new_jni_array(signer)
    captured['output'] = None
    res = call(captured['natives']['nativeOpen'], ENV, 0, arr_blob, component, arr_signer)
    print('nativeOpen returned object:', hex(res))
    out = None
    if res in jni_arrays: out = bytes(jni_arrays[res])
    elif captured['output']: out = captured['output']
    if out:
        print('DECRYPTED %d bytes; head: %s' % (len(out), out[:16].hex()))
        open(sys.argv[3] if len(sys.argv) > 3 else 'decrypted.bin', 'wb').write(out)
    else:
        print('no output captured; exception:', captured['exception'])
    for line in captured['log'][-15:]: print(' ', line)
