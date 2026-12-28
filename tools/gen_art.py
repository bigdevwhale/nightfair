"""Generates the fair's pictures with the Codex CLI image tool.

Codex saves images into ~/.codex/generated_images/<session>/; the image of the session named in
the run's output is copied to art/raw/<id>.png. Present files are skipped.

    python tools/gen_art.py               # everything missing
    python tools/gen_art.py tents pets    # only these
"""
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "art" / "raw"
GEN = Path.home() / ".codex" / "generated_images"

HEAD = "Use your image generation tool to create ONE image. Do nothing else (no file copying, no code).\n\n"

STYLE = (
    "Style: a hand-painted gouache illustration in the spirit of an old travelling-fair poster and a vintage storybook print, "
    "fine detail, soft believable light: warm lantern light against a deep muted night blue. "
    "Muted faded palette (night blue, dusty teal, ochre, brick red, cream, warm greys), like an old lithograph. "
    "Not neon, not candy colours, not glossy 3D, no decorative swirls, no sun rays, no text, no letters, no logos, no numbers."
)

SHEET = (
    "Layout: {cols} columns x {rows} rows of equal cells on a flat solid pure magenta (#FF00FF) background. "
    "One subject per cell, centered, whole, with clear margin; nothing touches the cell borders. "
    "No shadows on the background, no grid lines, no text."
)

NOFACE = "NO faces, NO eyes, NO mouths on any object."

