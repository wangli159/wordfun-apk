#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生成「短语拼接包」voice4.zip。

为什么需要它：
    语法题里有不少句子是运行时拼出来的（比如用你导入的词生成 "It is an apple."），
    整句音频不可能提前全部合成。于是把**功能词 + 常用句子骨架**单独合成一小包，
    App 端就能把一句话拆成「it is an」+「apple」逐段播放，永远不会没声音。

包内只放 voice.zip 里还没有的文本，体积很小（约 1MB）。
命名规则与 voice.zip 完全一致：<us|gb>_<crc32(小写文本)>.mp3
"""
import asyncio
import os
import re
import sys
import zipfile
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN_ZIP = os.path.join(ROOT, "app", "src", "main", "assets", "voice.zip")
OUT_ZIP = os.path.join(ROOT, "build", "voice4.zip")
WORK = os.path.join(ROOT, "build", "voiceframes")

SINGLES = """
an and or but to of in on at for with from by about my your his her its our their me him us them
am are was were be been not very what where who when why how this that these those here there yes no
please sorry thanks hello hi bye good morning afternoon evening today tomorrow yesterday now then always
usually often sometimes never all some any many much more most one two three four five six seven eight
nine ten do does did can will would should may must have has had i you he she it we they
don't doesn't didn't can't won't let's i'm it's that's what's he's she's they're isn't aren't
""".split()

FRAMES = """
it is a|it is an|it is the|this is a|this is an|this is the|there is a|there is an|there are
i am a|i am an|he is a|she is a|they are|we are|you are|do you|can you|is it|are they
what is|where is|how many|how old|look at the|listen to the|thank you|excuse me
good morning|good afternoon|good evening|good night|see you|come here|go there|very good
let us|i like|i have|i can|i want|my name is|nice to meet you|how are you|what color|what time
in the|on the|at the|to the|of the|a lot of|would you like|i would like|can i|may i
here you are|you are welcome|i am sorry|how much|how old are you|what about you
i don't|i can't|i'm fine|it is not|i am not|do not|does not|did not
""".split("|")

EDGE = {"us": "en-US-AriaNeural", "gb": "en-GB-SoniaNeural"}


def texts():
    out, seen = [], set()
    for t in list(SINGLES) + list(FRAMES):
        t = t.strip()
        if not t or t in seen:
            continue
        seen.add(t)
        out.append(t)
    return out


def stem_of(text, accent):
    key = text.strip().lower()
    return "%s_%08x" % (accent, zlib.crc32(key.encode("utf-8")) & 0xFFFFFFFF)


def name_of(text, accent):
    return stem_of(text, accent) + ".mp3"


def existing(names):
    if not os.path.isfile(MAIN_ZIP):
        return set()
    try:
        return set(zipfile.ZipFile(MAIN_ZIP).namelist())
    except Exception:
        return set()


async def synth(accent, items, outdir):
    import edge_tts
    voice = EDGE[accent]
    sem = asyncio.Semaphore(6)
    ok = []

    async def one(text):
        async with sem:
            path = os.path.join(outdir, name_of(text, accent))
            for attempt in range(3):
                try:
                    await edge_tts.Communicate(text, voice).save(path)
                    if os.path.isfile(path) and os.path.getsize(path) > 400:
                        ok.append(text)
                        return
                except Exception:
                    pass
                await asyncio.sleep(0.6 + attempt)

    for i in range(0, len(items), 40):
        await asyncio.gather(*[one(t) for t in items[i:i + 40]])
        print("  %s %d/%d" % (accent, min(i + 40, len(items)), len(items)), flush=True)
    return ok


def main():
    os.makedirs(WORK, exist_ok=True)
    have = existing(None)
    items = texts()
    todo = [t for t in items
            if not (stem_of(t, "us") + ".ogg" in have and stem_of(t, "gb") + ".ogg" in have)]
    if not todo:
        print("voice.zip 已覆盖全部文本，无需新包")
        return
    print("需要合成 %d 条（清单共 %d 条）" % (len(todo), len(items)))

    total = 0
    for accent in ("us", "gb"):
        got = asyncio.run(synth(accent, todo, WORK))
        total += len(got)
        print(accent, "成功", len(got), "/", len(todo))

    os.makedirs(os.path.dirname(OUT_ZIP), exist_ok=True)
    files = sorted(f for f in os.listdir(WORK) if f.endswith(".mp3"))
    with zipfile.ZipFile(OUT_ZIP, "w", zipfile.ZIP_STORED) as z:
        for f in files:
            z.write(os.path.join(WORK, f), f)
    print("[OK] %s  条数=%d  大小=%.2f MB" % (OUT_ZIP, len(files),
                                              os.path.getsize(OUT_ZIP) / 1048576.0))


if __name__ == "__main__":
    main()
