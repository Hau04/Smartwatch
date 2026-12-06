#!/usr/bin/env python3
"""
wallpaper_convert.py — GTR Mini custom wallpaper converter (JYouPro-compatible)

Converts any image to the proprietary `wallpaper.bin` format used by Aolon
GTR Mini / KeepFit watches by calling the EXACT native converter
(`wallpaper_gendata` inside JYouPro's libnative-lib.so) that the vendor app
itself uses — so output is byte-identical to what JYouPro would produce.

Usage (from repo root):
    python3 tools/wallpaper/wallpaper_convert.py wallpapers/face.png [out.bin] [--shape round|square]

First run builds a local compat environment in tools/wallpaper/build/:
  * patches the pristine libnative-lib.so (strips Android ELF version deps)
  * compiles two tiny shims (liblog stub, bionic __sF/android_set_abort_message)
  * symlinks glibc's libm/libdl/libc under the names the Android lib expects

Output (240x240 watch): 166,528 bytes =
  128B header (magic 'pa', size, model id) + 240x240 RGB565 + 160x160 RGB565 preview

Push it to the watch with the app's wallpaper OTA (opcode 0x36 + SPOTA transfer).
"""
import argparse
import ctypes
import os
import struct
import subprocess
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
BUILD = os.path.join(HERE, "build")
PRISTINE_LIB = os.path.join(HERE, "libnative-lib.so")

# Watch geometry (WALLPAPER_WATCH_* device prefs, onGetDeviceDial defaults)
WIDTH = HEIGHT = 240
REVIEW_W = REVIEW_H = 160
UNIT_W = 30

# Time overlay defaults (JYouPro CustomWallpaperActivity)
TIME_POS = 3          # default clock position
TIME_ABOVE = 0        # no text above clock
TIME_BELOW = 0        # no text below clock
FONT_R = FONT_G = FONT_B = 255   # white clock font

# ELF version machinery to neutralize (Android-only; glibc chokes on it)
VER_SECT_TYPES = (0x6ffffffd, 0x6ffffffe, 0x6fffffff)   # verdef/verneed/versym
VER_DYN_TAGS = {0x6ffffff0, 0x6ffffffc, 0x6ffffffd,    # VERSYM/VERDEF/VERDEFNUM
                0x6ffffffe, 0x6fffffff}                # VERNEED/VERNEEDNUM


# ---------------------------------------------------------------- setup

def patch_lib(src: str, dst: str) -> None:
    """Neutralize ELF symbol-versioning so glibc's ld.so can dlopen the lib."""
    data = bytearray(open(src, "rb").read())
    e_shoff = struct.unpack_from("<Q", data, 0x28)[0]
    e_shentsize = struct.unpack_from("<H", data, 0x3a)[0]
    e_shnum = struct.unpack_from("<H", data, 0x3c)[0]

    def shdr(i):
        return list(struct.unpack_from("<IIQQQQIIQQ", data, e_shoff + i * e_shentsize))

    def wshdr(i, v):
        struct.pack_into("<IIQQQQIIQQ", data, e_shoff + i * e_shentsize, *v)

    # 1) wipe version section headers (loader then skips version checks)
    for i in range(e_shnum):
        v = shdr(i)
        if v[1] in VER_SECT_TYPES:
            v[1] = 0  # SHT_NULL
            wshdr(i, v)

    # 2) neutralize version dynamic tags (unknown tags are ignored by ld.so)
    dyn_off = dyn_size = None
    for i in range(e_shnum):
        v = shdr(i)
        if v[1] == 6:  # SHT_DYNAMIC — v[4]=sh_offset, v[5]=sh_size
            dyn_off, dyn_size = v[4], v[5]
    if dyn_off is None:
        raise RuntimeError("SHT_DYNAMIC not found in libnative-lib.so")
    n = 0
    for p in range(dyn_off, dyn_off + dyn_size, 16):
        tag, val = struct.unpack_from("<QQ", data, p)
        if tag == 0:
            break
        if tag in VER_DYN_TAGS:
            struct.pack_into("<QQ", data, p, 0x7FFFFF00 + n, val)
            n += 1

    with open(dst, "wb") as f:
        f.write(data)


def find_system_lib(name: str) -> str:
    try:
        p = subprocess.check_output(
            ["gcc", "-print-file-name=" + name], text=True
        ).strip()
        if p and p != name and os.path.exists(p):
            return p
    except (OSError, subprocess.CalledProcessError):
        pass
    for d in ("/lib/x86_64-linux-gnu", "/usr/lib/x86_64-linux-gnu",
              "/lib64", "/usr/lib64", "/lib", "/usr/lib"):
        p = os.path.join(d, name)
        if os.path.exists(p):
            return p
    raise RuntimeError(f"cannot locate system library {name}")