JOBS = {
    "bg_night": """Image: a portrait 2:3 background for the home screen of a cozy puzzle game: an EMPTY fairground square at night, seen from slightly above, ready for tents to be placed on it.
{style}
A wide trodden meadow with a few cobbled paths that meet at a small round centre; strings of warm paper lanterns hang high across the top of the picture between tall poles; at the very back a dark line of rooftops of a small old town and a hill; a large calm night sky with a few stars and a pale full moon in the upper left.
The ground area (lower 70% of the picture) is EMPTY: no tents, no stalls, no booths, no carousels, no wagons, no people, no animals. Only grass, paths, a few low lantern posts at the edges, a little scattered straw.
Calm, uncluttered, inviting. No text.""",
    "bg_day": """Image: a portrait 2:3 background: the SAME kind of EMPTY fairground square as a calm morning picture: a wide trodden meadow with cobbled paths meeting at a small round centre, strings of unlit paper lanterns high across the top between tall poles, a line of old town rooftops and a hill at the back, a pale morning sky with soft clouds.
{style}
Morning light instead of night: pale cream and dusty blue sky, soft long shadows. The ground area (lower 70%) is EMPTY: no tents, no stalls, no wagons, no people, no animals. Calm, uncluttered. No text.""",
    "tents": """Image: a sprite sheet of 8 different small fair booths and tents for a cozy puzzle game, each seen from the front at the same slight top-down angle, all at the same scale.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ No people, no animals, no signs with writing (blank signboards are fine).
Booths, left to right, top to bottom:
1 a caramel and toffee stall: a small striped awning in faded red and cream, a counter with jars and trays of sweets, a copper pot;
2 a shooting gallery booth: a wooden booth with a dark back wall where rows of small paper lanterns hang as targets, a counter with a little cork rifle lying on it;
3 a balloon seller's stand: a cart with a big bunch of round balloons in muted colours tied above it;
4 a hall of mirrors: a small wooden pavilion with a pointed roof and an arched entrance framed by tall oval mirrors;
5 a fair wagon: an old wooden caravan wagon with big wheels and a rounded roof, ready to be packed;
6 an electrician's booth: a wooden shed with a brass dynamo, cables and coils of garlands with unlit bulbs;
7 a fortune-teller's tent: a round tent in deep plum and gold with a draped entrance and a small round table with a crystal ball inside;
8 a flag-weaver's tent: a tent with a loom inside and many small pennant flags hanging on strings, some unfinished.""",
    "pets": """Image: a sprite sheet of 12 small magical creatures, the pets of a cozy puzzle game set at a travelling night fair. They are fair prizes that came alive at midnight.
{style}
""" + SHEET.format(cols=4, rows=3) + """
Each creature sits facing three-quarters to the right, calm and friendly, with small kind eyes (not huge anime eyes), all at the same scale. Each has exactly the legs, wings and tail named, nothing extra.
Creatures, left to right, top to bottom:
1 a little dragon made of pink-cream cotton candy, two small wings, four legs;
2 a moon rabbit: a small pale silver-white rabbit with a faint glow and a tiny crescent mark on its forehead;
3 a lantern moth: a round fluffy moth with soft amber wings that glow like a paper lantern;
4 a carousel pony: a small wooden painted carousel horse come alive, cream with a faded red saddle and gilded mane, four legs, a brass pole stub on its back;
5 a balloon jellyfish: a round floating creature like a pale blue balloon with short soft ribbon tentacles;
6 a mirror cat: a slim cat whose fur is silvery like an old mirror, with a soft reflected shimmer;
7 a shadow puppy: a small puppy cut out of black paper like a shadow-theatre puppet, with thin rods on its paws;
8 a confetti parrot: a small round parrot whose feathers are speckled like confetti in muted colours;
9 a fire ferret: a slim ochre-red ferret juggling three tiny glowing sparks;
10 a caramel snail: a snail with a shiny caramel shell spiral and a cream body;
11 a ticket mouse: a small grey mouse wearing a tiny conductor's cap, holding a rolled paper ticket;
12 a toy-soldier hedgehog: a tiny hedgehog wearing a toy drummer's jacket with a little drum.""",
    "sweets": """Image: a sprite sheet of 8 game pieces for a match-three game at a caramel stall, seen straight from the front, all the same size and each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ Each piece must be instantly recognisable by its SHAPE alone (for colour-blind players) and by a distinct muted colour.
Pieces, left to right, top to bottom:
1 a red toffee apple on a stick (round);
2 a yellow-ochre lemon drop (oval, faceted);
3 a sage-green mint humbug (pillow square with stripes);
4 a dusty-blue sugar star (five-pointed star);
5 a plum-purple wrapped bonbon (twisted wrapper ends, wide);
6 a cream marshmallow heart (heart shape);
7 a small wooden crate with iron corners (an obstacle);
8 a square slab of dark chocolate (an obstacle).""",
    "lanterns": """Image: a sprite sheet of 8 round targets for a bubble-shooter game at a fair shooting gallery, seen straight from the front, all perfectly round and the same size, each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ Each is a round paper lantern seen from the front with a soft inner glow; each must be distinguishable by a distinct inner pattern too (for colour-blind players).
Left to right, top to bottom:
1 brick-red lantern with horizontal ribs;
2 ochre-gold lantern with a sun-dot pattern;
3 sage-green lantern with a leaf pattern;
4 dusty-blue lantern with a wave pattern;
5 plum lantern with a star pattern;
6 cream lantern with a crescent pattern;
7 a round grey stone (an obstacle, no glow);
8 a round lantern made of frosted ice-blue glass (an obstacle).""",
    "balloons": """Image: a sprite sheet of 12 balloon stages for a merge game, each one bigger and grander than the last, all drawn to FIT their cell (so each fills its cell similarly), seen from the front.
{style}
""" + SHEET.format(cols=4, rows=3) + """
""" + NOFACE + """
Left to right, top to bottom:
1 one small round red balloon on a string;
2 one ochre balloon with a ribbon bow;
3 two balloons tied together, green and blue;
4 a bunch of three balloons in plum, cream and red;
5 a big striped round balloon;
6 a heart-shaped balloon;
7 a balloon shaped like a fish;
8 a balloon shaped like a star;
9 a small hot-air balloon with a wicker basket;
10 a striped hot-air balloon with a bigger basket and sandbags;
11 a grand hot-air balloon with tassels and pennants;
12 a small old airship with a gondola and a propeller.""",
    "mirrors": """Image: a sprite sheet of 8 square game tiles for a puzzle in a hall of mirrors, seen STRAIGHT FROM ABOVE (top-down), each tile filling its cell.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """
Left to right, top to bottom:
1 a square wooden floor tile, warm old parquet;
2 a dark velvet curtain wall block seen from above, deep plum with gold trim;
3 a small heavy wooden crate seen from above;
4 a free-standing mirror seen from above: a thin silver mirror plate on a brass stand, set DIAGONALLY from the bottom-left corner to the top-right corner of the cell;
5 a brass moon lantern seen from above, glowing pale silver (the light source);
6 a dim, unlit crystal on a small stone pedestal seen from above;
7 the same crystal brightly lit, glowing pale silver-blue;
8 a round brass floor plate (a target spot).""",
    "guests": """Image: a sprite sheet of 8 magical guests visiting a travelling night fair, for a cozy puzzle game. Each is shown from the waist up, facing the viewer, friendly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
Every figure has exactly two arms and two hands, clearly visible, nothing extra.
Guests, left to right, top to bottom:
1 an old gnome clockmaker with a magnifier on his forehead;
2 a tall thin lamplighter with a long pole and a top hat;
3 a big gentle troll postman with a satchel;
4 a lady made of evening fog in a pale shawl, slightly translucent;
5 a bear in a waistcoat with a pocket watch;
6 a little girl in a moth-wing cloak;
7 a stout baker woman with flour on her apron;
8 a sleepy owl-headed night watchman in a coat with a lantern.""",
    "icon": """Image: a square app icon picture: a single small striped fair tent in faded red and cream with a warm glowing entrance and one string of paper lanterns, under a deep muted night-blue sky with a pale moon.
{style}
One subject, centered, simple and readable at small size, generous empty margin around the tent (the icon will be cropped to a circle). No text.""",
}


BACK = """Image: a portrait 2:3 background for a puzzle game screen at a travelling night fair: {scene}
{style}
The CENTRE of the picture (the middle 70% of the height) must be calm and fairly plain, darker and low in detail: a game board will cover it. Interesting details only along the top and bottom edges and at the sides.
No people, no animals, no text, no letters."""

BACKS = {
    "caramel_0": "the inside of a caramel stall at night: copper pots, jars of toffee on shelves along the top, a warm lamp, a wooden counter along the bottom",
    "caramel_1": "a sweet shop counter by a frosty window at night, snow outside the window at the top, trays of sweets along the bottom",
    "caramel_2": "a candy-apple stand under a striped awning on a rainy night: rain drips from the awning edge at the top, wet cobbles shine at the bottom",
    "caramel_3": "a confectioner's back room: sugar moulds and wooden spoons hanging along the top, sacks of sugar and a stove glow at the bottom",
    "gallery_0": "the back wall of an old shooting gallery booth: rows of unlit paper lanterns hang along the top, a worn wooden counter along the bottom",
    "gallery_1": "a long wooden pier at night with strings of paper lanterns along the top and dark calm water with reflections at the bottom",
    "gallery_2": "a quiet courtyard garden at night hung with many paper lanterns among dark branches at the top, a stone path at the bottom",
    "gallery_3": "an old open-air gallery under a starry sky: a wooden beam with hooks along the top, a straw-covered floor at the bottom",
    "balloons_0": "a meadow at dusk: a soft fading sky, a few tiny hot-air balloons far away near the top, tall grass at the bottom",
    "balloons_1": "rooftops and chimneys of an old town at the bottom, a big calm evening sky with soft clouds above",
    "balloons_2": "high above a sea of clouds at sunset, faded peach and lilac light, a tiny distant balloon at the top corner",
    "balloons_3": "a deep night sky with a big pale moon at the top, a faint distant airship, dark hills at the bottom",
    "mirrors_0": "inside a hall of mirrors: gilded oval mirror frames along the top and sides reflecting candle light, a dark polished floor at the bottom",
    "mirrors_1": "backstage of an old theatre: heavy velvet curtains and ropes at the top and sides, worn floorboards at the bottom",
    "mirrors_2": "a glass conservatory at night: iron and glass roof panes with moonlight at the top, potted ferns at the bottom corners",
    "mirrors_3": "a round observatory room at night: a brass telescope and star charts at the top, a patterned rug at the bottom",
    "wagons_0": "a wagon yard at dawn: wooden wheels and harness on a fence at the top, a muddy yard with straw at the bottom",
    "wagons_1": "a country road through soft hills at dusk, a few fair wagons tiny in the distance near the top, a dusty road edge at the bottom",
    "wagons_2": "a riverside camp at night: a small campfire glow and a kettle at the bottom, willow shadows and stars at the top",
    "wagons_3": "a snowy mountain pass at night: snowy peaks and stars at the top, a frosty track with wheel ruts at the bottom",
    "garlands_0": "an electrician's workshop at night: coils of cable and unlit bulbs hanging from hooks along the top, a workbench with a brass dynamo at the bottom",
    "garlands_1": "a village street on a winter night: strings of warm garland bulbs across the top between roofs, snowy cobbles at the bottom",
    "garlands_2": "an old riverside promenade at night: garlands of bulbs reflected in dark water at the bottom, iron lamp posts and a bridge at the top",
    "garlands_3": "the top of a big fair carousel at night: its painted canopy rim with bulbs along the top, dark wooden floor boards at the bottom",
    "fortune_0": "inside a fortune teller's tent: draped plum and gold fabric along the top and sides, a round table with a fringed cloth and candles at the bottom",
    "fortune_1": "a starry night sky full of faint constellations, a thin crescent moon at the top, a dark forest edge at the bottom",
    "fortune_2": "an old library at night: tall shelves of old books at the sides, a reading lamp glow and an hourglass on a desk at the bottom",
    "fortune_3": "a quiet garden pavilion at night: hanging wind chimes and dry herbs at the top, a stone floor with scattered petals at the bottom",
    "flags_0": "inside a weaver's tent: an old wooden loom frame and hanging skeins of yarn at the top, baskets of wool at the bottom",
    "flags_1": "a windy hill at dusk: rows of small pennant flags on strings fluttering across the top, tall grass at the bottom",
    "flags_2": "a dyer's courtyard: long lengths of dyed cloth drying on lines at the top, wooden vats and stone paving at the bottom",
    "flags_3": "the deck of an old sailing boat at night: signal pennants on the rigging at the top, wooden deck planks and coiled rope at the bottom",
}

TOWN = """Image: a portrait 2:3 background for the home screen of a cozy puzzle game: an EMPTY fairground square at night in {town}, seen from slightly above, ready for tents to be placed on it.
{style}
Strings of warm paper lanterns hang high across the top between tall poles; {back}; a large calm night sky.
The ground area (lower 70% of the picture) is EMPTY: no tents, no stalls, no wagons, no carousels, no people, no animals: only {ground}.
Calm, uncluttered, inviting. No text."""

TOWNS = {
    "town_1": ("an old clockmakers' town", "at the back a row of narrow tall houses with a big clock tower", "worn cobblestones with a few paths"),
    "town_2": ("a town of bridges", "at the back stone bridges over a canal and lit windows", "a wide paved square by the canal"),
    "town_3": ("a misty harbour town", "at the back masts of old boats and a lighthouse in soft fog", "wooden boardwalk planks and wet sand"),
    "town_4": ("a village under a mountain", "at the back a big dark mountain with small lit windows dug into its side", "short grass and stony paths"),
    "town_5": ("a town of bell towers", "at the back several bell towers and onion domes against the stars", "a trodden meadow with paths"),
    "town_6": ("a town of glassblowers", "at the back houses with glowing glass workshops and chimneys", "a square of pale paving stones"),
}

SKINS = {
    "sweets_b": """Image: a sprite sheet of 8 game pieces for a match-three game at a winter pastry stall, seen straight from the front, all the same size and each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ Each piece must keep the exact SHAPE given (for colour-blind players):
1 a ROUND red berry tart; 2 an OVAL yellow candied lemon slice; 3 a SQUARE green pistachio marzipan; 4 a STAR-shaped blue iced cookie;
5 a plum-purple sugared plum in a twisted paper WRAPPER (wide); 6 a cream HEART-shaped shortbread; 7 a small tin biscuit box (an obstacle); 8 a square block of dark fudge (an obstacle).""",
    "sweets_c": """Image: a sprite sheet of 8 game pieces for a match-three game at an autumn fruit-candy stall, seen straight from the front, all the same size and each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ Each piece must keep the exact SHAPE given (for colour-blind players):
1 a ROUND glazed red cherry; 2 an OVAL golden pear drop; 3 a SQUARE green apple jelly cube; 4 a STAR-shaped blue plum candy;
5 a purple fig candy in a twisted paper WRAPPER (wide); 6 a cream HEART-shaped nougat; 7 a small wicker basket with a lid (an obstacle); 8 a square slab of brown toffee (an obstacle).""",
    "lanterns_b": """Image: a sprite sheet of 8 round targets for a bubble-shooter game, seen straight from the front, all perfectly round and the same size, each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ Each is a round old GLASS lantern-bauble with a soft inner glow, distinguishable by colour AND by its etched pattern:
1 brick-red with horizontal ribs; 2 ochre-gold with dots; 3 sage-green with leaves; 4 dusty-blue with waves; 5 plum with stars; 6 cream with a crescent;
7 a round grey stone (an obstacle, no glow); 8 a round ball of frosted ice-blue glass (an obstacle).""",
    "lanterns_c": """Image: a sprite sheet of 8 round targets for a bubble-shooter game, seen straight from the front, all perfectly round and the same size, each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ Each is a round lantern made of folded paper PETALS like a flower, with a soft inner glow, distinguishable by colour AND by its centre mark:
1 brick-red with a ring centre; 2 ochre-gold with a dotted centre; 3 sage-green with a leaf centre; 4 dusty-blue with a wave centre; 5 plum with a star centre; 6 cream with a crescent centre;
7 a round grey stone (an obstacle, no glow); 8 a round ball of frosted ice-blue glass (an obstacle).""",
    "mirrors_b": """Image: a sprite sheet of 4 square game tiles seen STRAIGHT FROM ABOVE (top-down), each tile filling its cell.
{style}
""" + SHEET.format(cols=2, rows=2) + """
""" + NOFACE + """
1 a square floor tile of old cream and grey marble; 2 a square block of dark stone wall with a thin gold edge seen from above;
3 a small iron-bound wooden chest seen from above; 4 a square floor tile of old green and cream glazed ceramic.""",
    "mirrors_c": """Image: a sprite sheet of 4 square game tiles seen STRAIGHT FROM ABOVE (top-down), each tile filling its cell.
{style}
""" + SHEET.format(cols=2, rows=2) + """
""" + NOFACE + """
1 a square floor tile of worn red brick in a herringbone pattern; 2 a square block of a dark wooden bookcase top seen from above;
3 a small wicker hamper with a lid seen from above; 4 a square floor tile of deep blue velvet carpet with a faded gold border.""",
}

for k, v in BACKS.items():
    JOBS[f"bg_{k}"] = BACK.replace("{scene}", v)
for k, (town, back, ground) in TOWNS.items():
    JOBS[f"bg_{k}"] = TOWN.replace("{town}", town).replace("{back}", back).replace("{ground}", ground)
JOBS.update(SKINS)

# the fair's own things instead of drawn boxes: paper, wood, brass; textures for the boards; the road map and the prize shelves
UI = {
    "ui_wide": """Image: a LANDSCAPE 3:2 sprite sheet of 4 blank fair objects for the interface of a cozy puzzle game, each shown flat and straight from the front.
{style}
Layout: 1 column x 4 rows of equal wide cells on a flat solid pure magenta (#FF00FF) background. One object per row, centered, filling most of the row's width, whole, with clear margin. No shadows on the background, no grid lines, no text.
""" + NOFACE + """ All objects are BLANK: no writing, no numbers, no symbols on them.
Rows, top to bottom:
1 a long blank paper admission ticket in faded brick red, with a half-round notch cut into the middle of each short end and a thin printed cream border line inside its edge;
2 a long blank strip of aged cream paper with slightly torn edges, pinned at the top centre with one small brass tack;
3 a long blank signboard of dark weathered wood with a thin carved edge, hanging from two short ropes at its top corners;
4 a long thick twisted hemp rope stretched straight across, with small faded triangular pennants (red, ochre, teal, cream) hanging from it.""",
    "ui_round": """Image: a sprite sheet of 4 round blank fair objects for the interface of a cozy puzzle game, seen straight from the front.
{style}
""" + SHEET.format(cols=2, rows=2) + """
""" + NOFACE + """ All are BLANK in the middle: no symbols, no writing.
1 a round token of dark polished wood with a thin brass rim and a plain flat centre;
2 a round token of old warm brass with a raised rim and a plain flat centre;
3 a small round velvet cushion in faded plum with gold piping and four small tassels, seen from the front at a slight angle;
4 a round blank wax seal in deep brick red with an irregular melted edge.""",
    "tiles": """Image: a sprite sheet of 8 SQUARE texture tiles for the game boards of a cozy puzzle game. Each tile COMPLETELY fills its square cell edge to edge, seen straight on, evenly lit, no vignette, no object cast shadows.
{style}
Layout: 4 columns x 2 rows of equal square cells; each cell is entirely filled by its tile. Thin pure magenta (#FF00FF) gaps between the tiles only. No text.
""" + NOFACE + """
Tiles, left to right, top to bottom:
1 one square candy mould seen from above: a shallow square well pressed in old tinned copper, lined with crinkled waxed paper, warm;
2 the same kind of square candy mould, a little darker and cooler in tone;
3 one square wooden pigeonhole compartment seen straight from the front: dark old wood inside, a lighter worn front edge all around;
4 old wagon floor seen from above: three worn wooden planks running across with two small iron nails;
5 the side of a plain light pine crate seen from the front: horizontal boards, a darker board edge all around;
6 dark carved walnut wood grain with a small repeating leaf-and-bead carving, as a frame texture;
7 loose golden straw on a dark wooden floor seen from above;
8 deep night-blue velvet cloth with a very faint small diamond pattern.""",
    "poster": """Image: a portrait 3:4 picture of ONE blank aged playbill poster sheet on a flat solid pure magenta (#FF00FF) background: old cream paper with softly deckled, slightly worn edges, a faint stain or two, and a thin double decorative border printed in faded brick red close to its edge with small corner ornaments. The middle is completely EMPTY.
{style}
The sheet is flat, straight-on, filling most of the picture with clear magenta margin. No shadow on the background. No text, no letters, no pictures inside.""",
    "map": """Image: a portrait 2:3 picture: an old hand-painted travel map of an imaginary countryside, seen from above, filling the whole picture edge to edge, for the "road of the fair" screen of a cozy puzzle game.
{style}
Aged cream parchment tones with gentle watercolour: soft green hills, small dark forests, a winding river with two lakes, a stretch of sea in one corner, mountains at the very top. Calm and not crowded, with plenty of open land in the middle so towns can be placed later.
NO roads, NO towns, NO houses, NO compass rose, NO text, no letters, no labels, no border frame.""",
    "towns": """Image: a sprite sheet of 12 tiny town vignettes to be placed on an old painted map, each a small cluster of a few buildings seen from a slight top-down angle, all at the same scale.
{style}
""" + SHEET.format(cols=4, rows=3) + """
""" + NOFACE + """ No people, no text, no flags with writing.
Left to right, top to bottom:
1 a small village by a ford with a mill wheel; 2 a few narrow houses around a clock tower; 3 houses on stone bridges over a canal;
4 a harbour with a lighthouse and two boats; 5 a village at the foot of a mountain; 6 a cluster of bell towers with onion domes;
7 a town of glassblowers with glowing chimneys; 8 a hill town with an owl-shaped rock; 9 a village of beehives and honey sheds;
10 a town of windmills; 11 a lakeside town with a long pier; 12 a grand old capital with a palace dome and a city wall.""",
    "shelves": """Image: a portrait 2:3 background: the inside of an old fair prize booth at night, seen straight from the front: FOUR long EMPTY wooden prize shelves, one above another, evenly spaced from the top quarter to the bottom, across almost the whole width, against a backdrop of faded plum velvet; a little warm lantern light from above; a striped awning edge at the very top; a wooden counter at the very bottom.
{style}
The shelves are completely EMPTY: no toys, no prizes, no objects on them. No people, no animals, no text.""",
}
JOBS.update(UI)

# the last three tents: garlands (wires and bulbs), the fortune teller (cards), the flag weaver (spools of thread)
TRIO = {
    "bulbs": """Image: a sprite sheet of 8 game pieces for a puzzle about lighting garlands at a travelling night fair, seen straight from the front, all at the same scale, each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """
1 a small old brass dynamo generator with a crank handle and a round brass housing;
2-7 six old-fashioned round glass garland bulbs with a small brass screw cap at the top, each glowing softly from within in a different muted colour: 2 warm amber, 3 brick red, 4 dusty teal, 5 sage green, 6 muted plum, 7 pale cream;
8 a small round porcelain junction box with two brass screws, seen from above.""",
    "cards": """Image: a sprite sheet of 8 fortune-telling cards for a cozy puzzle game, upright, all exactly the same size and shape, each filling its cell evenly, seen straight from the front.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """ No letters, no numbers, no roman numerals, no people.
Each card is aged cream paper with a thin faded gold border and rounded corners, and ONE big simple symbol in the middle, each in its own clear colour so the cards are easy to tell apart at a glance:
1 a golden sun disc; 2 a pale silver crescent moon; 3 a dusty teal eight-pointed star; 4 a brick red rose; 5 an old iron key in dark grey; 6 a sage green leafy branch; 7 a plum coloured goblet; 8 a deep blue sailing ship.""",
    "fortune_ui": """Image: a sprite sheet of 4 objects from a fortune teller's table for a cozy puzzle game, seen straight from the front, all at the same scale.
{style}
""" + SHEET.format(cols=2, rows=2) + """
""" + NOFACE + """ No letters, no numbers.
1 a crystal ball on a small carved brass stand, softly glowing pale blue inside; 2 the back of a fortune-telling card: deep plum with a faded gold pattern of stars and a thin gold border, upright, rounded corners;
3 a short lit candle in a small brass holder; 4 a small brass hourglass with pale sand.""",
    "spools": """Image: a sprite sheet of 8 wooden spools wound with thick wool yarn, for a weaving puzzle game, each seen from the front, all exactly the same size, each filling its cell evenly.
{style}
""" + SHEET.format(cols=4, rows=2) + """
""" + NOFACE + """
Each spool is the same light wooden spool; only the colour of the yarn differs, and the colours must be clearly different from each other:
1 brick red; 2 ochre yellow; 3 dusty teal; 4 sage green; 5 muted plum; 6 cream white; 7 deep night blue; 8 rust orange.""",
    "linen": """Image: ONE square seamless texture filling the whole picture edge to edge: plain undyed linen canvas cloth stretched on a loom, a fine visible weave, soft natural light, evenly lit, no vignette, no objects, no shadows, no text. Muted warm cream and pale grey-beige.""",
    "pin": """Image: ONE long confectioner's rolling pin for a cozy candy-making puzzle game, lying perfectly horizontal, seen straight from above, centred, whole, about 5 times longer than it is thick, filling the width of the picture with a clear margin.
{style}
The background is one flat solid pure magenta (#FF00FF). No shadow on the background, nothing else in the picture, no text.
A thick straight cylinder of warm honey-coloured beech wood with fine straight grain running along it, two slim turned handles of darker walnut at the ends, a narrow brass collar where each handle meets the cylinder. A thin glaze of amber caramel and a dusting of sugar on the middle of the cylinder. """ + NOFACE + """""",
}
JOBS.update(TRIO)


def image_of(output):
    """The image made in the Codex session named in its output (other sessions may draw at the same time)."""
    m = re.search(r"session id:\s*([0-9a-f-]+)", output)
    if not m:
        return None
    pngs = sorted((GEN / m.group(1)).glob("*.png"), key=lambda p: p.stat().st_mtime)
    return pngs[-1] if pngs else None


def run(name, prompt):
    dst = OUT / f"{name}.png"
    if dst.exists():
        print("skip", name)
        return
    r = subprocess.run([shutil.which("codex.cmd") or "codex", "exec", "--skip-git-repo-check", "--sandbox", "read-only", "-"],
                       input=HEAD + prompt.format(style=STYLE), text=True, encoding="utf-8",
                       capture_output=True, cwd=str(ROOT))
    p = image_of(r.stdout + r.stderr)
    if p is None:
        print("FAILED", name, (r.stdout + r.stderr)[-600:], flush=True)
        return
    shutil.copy(p, dst)
    print("ok", name, dst, flush=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    names = sys.argv[1:] or list(JOBS)
    with ThreadPoolExecutor(4) as ex:
        list(ex.map(lambda n: run(n, JOBS[n]), names))


if __name__ == "__main__":
    main()
