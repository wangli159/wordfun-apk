#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
课本精讲句子语音包（voice3.zip）。

为什么要单独一个包：
    课文对话、重点句型、考点例句是新加的文本，主语音包 voice.zip 里没有。
    重新合成 1 万条旧音频太慢，这里只合成 lessons/*.json 里出现的句子。

命名规则与 VoicePack.java 完全一致：<accent>_<crc32(lower(trim(text)))>.ogg
美式、英式各一套；某句缺英式时，App 会自动回退到美式音频。
"""
import asyncio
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
LESSONS = os.path.join(ROOT, "app/src/main/assets/lessons")
WORK = os.path.join(ROOT, "build", "voice-lessons")
OUT = os.path.join(ROOT, "build", "voice3.zip")
ACCENTS = [("us", "en-US-AriaNeural"), ("gb", "en-GB-SoniaNeural")]

EN = re.compile(r"^[A-Za-z][A-Za-z0-9'’\-\.,!? :;]{0,120}$")


def name_of(text, accent):
    key = text.strip().lower()
    return "%s_%08x.ogg" % (accent, zlib.crc32(key.encode("utf-8")) & 0xFFFFFFFF)


def collect():
    texts, seen = [], set()

    def add(s):
        if not s or not isinstance(s, str):
            return
        s = s.strip()
        if not s or not EN.match(s):
            return
        k = s.lower()
        if k in seen:
            return
        seen.add(k)
        texts.append(s)

    for path in sorted(glob.glob(os.path.join(LESSONS, "*.json"))):
        if path.endswith("index.json"):
            continue
        data = json.load(open(path, encoding="utf-8"))
        for u in data.get("units", []):
            for line in u.get("dialogue", []):
                add(line.get("en"))
            for k in u.get("key", []):
                add(k.get("en"))
        for t in data.get("topics", []):
            for ex in t.get("examples", []):
                add(ex.get("en"))
    return texts


def edge_batch(keys, voice, outdir, prefix):
    try:
        import edge_tts
    except Exception as e:
        sys.exit("edge-tts 不可用: %r" % (e,))

    print("[edge] %s 合成 %d 条 ..." % (voice, len(keys)), flush=True)
    sem = asyncio.Semaphore(8)
    ok = [False] * len(keys)

    async def one(i, text):
        async with sem:
            path = os.path.join(outdir, "%s%05d.mp3" % (prefix, i))
            for attempt in range(4):
                try:
                    await edge_tts.Communicate(text, voice).save(path)
                    if os.path.isfile(path) and os.path.getsize(path) > 400:
                        ok[i] = True
                        return
                except Exception:
                    pass
                await asyncio.sleep(0.6 + attempt * 1.2)

    async def run():
        tasks = [one(i, t) for i, t in enumerate(keys)]
        step = 600
        for s in range(0, len(tasks), step):
            await asyncio.gather(*tasks[s:s + step])
            print("   ...%d/%d" % (min(s + step, len(tasks)), len(tasks)), flush=True)

    asyncio.run(run())
    mapping = [(keys[i], os.path.join(outdir, "%s%05d.mp3" % (prefix, i)))
               for i in range(len(keys)) if ok[i]]
    print("[edge] %s 成功 %d / %d" % (voice, len(mapping), len(keys)), flush=True)
    return mapping


def encode(mapping, accent, oggdir):
    n = 0
    for i, (text, src) in enumerate(mapping):
        dst = os.path.join(oggdir, name_of(text, accent))
        if os.path.isfile(dst) and os.path.getsize(dst) > 200:
            n += 1
            continue
        try:
            subprocess.run(
                ["ffmpeg", "-y", "-loglevel", "error", "-i", src,
                 "-c:a", "libopus", "-b:a", "24k", "-ar", "24000", "-ac", "1", dst],
                check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=60)
            n += 1
        except Exception:
            pass
        if i and i % 200 == 0:
            print("   转码", i, flush=True)
    return n


def main():
    keys = collect()
    if not keys:
        sys.exit("lessons 目录里没有收集到句子")
    print("课文句子:", len(keys), flush=True)

    shutil.rmtree(WORK, ignore_errors=True)
    ogg = os.path.join(WORK, "ogg")
    os.makedirs(ogg, exist_ok=True)

    total = 0
    for accent, voice in ACCENTS:
        mp3 = os.path.join(WORK, accent)
        os.makedirs(mp3, exist_ok=True)
        mapping = edge_batch(keys, voice, mp3, accent)
        total += encode(mapping, accent, ogg)

    if total == 0:
        sys.exit("转码全部失败")

    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_STORED) as z:
        for f in sorted(os.listdir(ogg)):
            z.write(os.path.join(ogg, f), f)
    print("voice3.zip: %d 条, %.1f MB" % (total, os.path.getsize(OUT) / 1048576.0), flush=True)


if __name__ == "__main__":
    main()
