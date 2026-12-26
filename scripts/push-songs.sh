#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/../env.sh"
if (( $# == 0 )); then echo '用法: bash scripts/push-songs.sh 曲包文件夹 [更多文件夹...]'; exit 1; fi
dest=/sdcard/Android/data/dev.taiko.app/files/Songs
adb shell mkdir -p "$dest"
for folder in "$@"; do
  test -d "$folder"
  adb push --sync "${folder%/}" "$dest/"
done
echo '请在 Taiko 曲库点击刷新。'