def build_compat() -> str:
    """Create/refresh BUILD dir: patched lib + compiled shims + glibc symlinks."""
    os.makedirs(BUILD, exist_ok=True)

    out_lib = os.path.join(BUILD, "libnative-lib.so")
    if not os.path.exists(out_lib):
        if not os.path.exists(PRISTINE_LIB):
            raise RuntimeError(f"pristine lib not found: {PRISTINE_LIB}")
        patch_lib(PRISTINE_LIB, out_lib)
        print(f"[setup] patched {os.path.basename(PRISTINE_LIB)} -> {out_lib}")

    for src, out in (("liblog.c", "liblog.so"), ("bionic_shim.c", "bionic_shim.so")):
        src_p, out_p = os.path.join(HERE, src), os.path.join(BUILD, out)
        if not os.path.exists(out_p) or (
            os.path.getmtime(out_p) < os.path.getmtime(src_p)
        ):
            subprocess.check_call(
                ["gcc", "-shared", "-fPIC", "-O2", "-o", out_p, src_p])
            print(f"[setup] built {out}")

    # names the Android lib has as DT_NEEDED but that don't exist on glibc
    for link, real in (("libm.so", "libm.so.6"),
                       ("libdl.so", "libdl.so.2"),
                       ("libc.so", "libc.so.6")):
        lp = os.path.join(BUILD, link)
        if not os.path.lexists(lp):
            os.symlink(find_system_lib(real), lp)
            print(f"[setup] {link} -> {find_system_lib(real)}")
    return BUILD


def load_native(build: str):
    # preloading shims RTLD_GLOBAL lets the lib resolve its bionic symbols
    for dep in ("bionic_shim.so", "liblog.so"):
        ctypes.CDLL(os.path.join(build, dep), mode=ctypes.RTLD_GLOBAL)
    lib = ctypes.CDLL(os.path.join(build, "libnative-lib.so"))
    lib.wallpaper_gendata.argtypes = [
        ctypes.c_int, ctypes.c_int, ctypes.c_int, ctypes.c_int,
        ctypes.c_int, ctypes.c_int, ctypes.c_int,          # colorMode shape w h revW revH unitW
        ctypes.c_void_p, ctypes.c_int,                     # bitmap, len
        ctypes.c_void_p, ctypes.c_int,                     # work buf A (w*h*32), size
        ctypes.c_void_p, ctypes.c_int,                     # work buf B (w*h*16), size
        ctypes.c_int, ctypes.c_int, ctypes.c_int,          # timePos above below
        ctypes.c_int, ctypes.c_int, ctypes.c_int,          # font R G B
    ]
    lib.wallpaper_gendata.restype = ctypes.c_int
    return lib


# ---------------------------------------------------------------- convert

def prep_image(path: str, shape: str) -> bytes:
    """Load, center-crop to square, resize 240x240, return RGBA bytes."""
    im = Image.open(path).convert("RGBA")
    w, h = im.size
    side = min(w, h)
    im = im.crop(((w - side) // 2, (h - side) // 2,
                  (w - side) // 2 + side, (h - side) // 2 + side))
    im = im.resize((WIDTH, HEIGHT), Image.LANCZOS)
    if shape == "round":
        mask = Image.new("L", (WIDTH, HEIGHT), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, WIDTH - 1, HEIGHT - 1), fill=255)
        black = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 255))
        im = Image.composite(im, black, mask)
    return im.tobytes()


def convert(in_path: str, out_path: str, shape: str = "round") -> None:
    build = build_compat()
    lib = load_native(build)
    rgba = prep_image(in_path, shape)

    img_buf = (ctypes.c_ubyte * len(rgba)).from_buffer(bytearray(rgba))
    buf_a = (ctypes.c_ubyte * (WIDTH * HEIGHT * 32))()
    buf_b = (ctypes.c_ubyte * (WIDTH * HEIGHT * 16))()

    ret = lib.wallpaper_gendata(
        0, 0,                       # colorMode, shape (round handled by crop)
        WIDTH, HEIGHT,
        REVIEW_W, REVIEW_H, UNIT_W,
        img_buf, len(rgba),
        buf_a, WIDTH * HEIGHT * 32,
        buf_b, WIDTH * HEIGHT * 16,
        TIME_POS, TIME_ABOVE, TIME_BELOW,
        FONT_R, FONT_G, FONT_B,
    )
    if ret <= 0:
        sys.exit(f"ERROR: wallpaper_gendata returned {ret}")

    data = bytes(buf_b[:ret])
    if data[:2] != b"pa":
        sys.exit(f"ERROR: bad magic {data[:2]!r} (expected b'pa')")

    with open(out_path, "wb") as f:
        f.write(data)

    expected = 128 + WIDTH * HEIGHT * 2 + REVIEW_W * REVIEW_H * 2
    status = "OK" if ret == expected else f"WARNING: expected {expected}"
    print(f"{in_path} -> {out_path}  ({ret} bytes) [{status}]")
    print(f"  magic={data[:2]!r} model={data[12:26]!r} shape={shape}")


if __name__ == "__main__":
    # the native lib needs the compat symlinks findable — re-exec once if needed.
    # BUILD must EXIST before exec: glibc drops LD_LIBRARY_PATH entries whose
    # directory is missing at process startup, breaking later DT_NEEDED lookups.
    os.makedirs(BUILD, exist_ok=True)
    if BUILD not in os.environ.get("LD_LIBRARY_PATH", ""):
        env = dict(os.environ)
        env["LD_LIBRARY_PATH"] = BUILD + (":" + env["LD_LIBRARY_PATH"]
                                          if env.get("LD_LIBRARY_PATH") else "")
        os.execvpe(sys.executable, [sys.executable] + sys.argv, env)

    ap = argparse.ArgumentParser(description="image -> GTR Mini wallpaper.bin")
    ap.add_argument("input", help="image file (jpg/png/webp)")
    ap.add_argument("output", nargs="?", default=None, help="output .bin")
    ap.add_argument("--shape", choices=["round", "square"], default="round",
                    help="round = circle mask baked in (GTR Mini default)")
    args = ap.parse_args()
    out = args.output or os.path.splitext(args.input)[0] + ".bin"
    convert(args.input, out, args.shape)
