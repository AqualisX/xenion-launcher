"""The in-game icons: picked from Phosphor Icons (https://phosphoricons.com, MIT, see app/src/main/assets/licenses/MIT-phosphor.txt).

  npm pack @phosphor-icons/core && tar xzf phosphor-icons-core-*.tgz
  python3 art/gen_icons.py <package folder>

Writes their shapes for the app (engine/Ph.kt) and the few the pause screen needs as one picture for the game.
"""
import os, re, subprocess, sys, tempfile
TMP = os.path.join(tempfile.gettempdir(), 'fenix-icons.svg')
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
SRC = os.path.join(sys.argv[1], 'assets/duotone')

# what a mod or a button is called here : the icon
ICONS = dict(
    fps='gauge', fps_cap='speedometer', ping='cell-signal-full', cps='mouse-left-click', keystrokes='keyboard', coords='map-pin',
    direction='compass', armor='shield', potions='flask', clock='clock', biome='tree', speed='sneaker-move', day='calendar-dots',
    session='hourglass-medium', items='backpack', lyrics='microphone-stage', pack_display='stack', combo='fire', auto_gg='handshake',
    reach='ruler', hitbox='bounding-box', wtap='arrow-fat-lines-up', low_hp='heartbeat',
    fullbright='lightbulb', crosshair='crosshair', outline='cube', motion_blur='wind', low_fire='campfire', no_hurt_cam='vibrate',
    cape='coat-hanger', gloves='hand-fist', kill_effect='skull', hit_color='palette', item_physics='arrow-line-down', sword_trail='sword',
    hand_sway='hand-waving', aura='sparkle', music_hud='waveform', time_changer='clock-clockwise',
    clear_weather='cloud-sun', zoom='magnifying-glass-plus', freelook='eye', waypoints='flag-banner', badge='star-four', emotes='smiley',
    title_screen='house', arrival='door-open', pause_menu='pause', toggle_sprint='person-simple-run', chat_time='chat-text',
    hide_scoreboard='eye-slash', bigger_gui='arrows-out', own_name='identification-badge', shulker_preview='treasure-chest',
    fight_replay='film-strip', boost='rocket-launch', dynamic_fps='leaf', steady_fps='pulse', particle_limit='snowflake', music='music-notes',
    # the menu and the buttons on the screen
    home='squares-four', mods='puzzle-piece', controls='game-controller', screen='monitor', camera='camera', chat='chat-circle-dots',
    pointer='cursor', log='terminal-window', debug='bug', key='command', quit='sign-out', settings='gear-six', undo='arrow-counter-clockwise',
    play='play', close='x', heart='heart', back='caret-left', next='caret-right', plus='plus', minus='minus', move='arrows-out-cardinal',
    mirror='flip-horizontal', check='check', heat='thermometer-simple', sliders='sliders-horizontal', search='magnifying-glass', hide_hud='frame-corners',
    jump='arrow-fat-up', sneak='arrow-fat-down', attack='sword', use='hand-tap', bag='backpack', drop='tray-arrow-down', view='video-camera',
    swap='arrows-left-right', players='users-three', more='dots-three-circle', up='caret-up', down='caret-down', show='eye', battery='battery-high', voice='microphone',
    # the button editor: what a new button can do
    pick='eyedropper', command='terminal', hotbar='grid-nine', edit='pencil-simple', remove='trash', hold='lock-simple', in_menus='app-window', fight='sword',
    # the pause screen
    options='sliders-horizontal', world='globe-hemisphere-west', host='broadcast', report='flag', trophy='trophy', stats='chart-bar', discord='discord-logo',
)
# in the game's picture, left to right (see the numbers in Glass.java)
# a waypoint's own icon (solid, so it reads when it is small); the last one is set by the game where you die
WAYPOINTS = dict(pin='map-pin', flag='flag', home='house', bed='bed', chest='treasure-chest', mine='hammer', farm='plant', animals='cow', tree='tree',
                 water='anchor', castle='castle-turret', battle='sword', portal='door-open', star='star', death='skull')
GAME = ['play', 'options', 'world', 'host', 'report', 'trophy', 'stats', 'settings', 'waypoints', 'discord', 'quit']


class Curves:
    """Writes a shape with straight lines and curves only: Android's own reader draws spikes at some of the arcs."""
    def __init__(self): self.out = []
    def put(self, c, *pts): self.out.append(c + ' '.join(f'{v:.2f}'.rstrip('0').rstrip('.') for p in pts for v in p))
    def moveTo(self, p): self.put('M', p)
    def lineTo(self, p): self.put('L', p)
    def curveTo(self, *p): self.put('C', *p)
    def qCurveTo(self, *p): self.put('Q', *p)
    def closePath(self): self.out.append('Z')
    def endPath(self): pass


