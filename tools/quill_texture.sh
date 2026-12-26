#!/usr/bin/env bash
# Original 16x16 model atlas. Each character is one texel. Export with ImageMagick 7.
set -eu
cd "$(dirname "$0")/.."
out=src/main/resources/assets/arcane_repository/textures/item/binding_quill.png
magick xpm:- -strip "PNG24:$out" <<'XPM'
/* XPM */
static char *quill[] = {
"16 16 22 1",
"k c #261d26",
"a c #402832",
"b c #633a32",
"c c #905537",
"d c #b87b49",
"o c #643b2a",
"p c #995626",
"q c #c38336",
"r c #e6ad50",
"s c #ffdb79",
"w c #fff5bf",
"i c #28323c",
"j c #49505a",
"l c #899095",
"t c #08343b",
"u c #0a6266",
"v c #118d83",
"x c #18c0a7",
"y c #52ebc7",
"z c #aeffdf",
"h c #efffff",
". c #151620",
"abaqswryzyxvyzxy",
"bcbprqqphzxuyxvu",
"cdbopppozyvuxvut",
"bcbkkkiiyxutvutt",
"ccaijjlivuutuutt",
"bdakiiikzzxyjhli",
"cdbpssrpyyyxijji",
"bcbqrqpoyxvvkiik",
"acaowrqpxvvuoiio",
"kbaqsrpovuutpqqp",
"swsrprrqtuutqssq",
"rqqpqssrrssrrwrq",
"poppqsrrswwsrssp",
"kjjiprrqsrrsqrqp",
"ixvippqqrqqrpppo",
"kuutoooooppooooo"
};
XPM
