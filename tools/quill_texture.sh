#!/usr/bin/env bash
# Export the transparent Binding Quill artwork with ImageMagick 7.
set -eu
cd "$(dirname "$0")/.."
out=src/main/resources/assets/arcane_repository/textures/item/binding_quill.png
# Binary alpha keeps extruded edges crisp. Move the shaft onto the sample
# diagonal so it stays visible even in a 16-pixel hotbar slot.
magick docs/images/JadeQuill.png -filter Box -resize 128x128 \
  -channel A -threshold 45% +channel -background black -alpha background \
  -gravity West -chop 3x0 -background none -extent 128x128 -strip "PNG32:$out"
