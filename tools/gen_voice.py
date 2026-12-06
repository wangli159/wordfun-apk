#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生成「内置离线语音包」。

思路：把 App 里所有会用到的文本（教材 5211 词 + 内置词 + 示例句 + 语法完整句）
在构建机上批量合成 ogg 音频，打包进 assets/voice.zip。
App 运行时优先播放这些本地音频 —— 完全不依赖手机系统的 TTS 引擎。

通过环境变量 VOICE_ACCENT 选择音色：
    us → 美式 en_US-amy-medium，文件名 us_xxxxxxxx.ogg
    gb → 英式 en_GB-alan-medium，文件名 gb_xxxxxxxx.ogg

文件名规则（必须与 Java 端 VoicePack.fileName 完全一致）：
    key  = text.strip().lower()
    hash = zlib.crc32(key.encode('utf-8')) & 0xffffffff
    name = "<accent>_%08x.ogg" % hash
"""
import glob
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ACCENT = (os.environ.get("VOICE_ACCENT") or "us").strip().lower()
WORK = os.path.join(ROOT, "build", "voicework-" + ACCENT)
OUT_ZIP = os.path.join(ROOT, "build", "voice-%s.zip" % ACCENT)
ASSET_ZIP = os.path.join(ROOT, "app", "src", "main", "assets", "voice.zip")

MODELS = {
    "us": os.path.join(ROOT, "models", "en_US-amy-medium.onnx"),
    "gb": os.path.join(ROOT, "models", "en_GB-alan-medium.onnx"),
}
VOICE_MODEL = MODELS.get(ACCENT, MODELS["us"])
PIPER_DIR = os.path.join(ROOT, "piper")


def name_of(text):
    key = text.strip().lower()
    return "%s_%08x.ogg" % (ACCENT, zlib.crc32(key.encode("utf-8")) & 0xFFFFFFFF)


# ---------------------------------------------------------------- 收集文本
def collect():
    keys, seen = [], set()

    def add(t):
        t = (t or "").strip()
        if not t:
            return
        k = t.lower()
        if k in seen:
            return
        seen.add(k)
        keys.append(t)

    # 1) 教材全部单词（en 字段）
    for f in sorted(glob.glob(os.path.join(ROOT, "app/src/main/assets/textbooks/*.json"))):
        if os.path.basename(f).startswith("index"):
            continue
        try:
            d = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        for u in d.get("units", []):
            for w in u.get("words", []):
                add(w.get("en"))

    # 2) 内置词 + 示例句
    src_path = os.path.join(ROOT, "app/src/main/java/com/wordfun/app/WordData.java")
    src = open(src_path, encoding="utf-8").read()
    for m in re.finditer(
        r'new Word\("([^"]*)",\s*"[^"]*",\s*"[^"]*",\s*"[^"]*",\s*"[^"]*",\s*"([^"]*)"', src
    ):
        add(m.group(1))
        add(m.group(2))

    # 3) 语法题的「完整句子」（把 ___ 换成正确答案）
    for m in re.finditer(r'new GrammarQ\("([^"]*)",\s*new String\[\]\{([^}]*)\},\s*(\d+)', src):
        q = m.group(1)
        opts = re.findall(r'"((?:[^"\\]|\\.)*)"', m.group(2))
        ans = int(m.group(3))
        if 0 <= ans < len(opts):
            add(q.replace("___", opts[ans]))

    return keys


# ---------------------------------------------------------------- 合成引擎
def have(path):
    return os.path.isfile(path) and os.access(path, os.X_OK)


def piper_batch(keys, outdir):
    """用 piper 批量合成：stdin 每行一句，结果写到 outdir 下按行号命名。"""
    piper = os.path.join(PIPER_DIR, "piper")
    if not have(piper) or not os.path.isfile(VOICE_MODEL):
        return None
    espeak_data = os.path.join(PIPER_DIR, "espeak-ng-data")
    cmd = [piper, "--model", VOICE_MODEL, "--output_dir", outdir]
    if os.path.isdir(espeak_data):
        cmd += ["--espeak_data", espeak_data]
    txt = "\n".join(k.replace("\n", " ") for k in keys) + "\n"
    print("[piper:%s] 开始合成 %d 条 ..." % (ACCENT, len(keys)), flush=True)
    try:
        p = subprocess.run(
            cmd, input=txt.encode("utf-8"), cwd=PIPER_DIR,
            stdout=subprocess.DEVNULL, stderr=subprocess.PIPE, timeout=7200,
        )
    except Exception as e:
        print("[piper] 运行异常:", repr(e)[:300])
        return None
    wavs = sorted(
        [x for x in os.listdir(outdir) if x.endswith(".wav")],
        key=lambda s: int(re.sub(r"\D", "", s) or 0),
    )
    print("[piper] 退出码", p.returncode, "| wav 数量", len(wavs), flush=True)
    if len(wavs) < len(keys) * 0.9:
        print("[piper] stderr:", (p.stderr or b"")[-800:].decode("utf-8", "ignore"))
        return None
    mapping = []
    for w in wavs:
        num = int(re.sub(r"\D", "", os.path.splitext(w)[0]) or 0)
        if 1 <= num <= len(keys):
            mapping.append((keys[num - 1], os.path.join(outdir, w)))
    return mapping


def espeak_one(keys, outdir):
    """兜底：espeak-ng 逐条合成（音质机械，但一定能出声）。"""
    exe = shutil.which("espeak-ng") or shutil.which("espeak")
    if not exe:
        return None
    voice = "en-gb" if ACCENT == "gb" else "en-us"
    print("[espeak] 逐条合成 %d 条 (%s) ..." % (len(keys), voice), flush=True)
    mapping = []
    for i, k in enumerate(keys):
        if i % 500 == 0:
            print("   ...", i, flush=True)
        out = os.path.join(outdir, "e%06d.wav" % i)
        try:
            subprocess.run(
                [exe, "-v", voice, "-s", "145", "-p", "55", "-w", out, k],
                check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=30,
            )
            mapping.append((k, out))
        except Exception:
            continue
    return mapping or None


# ---------------------------------------------------------------- 转码 & 打包
def encode(mapping, oggdir):
    done = 0
    for i, (text, wav) in enumerate(mapping):
        dst = os.path.join(oggdir, name_of(text))
        if os.path.isfile(dst) and os.path.getsize(dst) > 200:
            done += 1
            continue
        try:
            subprocess.run(
                ["ffmpeg", "-y", "-loglevel", "error", "-i", wav,
                 "-c:a", "libopus", "-b:a", "24k", "-ar", "24000", "-ac", "1", dst],
                check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=60,
            )
            done += 1
        except Exception:
            pass
        if i and i % 500 == 0:
            print("   转码", i, flush=True)
    print("   转码完成", done, "/", len(mapping), flush=True)
    return done


def main():
    keys = collect()
    print("音色:", ACCENT, "| 待合成文本:", len(keys), flush=True)
    if not keys:
        sys.exit("没有收集到任何文本")

    shutil.rmtree(WORK, ignore_errors=True)
    wavdir = os.path.join(WORK, "wav")
    oggdir = os.path.join(WORK, "ogg")
    os.makedirs(wavdir, exist_ok=True)
    os.makedirs(oggdir, exist_ok=True)

    mapping = piper_batch(keys, wavdir)
    if not mapping:
        print("piper 不可用，改用 espeak-ng", flush=True)
        shutil.rmtree(wavdir, ignore_errors=True)
        os.makedirs(wavdir, exist_ok=True)
        mapping = espeak_one(keys, wavdir)
    if not mapping:
        sys.exit("没有任何可用语音引擎")
    print("合成成功:", len(mapping), "条", flush=True)

    n = encode(mapping, oggdir)
    if n == 0:
        sys.exit("音频转码全部失败")

    os.makedirs(os.path.dirname(OUT_ZIP), exist_ok=True)
    files = sorted(os.listdir(oggdir))
    with zipfile.ZipFile(OUT_ZIP, "w", zipfile.ZIP_STORED) as z:
        for f in files:
            z.write(os.path.join(oggdir, f), f)
    size = os.path.getsize(OUT_ZIP)
    print("voice-%s.zip: %d 个音频, %.1f MB" % (ACCENT, n, size / 1048576.0), flush=True)

    # 单音色时顺便放进 assets，方便本地调试
    if os.environ.get("WRITE_ASSET") == "1":
        os.makedirs(os.path.dirname(ASSET_ZIP), exist_ok=True)
        shutil.copyfile(OUT_ZIP, ASSET_ZIP)
        print("已写入", ASSET_ZIP, flush=True)


if __name__ == "__main__":
    main()