def smooth(d):
    from fontTools.svgLib.path import parse_path
    pen = Curves()
    if d: parse_path(d, pen)
    return ''.join(pen.out)


PLAIN = {'plus', 'minus', 'x'}
LINE = {'caret-left', 'caret-right'}  # closed triangles in this set: take the open ones


def paths(name):
    svg = open(f'{SRC}/../regular/{name}.svg' if name in LINE else f'{SRC}/{name}-duotone.svg').read()
    soft, main = [], []
    for tag in re.findall(r'<path [^>]*>', svg):
        d = re.search(r' d="([^"]+)"', tag).group(1)
        # an arrow or a sign is just its line
        if 'opacity' not in tag or name not in PLAIN: (soft if 'opacity' in tag else main).append(d)
    assert main, name
    return smooth(' '.join(soft)), smooth(' '.join(main))


used = sorted(set(ICONS.values()))
out = ['package com.xenoorigin.xenion.engine', '',
       '/** Made by art/gen_icons.py from Phosphor Icons (MIT): what each icon is called, and its soft and its clear shape on a 256 grid. */',
       'internal object Ph {', '    private val NAMES = mapOf(']
out += [f'        "{k}" to "{v}",' for k, v in ICONS.items()]
out += ['    )', '    fun has(key: String) = key in NAMES', '    fun shape(key: String): Pair<String, String> = when (NAMES[key]) {']
for n in used:
    s, m = paths(n)
    out.append(f'        "{n}" -> "{s}" to "{m}"')
out += ['        else -> "" to "M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Z"', '    }', '}', '']
open(f'{ROOT}/app/src/main/kotlin/com/xenoorigin/xenion/engine/Ph.kt', 'w').write('\n'.join(out))
lic = open(os.path.join(sys.argv[1], 'LICENSE')).read()
open(f'{ROOT}/app/src/main/assets/licenses/MIT-phosphor.txt', 'w').write('Phosphor Icons, https://phosphoricons.com\n\n' + lic)

# the game's: white, 64 px each, side by side
S = 64
svg = []
for i, k in enumerate(GAME):
    s, m = paths(ICONS[k])
    svg.append(f'<g transform="translate({i*S},0) scale({S/256})" fill="#fff">' + (f'<path d="{s}" opacity="0.3"/>' if s else '') + f'<path d="{m}"/></g>')
MOD = f'{ROOT}/client-mod/src/main/resources/assets/xenion-client'
def shot(w, to): return ("const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage({viewport:{width:%d,height:%d}});"
      "await p.setContent('<style>body{margin:0}svg{display:block}</style>'+require('fs').readFileSync(%r,'utf8'));"
      "await p.screenshot({path:%r,omitBackground:true});await b.close()})()") % (w, S, TMP, to)
def sheet(svg, n, name):
    open(TMP, 'w').write(f'<svg xmlns="http://www.w3.org/2000/svg" width="{S*n}" height="{S}">{svg}</svg>')
    subprocess.run(['node', '-e', shot(S*n, f'{MOD}/textures/gui/{name}.png')], check=True)
    open(f'{MOD}/textures/gui/{name}.png.mcmeta', 'w').write('{ "texture": { "blur": true } }\n')
sheet(''.join(svg), len(GAME), 'icons')

# the waypoints': the same solid shapes for the app and the game, in this order
solid = {k: smooth(' '.join(re.findall(r'<path[^>]* d="([^"]+)"', open(f'{SRC}/../fill/{v}-fill.svg').read()))) for k, v in WAYPOINTS.items()}
assert all(solid.values())
sheet(''.join(f'<g transform="translate({i*S},0) scale({S/256})" fill="#fff"><path d="{d}"/></g>' for i, d in enumerate(solid.values())), len(solid), 'waypoints')
open(f'{ROOT}/app/src/main/kotlin/com/xenoorigin/xenion/engine/WaypointIcons.kt', 'w').write('\n'.join(
    ['package com.xenoorigin.xenion.engine', '', '/** Made by art/gen_icons.py from Phosphor Icons (MIT): a waypoint\'s icons, on a 256 grid. The game has the same ones in the same order. */',
     'internal object WaypointIcons {', '    val SHAPES: Map<String, String> = linkedMapOf('] + [f'        "{k}" to "{d}",' for k, d in solid.items()] + ['    )', '}', '']))
open(f'{MOD}/licenses_phosphor.txt', 'w').write('Phosphor Icons, https://phosphoricons.com\n\n' + lic)
print(len(used), 'icons')
