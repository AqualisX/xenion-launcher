"""Makes ui/Phos.kt: the Phosphor icons (MIT, phosphoricons.com) the app's pages use.
Usage: python3 art/gen_ui_icons.py <folder with @phosphor-icons/core/assets>"""
import re, sys
A = sys.argv[1]
ICONS = """chat-circle-dots:fill smiley-wink:fill sign-out:bold copy:bold user-plus:fill users:fill caret-left:bold caret-right:bold
globe-hemisphere-west:fill hard-drives:fill magnifying-glass:bold plus:bold puzzle-piece:fill pencil-simple:fill export:bold dots-three:bold
trash:fill sun:fill moon-stars:fill clock:fill star-four:fill eye:fill check:bold arrow-right:bold arrows-down-up:bold sliders-horizontal:fill x:bold
cube:fill heart:fill skull:fill play:fill coat-hanger:bold hand-fist:fill bird:fill sparkle:fill flag-banner:fill download-simple:bold folder-open:fill
arrow-clockwise:bold house:fill squares-four:fill microphone:fill sword:fill gift:fill""".split()
out = ['package com.xenoorigin.xenion.ui', '', 'import androidx.compose.foundation.Canvas', 'import androidx.compose.runtime.Composable',
       'import androidx.compose.ui.Modifier', 'import androidx.compose.ui.geometry.Offset', 'import androidx.compose.ui.graphics.Color', 'import androidx.compose.ui.graphics.Path',
       'import androidx.compose.ui.graphics.drawscope.withTransform', 'import androidx.compose.ui.graphics.vector.PathParser', '',
       '/** Made by art/gen_ui_icons.py from Phosphor Icons (MIT), on a 256 unit grid. Each is read the first time it is drawn. */',
       'internal enum class Phos(private val d: String) {']
for e in ICONS:
    n, w = e.split(':')
    s = open(f'{A}/{w}/{n}-{w}.svg').read()
    d = ' '.join(re.findall(r'<path[^>]* d="([^"]+)"', s)) or ' '.join(re.findall(r'd="([^"]+)"', s))
    assert d and '<rect' not in s.replace('<rect width="256" height="256" fill="none"/>', ''), n
    out.append(f'    {n.upper().replace("-", "_")}("{d}"),')
out += ['    ;', '', '    val path: Path by lazy(LazyThreadSafetyMode.NONE) { PathParser().parsePathString(d).toPath() }', '}', '',
        '@Composable', 'internal fun PhosIcon(icon: Phos, color: Color, modifier: Modifier) = Canvas(modifier) {',
        '    val k = size.minDimension / 256f',
        '    withTransform({ translate((size.width - 256f * k) / 2, (size.height - 256f * k) / 2); scale(k, k, Offset.Zero) }) { drawPath(icon.path, color) }', '}', '']
open('app/src/main/kotlin/com/xenoorigin/xenion/ui/Phos.kt', 'w').write('\n'.join(out))
