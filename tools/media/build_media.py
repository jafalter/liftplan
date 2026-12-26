"""Creates the exercise media, the catalogue and MEDIA_LICENSES.md from the original sources.

Usage: python build_media.py [--cache FOLDER] [--force]

Reads videos.csv and drawings.csv next to this script. Originals are downloaded once into the cache folder
(media-raw by default, about 700 MB). Existing output is kept unless --force is given.
Needs ffmpeg with libx264 and libwebp on the PATH.
"""

import argparse
import csv
import json
import subprocess
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).parent
ROOT = HERE.parent.parent
OUTPUT = ROOT / "app/src/main/assets/exercises"

WGER_API = "https://wger.de/api/v2/video/{}/?format=json"
WGER_CC_BY_SA_4 = 2
EVERKINETIC_COMMIT = "446bb9a3d0c3beb6b84f7c9d77dfc8af707a2ab6"
EVERKINETIC_RAW = f"https://raw.githubusercontent.com/everkinetic/data/{EVERKINETIC_COMMIT}/"
EVERKINETIC_PAGE = f"https://github.com/everkinetic/data/blob/{EVERKINETIC_COMMIT}/"

VIDEO_CHANGES = "cut to a loop, sound removed, scaled to 480p, compressed"
DRAWING_CHANGES = "scaled down, converted to WebP"


def read_table(name):
    with open(HERE / name, encoding="utf-8", newline="") as file:
        return list(csv.DictReader(file, delimiter="|"))


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": "exercise-media-build/1.0"})
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def cached(path, url):
    if not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        partial = path.with_suffix(".part")
        partial.write_bytes(fetch(url))
        partial.replace(path)
    return path


def ffmpeg(*arguments):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *map(str, arguments)], check=True)


def entry(row, media_type, files, source, author, changes):
    return {
        "id": row["id"],
        "name": row["name"],
        "aliases": [alias for alias in row["aliases"].split(",") if alias],
        "muscles": row["muscles"].split(","),
        "equipment": row["equipment"].split(","),
        "media": {"type": media_type, "files": files, "source": source, "author": author, "changes": changes},
    }


def build_video(row, cache, force):
    video = row["wger video"]
    details = json.loads(cached(cache / f"wger/{video}.json", WGER_API.format(video)).read_bytes())
    if details["license"] != WGER_CC_BY_SA_4:
        raise ValueError(f"wger video {video} is not CC BY-SA 4.0")
    target = OUTPUT / f"{row['id']}.mp4"
    if force or not target.exists():
        original = cached(cache / f"wger/{video}.mp4", details["video"])
        ffmpeg(
            "-ss", row["start"], "-i", original, "-t", row["duration"], "-an", "-map_metadata", "-1",
            "-vf", "scale=-2:480,fps=30,format=yuv420p", "-c:v", "libx264", "-preset", "slow", "-crf", "26",
            "-movflags", "+faststart", target,
        )
    return entry(row, "video", [target.name], details["video"], details["license_author"], VIDEO_CHANGES)


def build_drawing(row, cache, force):
    # The repository has two image folders, which name the two positions differently.
    path = row["everkinetic image"]
    positions = ["relaxation", "tension"] if path.startswith("dist/") else ["1", "2"]
    files = []
    for index, position in enumerate(positions, start=1):
        target = OUTPUT / f"{row['id']}-{index}.webp"
        if force or not target.exists():
            name = path.format(position)
            original = cached(cache / "everkinetic" / Path(name).name, EVERKINETIC_RAW + name)
            ffmpeg("-i", original, "-map_metadata", "-1", "-vf", "scale=-2:480", "-c:v", "libwebp", "-quality", "60", target)
        files.append(target.name)
    source = EVERKINETIC_PAGE + path.format(positions[0])
    return entry(row, "drawing", files, source, "Everkinetic (Greg Priday)", DRAWING_CHANGES)


def write_licenses(entries):
    lines = [
        "# Media licences",
        "",
        "All exercise videos and drawings in `app/src/main/assets/exercises` are licensed under",
        "[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), both the originals and the",
        "changed versions in this repository. The app's code has its own licence, see [LICENSE](LICENSE).",
        "",
        "This file is written by `tools/media/build_media.py`.",
    ]
    for title, media_type, changes in (
        ("Videos from [wger](https://wger.de)", "video", VIDEO_CHANGES),
        ("Drawings from [Everkinetic](https://github.com/everkinetic/data)", "drawing", DRAWING_CHANGES),
    ):
        lines += ["", f"## {title}", "", f"Changes: {changes}.", "", "| File | Author | Original |", "| --- | --- | --- |"]
        for item in entries:
            media = item["media"]
            if media["type"] == media_type:
                lines += [f"| `{file}` | {media['author']} | [link]({media['source']}) |" for file in media["files"]]
    (ROOT / "MEDIA_LICENSES.md").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--cache", type=Path, default=ROOT / "media-raw")
    parser.add_argument("--force", action="store_true")
    options = parser.parse_args()
    OUTPUT.mkdir(parents=True, exist_ok=True)

    jobs = [(build_video, row) for row in read_table("videos.csv")]
    jobs += [(build_drawing, row) for row in read_table("drawings.csv")]
    with ThreadPoolExecutor(4) as pool:
        entries = list(pool.map(lambda job: job[0](job[1], options.cache, options.force), jobs))
    entries.sort(key=lambda item: item["name"].lower())

    catalogue = json.dumps({"exercises": entries}, ensure_ascii=False, indent=1)
    (OUTPUT / "catalogue.json").write_text(catalogue + "\n", encoding="utf-8", newline="\n")
    write_licenses(entries)

    known = {file for item in entries for file in item["media"]["files"]} | {"catalogue.json"}
    for file in OUTPUT.iterdir():
        if file.name not in known:
            print("not in the catalogue any more, please delete:", file.name)
    size = sum(file.stat().st_size for file in OUTPUT.iterdir()) / 1e6
    print(f"{len(entries)} exercises, {size:.1f} MB")


if __name__ == "__main__":
    main()
