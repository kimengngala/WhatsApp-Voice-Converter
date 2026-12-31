#!/usr/bin/env python3

import subprocess
import shutil
import sys
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
OUTPUT_DIR = BASE_DIR / "output"

SUPPORTED_FORMATS = {
    ".mp4", ".mkv", ".mov", ".avi",
    ".webm", ".flv", ".3gp", ".mpeg",
    ".mpg", ".m4v"
}


def check_dependencies():
    return all(shutil.which(x) for x in ("ffmpeg", "ffprobe"))


def convert_video(video):
    video = Path(video).expanduser()

    if not video.is_file():
        print("ERROR: Video file not found.")
        return

    if video.suffix.lower() not in SUPPORTED_FORMATS:
        print("ERROR: Unsupported video format.")
        return

    probe = subprocess.run([
        "ffprobe", "-v", "error",
        "-select_streams", "a:0",
        "-show_entries", "stream=codec_name",
        "-of", "csv=p=0", str(video)
    ], capture_output=True, text=True)

    if probe.returncode != 0 or not probe.stdout.strip():
        print("ERROR: No audio stream found.")
        return

    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    output = OUTPUT_DIR / f"{video.stem}_voice.ogg"

    command = [
        "ffmpeg", "-hide_banner", "-y",
        "-i", str(video),
        "-map", "0:a:0", "-vn",
        "-ac", "1", "-ar", "48000",
        "-c:a", "libopus",
        "-b:a", "32k",
        "-vbr", "on",
        "-application", "voip",
        "-compression_level", "10",
        "-map_metadata", "-1",
        str(output)
    ]

    print("\nConverting:", video.name)
    result = subprocess.run(command)

    if result.returncode == 0:
        print("\nSUCCESS!")
        print("Voice file:", output)
        print("Size:", round(output.stat().st_size / 1024, 2), "KB")
    else:
        print("Conversion failed.")


def main():
    print("WHATSAPP VOICE CONVERTER")

    if not check_dependencies():
        print("FFmpeg or FFprobe is missing.")
        return

    video = " ".join(sys.argv[1:]) if len(sys.argv) > 1 else input(
        "Paste video path: "
    ).strip().strip('"')

    if video:
        convert_video(video)


if __name__ == "__main__":
    main()
