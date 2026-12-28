Fonts of TrafficCraft: Highway Signs

These fonts are not covered by the license of the mod. The license of each font is in this folder.

roadgeek_em.ttf, roadgeek_d.ttf
    Roadgeek 2014 (series EM and D) by Sammi De Guzman, https://github.com/sammdot/roadgeek-fonts
    MIT License, see roadgeek_2014.txt

din_1451.ttf
    Based on Alte DIN 1451 Mittelschrift by Peter Wiegel, http://www.peter-wiegel.de
    SIL Open Font License 1.1, see alte_din_1451.txt
    Renamed to "Highway Signs DIN", because modified versions must not use the reserved font name.

russian_road_sign.ttf
    Russian Road Sign by Alexander Sapozhnikov, https://github.com/shoorick/russian-road-sign-font
    CC BY-SA 3.0, https://creativecommons.org/licenses/by-sa/3.0/, see russian_road_sign.txt
    Converted from OpenType (CFF) to TrueType outlines. The modified font is available under the same license.

road_ua.ttf
    Road UA Medium 1.003 by Andriy Konstantynov, https://agentyzmin.github.io/Road-UA-Font/
    CC BY-ND 4.0, https://creativecommons.org/licenses/by-nd/4.0/, see road_ua.txt
    This is the original, unmodified file. The license does not allow modified versions, so never edit this font.

overpass.ttf
    Overpass Bold by the Overpass Project Authors, https://github.com/RedHatOfficial/Overpass
    SIL Open Font License 1.1, see overpass.txt

The versions of these fonts for Minecraft 1.20.1 have modified left side bearings, because it adds them a second time to
the position of each glyph. FreeType (Minecraft 1.20.5 and newer) needs the real side bearings, so don't copy the fonts or
their .json files between these versions.

Sizes for Minecraft 1.20.5 and newer: "size" is the size of the em square, so 7 * unitsPerEm / height of a capital letter
makes capital letters 7 pixels high. "size" * "oversample" is rounded to a whole number. The baseline is always at the
bottom of the capital letters of the default font, so "shift" is not needed.

Never use "reference" for a font with a "ttf" provider, e.g. for a common fallback: all fonts are loaded at the same time, so
several threads would use the same FreeType face, which crashes Minecraft 1.21.1. This is why each font has its own overpass
provider and why "minecraft:default" is not used, resource packs often add a TrueType font to it.
