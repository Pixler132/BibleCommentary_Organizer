#!/bin/sh
# Turns book_icon_1024.png into the launcher icon at each density (the same plain round PNGs as the
# owner's Deck Stream app). Run from anywhere: sh android_app/icon/make_mipmaps.sh
set -e
here=$(dirname "$0")
res="$here/../app/src/main/res"
for pair in mdpi:48 hdpi:72 xhdpi:96 xxhdpi:144 xxxhdpi:192; do
    d=${pair%%:*}; s=${pair##*:}
    mkdir -p "$res/mipmap-$d"
    ffmpeg -y -v error -i "$here/book_icon_1024.png" -vf "scale=$s:$s:flags=lanczos" -pix_fmt rgba "$res/mipmap-$d/ic_launcher.png"
    echo "mipmap-$d/ic_launcher.png: ${s}x$s"
done
