# The version number in 3D

`scene.html` builds "3.0" out of three layers (blue body, white rim, glossy face) under the sky photo; `update_cover_sky.py` puts it in the cover.

Beside it go `node_modules` (three 0.170), `sky.jpg` (the sky photo, 4096 x 2048) and `back.png` (what `sky()` in `update_cover_sky.py` returns). `glyphs.json` is the outline of each sign in Chakra Petch Bold.

    node shot.js 2880 v=G      # writes out_v_G.png
