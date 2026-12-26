"""Suggests where to cut a video so that it repeats smoothly.

Usage: python find_loop.py VIDEO...

Compares small grey frames and looks for two moments that look alike, with a clear movement in between. That is
one or more full reps. Prints the file, start and duration in seconds, and a score (lower is smoother).
Needs numpy, and ffmpeg on the PATH.
"""

import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

FPS = 10
WIDTH, HEIGHT = 64, 36
MIN_SECONDS, MAX_SECONDS = 1.5, 7.0
COMPARED_FRAMES = 3  # Comparing a few frames in a row makes sure the movement goes in the same direction.


def read_frames(video):
    command = ["ffmpeg", "-v", "error", "-i", str(video), "-vf", f"fps={FPS},scale={WIDTH}:{HEIGHT},format=gray"]
    raw = subprocess.run([*command, "-f", "rawvideo", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.uint8).reshape(-1, HEIGHT * WIDTH).astype(np.float32)


def find_loop(video):
    frames = read_frames(video)
    count = len(frames)
    # difference[i, j]: how different the pictures at i and j are
    difference = np.stack([np.sqrt(((frames - frame) ** 2).mean(axis=1)) for frame in frames])
    candidates = []
    for start in range(count):
        last = min(count - COMPARED_FRAMES, start + int(MAX_SECONDS * FPS))
        for end in range(start + int(MIN_SECONDS * FPS), last + 1):
            seam = np.mean([difference[start + k, end + k] for k in range(COMPARED_FRAMES)])
            movement = difference[start, start:end].max()
            candidates.append((start, end, seam, movement))
    if not candidates:
        return None
    # Skip parts where hardly anything happens.
    enough = 0.5 * np.percentile([c[3] for c in candidates], 75)
    start, end, seam, movement = min(
        (c for c in candidates if c[3] >= enough), key=lambda c: c[2] / c[3] + 0.01 * (c[1] - c[0]) / FPS
    )
    return start / FPS, (end - start) / FPS, seam / movement


def main():
    videos = [Path(argument) for argument in sys.argv[1:]]
    with ThreadPoolExecutor(4) as pool:
        for video, loop in zip(videos, pool.map(find_loop, videos)):
            print(video.stem, *(f"{value:.2f}" for value in loop) if loop else ["none"])


if __name__ == "__main__":
    main()
