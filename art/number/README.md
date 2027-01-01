# The version number in 3D

`scene.html` builds the number out of three layers (blue body, white rim, glossy face) under the sky photo; `update_cover_sky.py` puts it in the cover.

Beside it go `node_modules` (three 0.170), `sky.jpg` (the sky photo, 4096 x 2048) and `back.png` (what `sky()` in `update_cover_sky.py` returns). `glyphs.json` is the outline of each sign of it ("3.1" now), from Chakra Petch Bold.

    node shot.js 2880 v=G      # writes out_v_G.png

The question mark over the questions in Discord is `ask.json`, drawn the same way; `questions_cover.py` puts it in its picture.

    node shot.js 2880 "v=G&word=ask&k=1.5&y=0.02&turn=-.5" "v=W&word=ask&k=1.2&y=0.02&turn=.45"
