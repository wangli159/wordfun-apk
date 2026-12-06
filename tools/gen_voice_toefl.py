#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
托福新词专用语音包（voice2.zip）。

为什么单独出一个包：
    主语音包 voice.zip 已经有 1 万多条音频（47 MB）。新增托福词只需要补
    新增的那 3000 多个词，重新合成一遍整包既慢又白费流量。所以这里只合成
    「托福词表里、主包没有的词」，输出 voice2.zip，构建时两个包一起打进 APK。

命名规则与 VoicePack.java 完全一致：<accent>_<crc32(lower(trim(text)))>.ogg
托福词只做美式；用户选英式时 VoicePack.play 会自动回退到美式音频。
"""
import asyncio
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app/src/main/assets")
TOEFL = os.path.join(ASSETS, "textbooks/toefl-wordlist.json")
WORK = os.path.join(ROOT, "build", "voice-toefl")
OUT = os.path.join(ROOT, "build", "voice2.zip")
ACCENT = "us"
VOICE = "en-US-AriaNeural"     # 和主包的美式音色保持一致


def name_of(text):
    key = text.strip().lower()
    return "%s_%08x.ogg" % (ACCENT, zlib.crc32(key.encode("utf-8")) & 0xFFFFFFFF)


def collect():
    data = json.load(open(TOEFL, encoding="utf-8"))
    words, seen = [], set()
    for u in data.get("units", []):
        for w in u.get("words", []):
            en = (w.get("en") or "").strip()
            if not en:
                continue
            k = en.lower()
            if k in seen:
                continue
            seen.add(k)
            words.append(en)
    return words


def edge_batch(keys, outdir):
    try:
        import edge_tts
    except Exception as e:
        sys.exit("edge-tts 不可用: %r" % (e,))

    print("[edge] %s 合成 %d 条 ..." % (VOICE, len(keys)), flush=True)
    sem = asyncio.Semaphore(8)
    ok = [False] * len(keys)

    async def one(i, text):
        async with sem:
            path = os.path.join(outdir, "e%05d.mp3" % i)
            for attempt in range(4):
                try:
                    await edge_tts.Communicate(text, VOICE).save(path)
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
    mapping = [(keys[i], os.path.join(outdir, "e%05d.mp3" % i))
               for i in range(len(keys)) if ok[i]]
    print("[edge] 成功 %d / %d" % (len(mapping), len(keys)), flush=True)
    if len(mapping) < len(keys) * 0.85:
        print("[warn] 缺得有点多，但仍继续打包已有部分", flush=True)
    return mapping


def encode(mapping, oggdir):
    n = 0
    for i, (text, src) in enumerate(mapping):
        dst = os.path.join(oggdir, name_of(text))
        if os.path.isfile(dst) and os.path.getsize(dst) > 200:
            n += 1
            continue
        try:
            subprocess.run(
                ["ffmpeg", "-y", "-loglevel", "error", "-i", src,
                 "-c:a", "libopus", "-b:a", "20k", "-ar", "24000", "-ac", "1", dst],
                check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=60)
            n += 1
        except Exception:
            pass
        if i and i % 500 == 0:
            print("   转码", i, flush=True)
    return n


def main():
    keys = collect()
    print("托福词条:", len(keys), flush=True)
    shutil.rmtree(WORK, ignore_errors=True)
    mp3 = os.path.join(WORK, "mp3")
    ogg = os.path.join(WORK, "ogg")
    os.makedirs(mp3, exist_ok=True)
    os.makedirs(ogg, exist_ok=True)

    mapping = edge_batch(keys, mp3)
    n = encode(mapping, ogg)
    if n == 0:
        sys.exit("转码全部失败")

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_STORED) as z:
        for f in sorted(os.listdir(ogg)):
            z.write(os.path.join(ogg, f), f)
    print("voice2.zip: %d 条, %.1f MB" % (n, os.path.getsize(OUT) / 1048576.0), flush=True)


if __name__ == "__main__":
    main()
