package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import fr.courtillon.onimobile.R
import kotlin.math.PI
import kotlin.math.roundToInt

/**
 * ONI's design system, direction v3 (`ds/README.md` names every token and component). Screens read `DS` through the
 * components beside this file; a number written in a screen fails `TokensTest`.
 */
object DS {
    /** A desktop length read at a phone's distance: a quarter larger. Kept for the studio's keycap and slider geometry. */
    const val PHONE = 1.25f

    /** A desktop length in points, at a phone's scale, rounded to a whole dp. */
    fun phone(points: Float): Dp = (points * PHONE).roundToInt().dp

    /**
     * Every colour, by role (direction §2.2–2.3). Surfaces and inks are opaque greys, R = G = B; the accent is the one
     * ivory, a screen state's next step and nothing else. Ratios are WCAG's, checked in `DesignSystemTest`.
     */
    object Colour {
        /** The screen, the canvas under every photo, the panel. */
        val ground = Color(0xFF0D0D0D)
        /** Sheets, cards, menus, the bar's disc and capsule, a pressed row on the ground. */
        val surface = Color(0xFF232323)
        /** A neutral key's face, the close disc, a pressed row on a surface, count pills, the sleeve's body. */
        val control = Color(0xFF383838)
        /** The chosen segment's flat face, the OFF switch's thumb and rim, every slider track. */
        val chosen = Color(0xFF404040)
        /** The ON switch's track only: lit, yet dark enough that its `ink` knob stands 3.6:1 on it. */
        val switchOn = Color(0xFF7A7A7A)
        /** The owner's hollow: the segmented control's well and the switch's slot only. */
        val hollow = Studio.Keys.socket

        /** Titles, values, labels of rows and keys, fills on tracks. */
        val ink = Color(0xFFEDEDED)
        /** Grey lines, control labels, idle glyphs, values at rest, frame numbers. Never on `chosen`. */
        val ink2 = Color(0xFFADADAD)
        /** Disabled glyphs and labels only, always with a reason line in `ink2`; legible, about 4:1 on the ground, still under an enabled ink. */
        val inkOff = Color(0xFF747474)

        /** The one ivory, a print's border and a label's paper, so no key holds a hue foreign to film; near black on it. */
        val accent = Color(0xFFEDE8DD)
        val onAccent = Color(0xFF1A1712)
        /** Warning orange, never on a screen with a photo; red, a destructive confirm only. */
        val warning = Color(0xFFFF9F0A)
        val destructive = Color(0xFFFF6961)

        /** A raised surface's lit top edge; the one inset hairline between groups. */
        val lit = Color(0x1AFFFFFF)
        val hairline = Color(0x14FFFFFF)
        /** A floating surface's shadow, and the scrim under a sheet. */
        val shadow = Color(0x99000000)
        val scrim = Color(0x66000000)
        /** A print's paper border on the roll object. */
        val print = Color(0xFFE6E6E6)
        /** The measuring window's and a print's border white, the photo's black: marks drawn on pictures, not chrome. */
        val white = Color(0xFFFFFFFF)
        val black = Color(0xFF000000)
        /** The film strip's base and its edge print: Preparing's strip, and the editor strip's tiles not yet developed. */
        val filmBase = Color(0xFF24160C)
        val filmInk = Color(0xFFE3A257)
    }

    /** The ramps a parameter's track is drawn in: cold to warm, green to magenta; never on the accent's hue. */
    object Ramp {
        val blue = Color(0xFFA9B4FF)
        val yellow = Color(0xFFFFB46B)
        val green = Color(0xFF8DB894)
        val magenta = Color(0xFFC48DBE)
        val red = Color(0xFFE58A82)
        val cyan = Color(0xFF8CCFD6)
    }

    /** The spacing scale: 4 · 8 · 12 · 16 · 20 · 24 · 32 · 48. */
    object Space {
        val none = 0.dp
        val xs = 4.dp
        val s = 8.dp
        val sm = 12.dp
        val m = 16.dp
        val ml = 20.dp
        val l = 24.dp
        val xl = 32.dp
        val xxl = 48.dp
    }

    /**
     * The spacing equation (direction §2.5), by role. Text sits 20 from the screen edge on the ground and 20 inside a
     * floating surface: the surface 8 off the edge, a row's fill 8 inside it, the row's text 12 inside the fill.
     */
    object Rhythm {
        /** Text from the screen's side on the ground; on its side, 16 plus the cutout. */
        val gutter = Space.ml
        val gutterWide = Space.m
        /** A floating surface from the screen's edge and above the bottom inset. */
        val float = Space.s
        /** A row's fill inside its container, and its text inside the fill. */
        val rowInset = Space.s
        val rowText = Space.sm
        /** A title to its grey line; the grey line to the content. */
        val under = Space.xs
        val content = Space.l
        /** A label to its control. */
        val label = Space.s
        /** Above a section's title, and under it. */
        val section = Space.xl
        val sectionBelow = Space.sm
        /** Keys and pills standing at a screen's foot, above the bottom inset. */
        val keyFoot = Space.m
        /** Between two targets, and a glyph or value beside words. */
        val keys = Space.s
        val inline = Space.s
    }

    /** The hand's sizes (direction §2.5): every target 48, rows 56, a commit 52, bar objects 44, compact keys 40, glyphs 24. */
    object Touch {
        val target = 48.dp
        val row = 56.dp
        val commit = 52.dp
        val bar = 44.dp
        val compact = 40.dp
        val glyph = 24.dp
        val chevron = 20.dp
        /** The margin a screen keeps from the phone's sides. */
        val edge = Rhythm.gutter
        /** How far from a corner a finger still takes it. */
        val reach = target
    }

    /** The radii: 0 the judged photo, 6 tiles, 12, 16, 20 cards and menus, 28 sheets, full keys. */
    object Corner {
        val none = 0.dp
        val tile = 6.dp
        val well = 12.dp
        val band = 16.dp
        val card = 20.dp
        val sheet = 28.dp
        /** A capsule, a pill or a disc: rounded by half its short side whatever its size. */
        val full = RoundedCornerShape(percent = 50)

        /** The corner concentric inside `outer` laid `pad` in: the outer's less the pad, never tighter than a tile's. */
        fun inner(outer: Dp, pad: Dp): Dp = maxOf(outer - pad, tile)
    }

    /** A question over the screen: the scrim under it, its margin past the gutter, its widest. */
    object DialogStyle {
        val width = 560.dp
    }

    object Stroke {
        val hairline = 1.dp
        val emphasis = 2.dp
    }

    /**
     * The type scale (direction §2.4): one family, ONI Sans, on five roles, figures proportional; a pocket's name alone in
     * the display face. No role is clamped but that name; text wraps, it never clips.
     */
    object Type {
        val family = FontFamily(
            Font(R.font.oni_sans_regular, FontWeight.Normal),
            Font(R.font.oni_sans_medium, FontWeight.Medium),
        )
        /** The display face, for a name printed large on its own object: a pocket's. */
        val displayFamily = FontFamily(Font(R.font.oni_sans_expanded_black, FontWeight.Black))
        /** Tabular figures, for live readouts only (values, counters, timers): names and prose keep proportional ones. */
        const val figures = "tnum"
        fun tabular(style: TextStyle): TextStyle = style.copy(fontFeatureSettings = figures)
        /** A role's weight when it stands out: Regular's Medium. */
        val emphasis = FontWeight.Medium

        /** Grey lines, meta, hints, frame numbers; Medium in pills, tags and the open frame's number. */
        val caption = role(family, FontWeight.Normal, 12, 16)
        val captionMedium = role(family, FontWeight.Medium, 12, 16)
        /** Text, control labels, values at rest; Medium for row labels, values off rest, key labels, block heads. */
        val body = role(family, FontWeight.Normal, 15, 22)
        val bodyMedium = role(family, FontWeight.Medium, 15, 22)
        /** Sheet titles, the current roll's name on Home. */
        val title = role(family, FontWeight.Medium, 19, 24)
        /** Screen titles. */
        val headline = role(family, FontWeight.Medium, 23, 28)
        /** A roll's name on its pocket and the count raised after it, sized by the pocket they are printed on. */
        val pocket = role(displayFamily, FontWeight.Black, 34, 38, PocketStyle.nameTracking.em)
        val pocketCount = role(family, FontWeight.Medium, 14, 14)
        /** A pocket's name grows with the system's text no further than this, as the pocket holds no more; nothing else is held back. */
        const val pocketMost = 1.3f

        /** The engine's raw words under Details: data, so set in a monospaced caption. */
        val log = role(FontFamily.Monospace, FontWeight.Normal, 12, 16)

        /** Every role in the one family, smallest first. */
        val scale = listOf(caption, captionMedium, body, bodyMedium, title, headline)

        private fun role(face: FontFamily, weight: FontWeight, size: Int, line: Int, tracking: TextUnit = TextUnit.Unspecified) = TextStyle(
            fontFamily = face,
            fontWeight = weight,
            fontSize = size.sp,
            lineHeight = line.sp,
            letterSpacing = tracking,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    }

    /** Opacities of a state, never of a colour. */
    object State {
        /** A whole control idle: `ink` at this opacity on the ground reads as `inkOff`. */
        const val disabled = 0.40f
    }

    /**
     * Motion (direction §5): three springs, three fades, the one loop. PRESS a key down and up; CHROME sheets, menus,
     * folds, chevrons, the chosen segment, a progress fill; RELEASE what a gesture lets go, at its velocity.
     */
    object Motion {
        const val pressDamping = 0.8f
        const val pressStiffness = 1500f
        const val chromeDamping = 1.0f
        const val chromeStiffness = 400f
        const val releaseDamping = 0.85f
        const val releaseStiffness = 300f
        /** Appearing, LinearOutSlowIn; leaving, FastOutLinearIn; a photo's render over its preview, opacity only. */
        const val fadeInMs = 150
        const val fadeOutMs = 100
        const val arrivalMs = 160
        /** A screen giving way to the next: out fast, in decelerating; chrome keeps the fades above. */
        const val screenOutMs = 90
        const val screenInMs = 210
        /** Every fade while the system's animations are off. */
        const val crossfadeMs = 90
        /** A screen coming in grows to its size from this share of it as it fades in (Material's fade-through). */
        const val sceneGrow = 0.96f
        /** A screen at the end of a back swipe, before it is let go (Material's predictive Back). */
        const val backScale = 0.9f
        /** Work shorter than `waitMs` shows nothing; a signal once shown stays `waitHeldMs`, so it never flickers. */
        const val waitMs = 300L
        const val waitHeldMs = 400L
        /** The mark alone this long, then what is being done said beside it. */
        const val wordMs = 500L
        /** How often a running count of seconds looks at the clock: twice a second, so no second is skipped. */
        const val tickMs = 500L
        /** The longest a cold launch holds its first frame for the restored photo. */
        const val coldHoldMs = 350L
        /** A key's wait held at least this long once shown; an open's wait offers a Stop. */
        const val holdMs = 400L
        const val stopAfterMs = 1000L
        /** A granted permission's check held so it is seen before what it allowed runs. */
        const val grantHoldMs = 300L
    }

    /** The one small wait: ONI's own mark at work, its ring of perforations wound on a notch at a time round its half disc. */
    object SpinnerStyle {
        val size = 18.dp
        /** The mark's measures, as the desktop's logo draws it, in shares of its radius; a dash's reach in degrees. */
        const val dashes = 12
        const val ringAt = 0.914f
        const val ringStroke = 0.172f
        const val dash = 10.2f
        const val disc = 0.61f
        /** A dash whose turn has not come, as a share of the ink. */
        const val unlit = 0.28f
        /** Under a name, a caption's line high. */
        val underSize = 16.dp
        /** Another step asked, the movement under way ends this much faster; a frame late counts for no more than `longest` seconds. */
        const val hurry = 3.2f
        const val longest = 0.05f
        /** How long, in seconds, the dashes a count has not reached take to go out. */
        const val dims = 0.25f
        /** It comes from this share of its size and this many degrees back, on a spring of `comeSwing` swings a second. */
        const val comeFrom = 0.2f
        const val comeTurn = 110f
        const val comeSwing = 1.9f
        const val comeDamp = 7.5f
        /** On a photo it stands on a disc of the ground this large and this dense, clear of whatever the photo shows. */
        val plate = 40.dp
        const val plateInk = 0.55f
        /** As dense once words stand on it. */
        const val plateSaid = 0.85f
    }

    /** A key: a raised keycap for a commit, a flat key for the rest, a bare glyph in a bar. */
    object ButtonStyle {
        /** The close disc's ×, and how long a glyph key's name stays after a long press. */
        val closeGlyph = 18.dp
        const val tipMs = 1500L
        /** A key held that runs again and again: the wait after the first, each one this share of the last, down to the least. */
        const val repeatMs = 260f
        const val repeatSooner = 0.86f
        const val repeatLeastMs = 110f
        /** A commit key: 52 tall, a full pill, its label Body Medium 20 in from its ends, an optional 20 dp glyph 8 before it. */
        val height = Touch.commit
        /** A small key and pill, 44 drawn; a compact key and the close disc, 40 drawn; both in a 48 target. */
        val smallHeight = Touch.bar
        /** The editor bar's Export key, as tall as Back's disc and the glyph capsule. */
        val barHeight = Touch.target
        val compact = Touch.compact
        val radius = Touch.commit / 2
        val padding = Space.ml
        val smallPadding = Space.m
        /** The accent face with its dark label; the neutral face with `ink`. */
        val accent = Colour.accent
        val neutral = Colour.control
        /** `plate`'s socket: the keys sit flush in it. */
        val socket = Studio.Keys.socket
        val icon = Touch.chevron
        /** A key's glyph to its word. */
        val iconGap = Space.s
        val lamp = phone(Studio.Sliders.lamp)
        /** A keycap's socket ring, lit top wall and foot. */
        val ring = Studio.Keys.keyRing.dp
        // The desktop's small cap's walls, unscaled: on a phone's dense screen the full walls read as a thick rim.
        /** The hollow a key that is on sinks into, concentric in its cap's place. */
        val sunk = 40.dp
        /** How far a lit toggle's glyph sits lower in its well. */
        val litDrop = 0.5.dp
        /** `KEY_HOLD`: the shortest time a cap stays down, so a tap is seen. */
        const val holdMs = 140L
        /** A key at work shows it after this, its ring for at least `workingLeastMs`, its stroke and side. */
        const val workingDelayMs = 300L
        const val workingLeastMs = 400L
        /** A key that is on: the chosen grey, never the accent. */
        val on = Colour.chosen
    }

    object SliderStyle {
        val row = Touch.target
        /** Direction §4.9: a 4 dp `chosen` track, its rest-to-value segment in `ink`, a 24 dp `cap()` knob in `ink`. */
        val track = Space.xs
        val trackFill = Colour.chosen
        val knobWidth = Space.l
        /** How far the knob grows under the finger; the whole row takes it. */
        val knobGrow = Space.xs / 2
        val grip = phone(Studio.Sliders.grip)
        val knob = Colour.ink
        val gripInk = Studio.Sliders.gripInk.first
        /** A rail of hues rests this faint at its ends and clear `hueReach` in; the hand brings it out whole. */
        const val hueRest = Studio.Sliders.hueRest
        const val hueReach = Studio.Sliders.hueReach
        /** The rest's tick and a notch's, shorter and fainter. */
        val notchInk = Studio.Sliders.notchInk
        val labelGap = Space.xs
        /** Held this long on a control's first line without moving, the photo shows without it; its knob's ghost there. */
        const val holdMs = 350L
        const val ghost = 0.4f
    }

    /** The panel's block head (direction §4.6): a 56 dp disclosure row, its chevron, its count pill, its press fill. */
    object PanelStyle {
        val chevron = Touch.chevron
        /** The count pill of values off rest: Caption Medium `ink2` on `control`, 24 tall, 8 before the chevron. */
        val reasonChevron = Space.m
        val reasonKey = Touch.target
    }

    /** A few words to choose one of, in one hollow: the chosen one's face slides between them. */
    object TabsStyle {
        val height = Touch.target
        val radius = Touch.target / 2
        val inset = Studio.Surfaces.tabsInset.dp
        /** The chosen option's flat face: concentric in the hollow, its corner the hollow's less the inset. */
        val faceRadius = Corner.inner(radius, inset)
        /** Idle, the face is no fill but this outline, so the value in force still reads (3.38:1). */
        val idleEdge = Colour.inkOff
        val idleStroke = Stroke.hairline
        /** The hollow's floor, under the chosen option's flat face (3.38:1 to the ground). */
        val floor = Studio.Palette.canvas
        val face = Colour.chosen
    }

    /** The hollow the tabs, a switch's slot and a key that is on lie in: its floor under one hairline edge, flat (r28). */
    object HollowStyle {
        val floor = Colour.ground
        val edge = Studio.Surfaces.wellEdge
    }

    /** A floating surface (direction §2.2): `surface`, flat; the shadow is the loupe's, y 4 blur 16 black 60 %. */
    object VeilStyle {
        val floatShadow = Colour.shadow
        val floatBlur = Space.m
        val floatDrop = Space.xs
    }

    /** A card of rows: `surface`, corner 20, its rows inset 8. */
    object GroupStyle {
        val radius = Corner.card
        val padding = Rhythm.rowInset
    }

    /** A value row (direction §4.5): 56 tall, its fill inset 8, its text 12 inside, the value 8 before a 20 dp chevron. */
    object ValueRowStyle {
        val height = Touch.row
        val inset = Rhythm.rowInset
        val padding = Rhythm.rowText
        val chevron = Touch.chevron
        val gap = Space.s
        /** A stacked row's two lines keep this much air above and under them. */
        val stackedPad = Space.s
    }

    /** The phone's keycap of one shape (`cap`): its walls are blurred inner shadows in each wall's tint. */
    object CapStyle {
        /** A pressed key's face, laid flat over its own at the press's depth (owner, r28: flat, no walls). */
        val press = Color.White.copy(alpha = 0.12f)
        /** The same veil on a light face, the accent's, where white would not show. */
        val pressLight = Color.Black.copy(alpha = 0.12f)
        /** The veil a press lays on `face`: the one that shows on it. */
        fun press(face: Color): Color = if (face.luminance() > 0.5f) pressLight else press
        /** Caps made and kept, one a colour and size. */
        const val kept = 48
        /** The gap between keycaps laid side by side. */
        val gap = Rhythm.keys
    }

    /** The haptic grammar (`Haptics.kt`): the gap between words and the strengths of each. */
    object HapticStyle {
        /** The least gap between two words; the newest inside it waits for its end. */
        const val gapMs = 30L
        /** A job done: its tick after its commit. */
        const val doneLagMs = 80L
        const val tick = 0.5f
        const val edge = 0.6f
        const val edgeClick = 0.5f
        const val rest = 0.6f
        const val commit = 1f
        /** A bound re-armed once the hand is this share of its span back from it. */
        const val rearm = 0.01f
    }

    /**
     * A switch (direction §4.9): Material's 52 × 32 in a 48 target. OFF, the owner's hollow slot ringed in `chosen` with a
     * 16 dp `chosen` thumb; ON, a lit `switchOn` track and a 24 dp `cap()` thumb in `ink`, the slider's knob; 28 under
     * the finger. Mixed, the lit track holds a dash in `ink` at its centre.
     */
    object SwitchStyle {
        val width = Space.xxl + Space.xs
        val height = Space.xl
        val thumbOff = Space.m
        val thumbOn = Space.l
        val thumbPressed = Space.l + Space.xs
        /** Under the finger the thumb also stretches this much toward the side it would cross to, as a held pill. */
        val thumbStretch = Space.s
        val offThumb = Colour.chosen
        val rim = Colour.chosen
        val rimWidth = Stroke.emphasis
        val onTrack = Colour.switchOn
        val onThumb = Colour.ink
        val dash = Space.sm
        val dashThick = Stroke.emphasis
    }

    object FieldStyle {
        val height = Touch.target
        val radius = Corner.well
        val padding = Rhythm.rowText
    }

    /**
     * The snackbar (direction §4.14): `control` fill, so it never passes for the accent's light key, Body `ink` words, its action Body Medium,
     * corner 16, at least 48 tall, 8 above whatever floats at the foot; 4 s, 6 s with an action.
     */
    object NoticeStyle {
        val fill = Colour.control
        val radius = Corner.band
        /** The orientation offer comes up from `slide` below its rest and leaves `exit` down, as every notice at the foot. */
        val slide = Space.l
        val exit = Space.sm
        const val exitMs = DS.Motion.fadeOutMs
        const val swapMs = DS.Motion.fadeInMs
        val height = Touch.target
        val padding = Space.m
        val glyph = Touch.chevron
        val maxWidth = 420.dp
        /** Its words wrap, never an ellipsis. */
        const val lines = Int.MAX_VALUE
        val paddingV = Space.sm
        /** The strip's to-measure sign said inline: its side in em (the type's cap height), ring and dot as shares of its half, ring stroke likewise. */
        const val signEm = 0.72f
        const val signRing = 0.82f
        const val signDot = 0.3f
        const val signStroke = 0.22f
        /** Its air above what floats at the foot, and above a screen's primary key. */
        val below = Rhythm.float
        val aboveKey = Space.m
        /** It comes up from this share of its height below its rest. */
        const val from = -0.5f
        /** Its life before the system's accessibility timeout stretches it: 4 s, 6 s with an action. */
        const val life = 4000L
        const val longLife = 4000L
        const val actionLife = 6000L
        /** What a touch just did, said under the editor's bar. */
        const val asideLife = 1200L
        const val long = 40
        /** What floats this near the window's foot, in shares of its height, is a floor the notice stands above. */
        const val footShare = 0.25f
        /** A sideways swipe past this, or a fling, sends it away. */
        val swipe = Space.xxl
    }

    /** A fault said whole: what happened, what is kept, what to do, the engine's words folded under Details. */
    object TroubleStyle {
        val margin = Rhythm.float
        val maxWidth = NoticeStyle.maxWidth
        val radius = Corner.sheet
        val padding = Rhythm.rowInset + Rhythm.rowText
        /** The screen under it, dimmed in the canvas's own grey, never the system's. */
        val scrim = Colour.scrim
        /** The ground deepening this far above the card, so nothing behind it peeks out as a sliver at its edge. */
        val hush = Space.xxl
        /** Over the navigation bar. */
        val lift = Space.sm
        /** It rises from this share of its height below its rest. */
        const val rise = 0.25f
        val keptGap = Space.s
        val detailsGap = Space.sm
        val keyGap = Space.l
        val detailsRow = Touch.row
        val chevron = Touch.chevron
        /** The fade at the foot of the engine's words while more lies under it. */
        val reasonFade = Space.sm
        const val reasonLines = 8
        const val shortReasonLines = 4
        /** A window less tall than this folds the reason shorter and the privacy line into Details. */
        val shortWindow = 360.dp
        /** Under this, a phone on its side: Details opened shows its log, the words above scrolled under a fade. */
        val lowWindow = 480.dp
        val foot = Touch.target
        /** The same reason again within this is not shown again. */
        const val repeatMs = 10_000L
    }

    /**
     * A sheet's anatomy: its title at the gutter under `top`, the close keycap at its right, its actions `actions` under
     * it; the body scrolls between faded edges, the keys at its foot. Its wells round at its corner less `nest`.
     */
    object SheetStyle {
        /** A side sheet pushed past this share of its width toward its edge goes. */
        const val pushClose = 0.3f
        /** Direction §4.8: `surface`, corner 28, 8 from the sides and the bottom inset; text 20 inside (row fill 8 + 12). */
        val padding = Rhythm.rowInset + Rhythm.rowText
        val gap = Space.m
        val radius = Corner.sheet
        /** The body's edges fade out: under the head once it has scrolled, over the foot while more lies under it. */
        val headFade = Space.sm
        val footFade = Space.l
        val nest = Rhythm.gutterWide
        /** How far a sheet rises as it comes and sinks as it goes; Back's swipe shrinks it toward `backScale`. */
        val rise = Space.xl
        const val backScale = 0.95f
        /** Its rests, shares of the room between the bar's foot and the strip's top; the photo keeps `photoLeast`. */
        const val half = 0.60f
        /** Let go past this share of the way to its next rest, or flung faster than `flingClose` a second, it goes on. */
        val flingClose = 1200.dp
        /** The handle, wider while held, `handleTop` under the sheet's top, centred in the `grip` band a thumb drags. */
        val handle = 36.dp
        val handleThick = Space.xs
        val handleHeld = 44.dp
        val handleTop = Space.s
        val grip = Space.xl
        /** A word standing alone in a sheet: the air above and under it. */
        val wordPad = Space.m
        /** A row's lifted ground, held in from the sheet's sides. */
        val rowInset = Space.s
        val handleWidth = 36.dp
        val handleHeight = 4.dp
        val handleInk = Colour.chosen
        /** A picked row's check. */
        val check = Touch.chevron
        /** A floating sheet: its margins to the screen's sides and foot, and its widest. */
        val margin = Space.s
        val width = 560.dp
        /** Its title's row and the gutter its words keep. */
        val head = Touch.row
        val gutter = Rhythm.rowInset + Rhythm.rowText
        /** A list's row. */
        val row = Touch.row
        /** Its tallest, as the window's share: upright, and on its side. */
        const val maxShare = 0.85f
        const val maxShareWide = 0.9f
        /** A fling past this, in dp a second, sends it away whatever its height. */
        const val fling = 1200f
        /** Dragged this share of its height down, it goes. */
        const val away = 0.25f
        /** The ground under it dimmed this much while it is open. */
        val scrim = Colour.scrim
        /** A pick seen landing before the sheet goes. */
        const val pickedMs = 180L
    }

    /** Prepare's steps: the air over the value rows, the flat-field row's photo, the least photos a stop can keep. */
    object PrepareStyle {
        /** A step's foot: 24 over its key upright, the keys' rhythm on its side. */
        val footOver = Rhythm.content
        val footOverWide = Rhythm.keys
        /** The air under a row's reason. */
        val reason = Rhythm.label
        const val commitAtLeast = 3
    }

    /** A full-screen step's head: its bar, Back's disc on the gutter as in the editor, the title beside Back. */
    object StepHeadStyle {
        val bar = Touch.row
        /** Back's disc, the editor's own, so Back never moves nor grows from one screen to the next. */
        val disc = Touch.target
        val keyEdge = Rhythm.gutter - (Touch.target - disc) / 2
        /** A text key at the head's end: its words on the gutter, its press fill past them. */
        val textEdge = Rhythm.gutter - Rhythm.rowText
        /** The discs of a head laid side by side. */
        val discGap = Space.s
        /** A lone close disc over what is no bar, its centre where Back's is. */
        val loneTop = (bar - Touch.target) / 2
        /** On its side the title's first line (the Headline's 28) centred on Back's target. */
        val titleBeside = (Touch.target - Space.l - Space.xs) / 2
        /** The air between Back's whole target and the title beside it. */
        val titleGap = Space.s
        /** How far in from the gutter the title's edge stands, beside Back: on its side the column's words and controls too. */
        val besideBack = keyEdge + Touch.target + titleGap - Rhythm.gutter
    }

    /**
     * Two panes on a phone on its side: the film on the left, held in place, and a column on the right whose words alone
     * change with the step; the column a share of the width between its least and its most.
     */
    object PaneStyle {
        val columnMin = 320.dp
        val columnMax = 380.dp
        const val columnFraction = 0.4f
        val gap = Space.l
        /** The column's line under the top of the screen. */
        val headTop = Space.sm
        /** The fade over words scrolling under the foot: shorter than a row's label, so no word drowns in it. */
        val fade = Space.ml
        /** From this font scale the column takes a larger share, so its rows fit beside a smaller picture. */
        const val largeScale = 1.15f
        const val largeFraction = 0.5f
        val largeMax = 480.dp
        /** A frame not read yet stands at a 35 mm frame's shape. */
        const val blankAspect = 1.5f
    }

    /**
     * The roll's strip under the photo: tiles of each frame's own shape sliding through the gate, the open frame held in
     * the gate's brackets at its middle (`GateStyle`), the edge print under them; and Prepare's flat-field picker, its tiles alike and the chosen one ringed.
     */
    object StripStyle {
        /** Direction §4.10. Upright: 8 over the tiles, tiles 52 tall, 4, the caption's line, 8: 88 at font scale 1. */
        val top = Space.s
        val tile = 52.dp
        val under = Space.xs
        val foot = Space.s

        /** A frame's width over its height as a tile shows it, held between an upright and a wide frame; 3:2 unread. */
        const val aspectUnknown = 1.5f
        /** Square-cornered like film frames. */
        val radius = 2.dp
        /** A tile's mark, 6 inside its top-right corner: a quiet 14 dark disc in a `lit` rim, its glyph in ink, warning if unread. */
        val markDisc = 14.dp
        val markFace = Colour.shadow
        val markGlyph = Colour.ink
        val markUnread = Colour.warning
        val markRimInk = Colour.lit
        val markRim = Stroke.hairline
        val dot = 5.dp
        val checkStroke = Stroke.emphasis
        /** How far the tiles dissolve into the ground at an end with more to scroll: the row's reach, a cut tile all but gone. */
        val fade = Space.xxl
        /** A tile's picture fading in once drawn, opacity only. */
        const val revealStaggerMs = 40L
        const val revealWindowMs = 100L
        /** A tile still to draw: quiet film base in a hairline, no glyph, still, never swept. */
        val skeleton = Colour.filmBase
        /** One selection for every strip: a 2 `ink` ring outside the tile, a 1 ground gap between. */
        val ring = Stroke.emphasis
        val ringGap = Stroke.hairline
        val ringInk = Colour.ink
    }

    /**
     * The editor (direction §3.1–3.2): bands top to bottom upright, the stage, the strip and a column side by side on its
     * side; the bar's disc, capsule and pill; the panel under them.
     */
    object EditorStyle {
        val bar = Touch.row
        /** The stage's most, a share of the height between the insets; the photo fitted 8 inside it. */
        val stageInset = Rhythm.float
        /** The widest editor pane: the side pane where the window's short side is medium. */
        val columnMost = 400.dp
        /** On its side, the rail of keys at the left: a key and 8 each side; Back and Export 8 from its ends. */
        val rail = Touch.target + Space.s * 2
        val railEnd = Space.s
        val railGap = Space.s
        /** On its side, sheets dock in a pane at the foot against the end edge: 320 on a phone, 400 wider. */
        val sidePane = 320.dp
        val sidePaneWide = columnMost
        /** Upright from a medium width: the tools at most this wide under the photo's full width, and the sheets. */
        val toolsMost = 480.dp
        val sheetMost = 560.dp
        /** Back's disc, the glyph capsule and the Export pill: one 48 height, 8 apart. */
        val disc = Touch.target
        val capsulePad = Space.xs
        val barGap = Space.s
        /** Export's face inside its target, so its edge and Back's disc stand as far from either side. */
        val faceInset = (Touch.target - disc) / 2
        /** The bar's keys from the screen's side: their glyphs' discs on the gutter. */
        val barSide = Rhythm.gutter - (Touch.target - disc) / 2
        /** In a narrow column the capsule's keys stand 40 apart, their 48 targets overlapping. */
        val keyTight = 40.dp
        /** The capsule's keys: side by side (or one over the other), or overlapped to [keyTight] in a narrow room. */
        fun capsuleKeys(tight: Boolean): Arrangement.HorizontalOrVertical =
            Arrangement.spacedBy(if (tight) keyTight - Touch.target else Space.none)
        /** The open photo's tile is copied from the screen this long after its last edit. */
        const val retileMs = 600L
        /** No gap: a row laid against the next. */
        val flush = 0.dp
        /** The air between the editor's tiers, which no rule divides (r29). */
        val tierAir = Space.sm
        /** The tools' foot off the safe area's bottom, upright: no dead band under the row (owner). */
        val toolsFoot = Space.xs
        /** The photo paged at fit: the gap between two passing, a third to commit, a fling's speed, the ends' rubber. */
        val pageGap = Space.l
        const val pageCommit = 0.33f
        /** A zoomed photo pushed past its edge has crossed itself first: a shorter share of the stage turns it. */
        const val pageCommitZoomed = 0.22f
        val pageFling = 600.dp
        const val pageBand = 0.3f
        /** Where a photo paged has arrived, in pixels: the next opens then, never held for a spring's unseen tail. */
        const val pageRest = 0.5f
        const val pageEndAt = 0.08f
        /** A drag pages once its run along is this share of its run down; a view this near fit counts as fitted. */
        const val pageLean = 0.6f
        /** Going down, the drag pages only nearer the horizontal, so a thumb's arc down is Back to the grid. */
        const val pageLeanDown = 1f
        const val pageFitSlack = 0.01
        /** The guides in the crop's frame: its thirds under a finger, and a finer grid while its angle turns. */
        val guide = Colour.ink.copy(alpha = 0.55f)
        const val guideCount = 3
        val guideFine = Colour.ink.copy(alpha = 0.18f)
        const val guideFineCount = 9
        /** The guides stay this long once the finger lifts, to check the line, then fade out. */
        const val guideLingerMs = 300L
        /** A swipe down at fit: this share of the stage's height takes the photo all the way to its tile, past this one it goes. */
        const val dropReach = 0.6f
        const val dropCommit = 0.2f
        /** Held this still on a slider's band, the drag runs at a quarter of the finger's travel. */
        const val fineMs = 400L
        const val fine = 0.25f
        /** A ramp slider's ramp, along its whole track. */
        val ramp = 6.dp
        /** A stepped value is found on its track in this many halvings. */
        const val entrySteps = 18
        /** A step's first probe from the slider's place, a share of the track doubled until it reads the figure asked. */
        const val entryReach = 1f / 4096
    }

    /**
     * Mirror moving the photo: a snapshot flipped over the stage's ground, handed back to the
     * engine's frame once it lays the new geometry, on `Motion`'s SETTLE and REVEAL.
     */
    object TurnStyle {
        /** The print edge-on darkens this much, and its eye's distance in multiples of the density. */
        const val shade = 0.18f
        const val camera = 12f
        /** A frame later than this past the settle is logged; past `giveUpMs` the overlay fades without it. */
        const val lateMs = 600L
        const val giveUpMs = 3000L
        const val handoverMs = 160
        /** A quarter turn and a flip, in degrees. */
        const val quarter = 90f
        const val flip = 180f
    }

    /**
     * Prepare's measuring window, neutral: the film it leaves out greyed and veiled, its border and handles one white
     * shape on a dropped shade, the handle in hand grown and the others dimmed.
     */
    object WindowStyle {
        val ink = DS.Colour.ink
        /** The white's share at rest; a hand on the window brings it whole. */
        const val inkRest = 0.9f
        val veil = Colour.ground
        const val veilRest = 0.60f
        const val veilHeld = 0.68f
        /** The slanted stripes over the film outside (owner, 2026-12-22): their ink, their line, from one to the next along the top. */
        val stripeInk = DS.Colour.ink.copy(alpha = 0.22f)
        val stripe = 1.5.dp
        val stripeStep = 10.dp
        /** How much colour the film outside keeps: half its saturation. */
        const val outsideSaturation = 0.5f
        val cornerArm = 18.dp
        val handleStroke = 3.dp
        val edgeBar = 20.dp
        /** The held handle's length, as a share of its rest; its stroke grows by half that growth. */
        const val heldGrow = 1.4f
        /** Every handle's stroke while the whole window moves. */
        val moveStroke = 3.5.dp
        /** The handles not in hand, at this share of their white. */
        const val dimmed = 0.45f
        /** The border, and the dark line just outside it that holds it over bright film. */
        val line = Stroke.hairline
        val outline = Color.Black.copy(alpha = 0.35f)
        /** The handles' shade: the same shape a little wider, dropped. */
        val shade = Color.Black.copy(alpha = 0.4f)
        val shadeSpread = 1.5.dp
        val shadeDrop = 1.dp
        /** How far from a side a finger takes it, how far past its ends, and how much nearer than a corner it must be. */
        val sideReach = 32.dp
        val sideSlack = 8.dp
        val cornerBias = 12.dp
        /** Over a photo that pages, a finger takes a side or a corner once it has lain on it this long. */
        const val restMs = 130L
        /** A side held at a limit is felt again once it has come this share of the frame back. */
        const val rearm = 0.01
        /** The least a side may be, as a share of the frame. */
        const val least = 0.05
        /** The share of its width and height the window leaves unread inside each side: the engine's own (`geometry::MEASURE_MARGIN`). */
        const val margin = 0.08
        /** The thin line round what is read inside the window, fainter than its border. */
        const val readInk = 0.45f
        /** A step of the window's accessibility actions, each side. */
        const val nudge = 0.02
        /** A frame read longer than this says it is reading; an undo is offered this long. */
        const val readingMs = 600L
        const val undoMs = 4000L
        /** The step's key before any frame is read: its accent faint, never grey. */
        const val waiting = 0.4f
        /** The line saying where the window came from, as tall as its words; its key a thumb's height over it. */
        val sourceLine = 32.dp
    }

    /** A position among many in a raised capsule: a key each side, the count between, its digits rolling. */
    object CounterStyle {
        val height = Touch.target
        val minWidth = 168.dp
        val centreMin = 72.dp
        val glyph = 20.dp
        /** The pressed key's disc. */
        val press = 40.dp
        /** A held key steps after this, then every `repeatMs`. */
        const val holdMs = 400L
        const val repeatMs = 220L
    }

    /**
     * The photo's own gestures: the carousel a vertical drag walks, its rows and the travel a row takes, the detent a
     * sideways drag crosses for an option, and the readout laid over the photo while a value turns.
     */
    object DialStyle {
        /** The full panel docked beside a photo on its side. */
        val sheetSide = 380.dp
        /** How long a hold on a control at rest says so. */
        const val atRestMs = 1000L
    }

    /**
     * The editor's bar, and its rail on a phone on its side: keys and gaps `chrome` lays, Export a raised face, its
     * word beside its glyph when the bar has the room.
     */
    object BarStyle {
        /** A key's box, and the box under `narrow`, still a thumb's least target; `narrow` a bar's length. */
        val key = Touch.target
        val tight = 44.dp
        val narrow = 380.dp
        val glyph = ButtonStyle.icon
        // Back's arrow, drawn at the bar's glyph side, inks 2.625 of its 24 units in from each side, 5.125 from its top and foot.
        val backInk = IconStyle.side * (18.75f / 24f)
        val backInkTall = IconStyle.side * (13.75f / 24f)
        /** Export's face: a circle, or with its word a pill as tall. */
        val export = 44.dp
        /** The air between groups, at its most and its least, and what Export keeps more than the others. */
        val gap = Space.sm
        val gapLeast = Space.xs
        val exportAir = Space.xs
        /** Export's word shows only with this much more room than the word; its pill's padding, glyph and gap. */
        val wordAir = Space.s
        val wordPad = Space.sm
        val wordGlyph = glyph - DS.Space.xs
        val wordGap = Space.xs + DS.Space.xs
        /** The bar's air over and under its keys upright; the carousel's rows held in from the photo's sides. */
        val lift = Space.xs
        /** The rail's width; Back's ink a landscape gutter under its top, Export `railFoot` or more over its foot. */
        val railTop = Rhythm.gutterWide
        val railFoot = Rhythm.keyFoot
    }

    /** A grid of photos, as the Photos app: square tiles edge to edge, 2 apart, three across upright, more wider. */
    object GridStyle {
        val gap = Stroke.emphasis
        val cellMost = 132.dp
        const val columnsLeast = 3
        /** A few photos alone are laid larger, two across upright; one alone no wider than `cellAlone`. */
        val cellRoomy = 200.dp
        const val roomyLeast = 2
        val cellAlone = 280.dp
        val barEdge = StepHeadStyle.keyEdge
        val markInset = Space.xs
        /** A tile picked, this share of its cell; its mark, a disc in ink with a check, a ring before it is picked. */
        const val picked = 0.86f
        val pick = 22.dp
        val pickCheck = 14.dp
        val pickRing = Stroke.emphasis
        /** One of the empty grid's blank tiles, smaller on a short window. */
        val blank = 72.dp
        val blankShort = 48.dp
    }

    /**
     * Home: one of its two spaces, the rolls as pockets or the single photos as tiles, and at the foot the
     * spaces' tabs beside the key of the one in sight.
     */
    object HomeStyle {
        /** The air over the first pocket, and the ground's fade under the status bar as the grid scrolls. */
        val headAir = Space.m
        val headFade = Space.l
        /** The grid of equal piles: its gaps across and down. */
        val columnGap = Space.m
        val rowGap = Space.l
        /** Prepare's form from a medium width: at most this wide, at the middle. */
        val formMost = 560.dp
        /** A pocket pressed gives under the finger, a hair smaller. */
        const val pressed = 0.975f
        /** A canister first set on its pile comes from this share of its size. */
        const val canFrom = 0.9f
        /** The empty table (smaller on a short window), its words' widest, the short window's height. */
        val emptyPocket = 240.dp
        val emptyPocketShort = 180.dp
        val emptyObject = 160.dp
        val emptyObjectShort = 120.dp
        val shortBelow = 700.dp
        val emptyWords = 360.dp
        /** A still roll, empty or opening, to its words, and its words to the bar under them. */
        val stillGap = Rhythm.content
        /** The foot's two spaces, this wide unless their names ask more, and the key beside them, or over them where the row is short. */
        val spacesMost = 240.dp
        val keyGap = Rhythm.keys
        /** The line saying how the last run ended: at most this wide, its glyph, its link under the words. */
        val toldMax = 480.dp
        /** It, or the access card, to the photos it leads. */
        val toldBelow = Rhythm.gutter
        val toldGlyph = 16.dp
        val toldGlyphTop = DS.Space.xs
        val toldLinkInset = toldGlyph + Rhythm.inline
        val toldLinkReach = Space.s
        /** A twin's parent named by this many of its last folders. */
        const val twinDepth = 2
        /** Kept for the stack's arrangements. */
        val heroLines = DS.Space.xs
        val cardLines = DS.Space.xs

        /** On its side, a pocket's least width. */
        val acrossLeast = 120.dp

        /** On its side, a pocket's width: as tall as `band` less the room of the wait under it, between its least and its most. */
        fun acrossCell(band: Dp): Dp = ((band - PileStyle.barGap - Space.xs) * (PocketStyle.wide / PocketShape.tallest)).coerceIn(acrossLeast, PileStyle.mostCell)

        /** The grid's columns in a pane this wide: as many whole cells of `PileStyle.mostCell` as fit, one at least (r29). */
        fun columns(pane: Dp): Int = maxOf(1, ((pane + columnGap) / (PileStyle.mostCell + columnGap)).toInt())
    }

    /** The key docked at a screen's foot, over a fade of the ground, its height reported to what scrolls under it. */
    object DockStyle {
        /** The ground's fade: its least height past the system's bar, the air it keeps over the key, where it is whole. */
        val fade = 96.dp
        val headroom = Space.l
        /** The key's least air over the screen's foot, and over the system's bar. */
        val foot = Space.l
        val overBar = Space.m
        /** The air kept between the last thing scrolled and the key. */
        val gap = 32.dp
        val side = Space.l
        /** The docked key, a commit key: its height, its glyph and the gap to its words. */
        val key = Touch.commit
    }

    /**
     * Compare held on the photo and split by a sideways slide: the split's entry and the release's fades, the lean that
     * reads a slide as sideways, the tags riding the seam and the room they need, the seam's inks as the engine lays them.
     */
    object CompareStyle {
        const val splitInMs = 100
        const val outMs = 150
        const val dominance = 1.5f
        val labelInset = 12.dp
        val labelGap = 8.dp
        val labelRoom = 48.dp
        val labelFade = 16.dp
        /** A pixel of white at 80 % on the seam, one of black at 35 % either side of it. */
        const val seamPx = 1f
        val seamInk = Color(0xCCFFFFFF)
        val seamShade = Color(0x59000000)
    }

    /**
     * The film base's loupe: a disc lifted over the pressing finger, the photo `magnify` times as shown under a
     * crosshair whose gap is the disc read, the bare film's colour in a swatch on its rim at `swatchAngle` (clockwise from noon).
     */
    object LoupeStyle {
        val diameter = 96.dp
        val lift = 72.dp
        val margin = 8.dp
        const val magnify = 4f
        val arm = 12.dp
        val gap = 4.dp
        val rim = 2.dp
        val dash = 6.dp
        val dashGap = 4.dp
        val swatch = 24.dp
        const val swatchAngle = 135f
        /** The caption's distance from the disc's edge. */
        val captionGap = 8.dp
        const val inMs = 120
        const val outMs = 160
        const val startScale = 0.9f
        /** The crosshair a pixel of white at 70 % on a pixel of black at 40 % either side of it. */
        const val crossPx = 1f
        val crossInk = Color(0xB3FFFFFF)
        val haloInk = Color(0x66000000)
        val rimInk = Color(0x4DFFFFFF)
        val swatchRing = Color(0x33FFFFFF)
        val captionInk = Color(0xB3FFFFFF)
        /** The caption's halo, so a white word reads over a pale film. */
        val captionHalo = Color(0x99000000)
        val captionBlur = 4f
    }

    /** The film base's point on the photo: a light ring on a dark rim round a dot, read on any film; `reach` its touch. */
    object BasePointStyle {
        val ring = 11.dp
        val stroke = 2.dp
        val rim = 1.dp
        val dot = 2.dp
        val tick = 6.dp
        val tickGap = 3.dp
        val ink = Color(0xFFFFFFFF)
        val rimInk = Color(0x99000000)
    }

    /**
     * The dust: a light crossing the photo as it is searched, a ring round each defect a hand may take away, a case holding
     * each seen close, and the key that agrees to them all.
     */
    object DustStyle {
        val stroke = 1.5.dp
        val rim = 1.dp
        val ink = BasePointStyle.ink
        val rimInk = BasePointStyle.rimInk
        /** A ring stands this far off its defect, and is this wide at least. */
        val air = 5.dp
        val least = 16.dp
        /** It comes from this many times its size, a glow round it going, and closes to this share of itself. */
        const val foundMs = 420
        const val ringFrom = 2.1f
        const val goneMs = 320
        const val ringTo = 0.25f
        val glow = 26.dp
        val glowInk = Color(0x8CFFFAEE)
        /** The light of the search: this share of the photo's width behind its brightest, and before it; its stops, and the time it takes from one share told to the next. */
        const val lightBehind = 0.5f
        const val lightAhead = 0.35f
        const val lightPast = 0.3f
        val lightInk = Color(0xFFFFFAEE)
        val light = listOf(0f to 0f, 0.35f to 0.05f, 0.62f to 0.17f, 0.74f to 0.26f, 0.84f to 0.15f, 0.93f to 0.04f, 1f to 0f)
        const val lightMs = 240
        /** Under the finger: its mark, its brush's radius, how far round it a defect is looked for. */
        val mark = ink.copy(alpha = 0.3f)
        val brush = 7.dp
        val reach = 16.dp
        /** A stroke's places lie this far apart; what lies under it is healed, and its mark goes. */
        val step = 2.dp
        const val healedMs = 220
        /** A defect looked at is this wide on the stage, between these many times the photo fitted. */
        val near = 64.dp
        const val nearLeast = 3.0
        const val nearMost = 6.0
        /** One already gone, looked at: seen this long before it goes again. */
        const val againMs = 420L
        /** The bubble: its disc, over the finger, its rim; seen from this many ms into a stroke, how much larger than the photo. */
        val bubble = 120.dp
        val bubbleLift = 96.dp
        val bubbleRim = Color(0xD9FFFFFF)
        const val bubbleAfterMs = 130L
        const val magnify = 2.4
        /** Its defect stands, goes and is seen gone this long; then the bubble flies to its case, this much smaller. */
        const val standsMs = 300L
        const val goesMs = 260
        const val cleanlyMs = 300L
        const val flyMs = 380
        const val flyTo = 0.62f
        /** The search and the healing told this often; a photo not seen healed after `healTries` of them is taken as it is. */
        const val pollMs = 40L
        const val healTries = 250
        /** One ring closes this long after the last, all of them within `runMs`; agreed to, the first waits, longer where the photo first comes back whole. */
        const val paceMs = 130L
        const val runMs = 1100L
        const val agreeMs = 140L
        const val homeMs = 420L
        /** How long the key says what it did, and that a photo holds none. */
        const val saidMs = 1800L
        const val cleanMs = 2200L
        /** The haptic tick of a defect found and of one gone, under a touch's own. */
        const val tick = 0.25f
        // The row's cases
        /** A case's width; what the engine draws its defect at, in pixels. */
        val case = 92.dp
        val pictureSide = 288u
        /** A picture gone is this dim, one left on the photo this. */
        const val goneInk = 0.5f
        const val keptInk = 0.75f
        /** The check in the case's corner: its disc, off the corner by `checkOff`; its target, which leaves the case's middle to the case. */
        val check = 22.dp
        val checkReach = Touch.bar
        val checkGlyph = 14.dp
        val checkOff = Space.s
        val checkEdge = 1.5.dp
        val checkEdgeInk = Color(0xF2FFFFFF)
        val checkOpen = Color(0x77000000)
        val checkGone = Color(0xCCADADAD)
        /** A case comes from this share of itself. */
        const val caseFrom = 0.55f
        val emptySide = Space.m
        // The key that agrees
        /** Its width at the row's right, upright and on the phone's side. */
        val take = 92.dp
        val takeBeside = 84.dp
        /** The tool's key while it speaks: its words off its ends, and the tools' own gap folding beside it. */
        val pillSide = Space.m
    }

    /** The switch the system's page holds, drawn as ONI's own on the canvas: its row, its corner, its sides' air. */
    object AccessStyle {
        val picture = 52.dp
        val pictureRadius = Corner.well
        val pictureInset = 14.dp
        /** The access card's parts, one under the other. */
        val stepPad = DS.Rhythm.sectionBelow
    }

    /**
     * A band, an inline slip under what it is about: one raised shape lit at its top, a warning dot on its first line,
     * its words, one text key; it never times out.
     */
    object BandStyle {
        val radius = Corner.band
        val minHeight = 52.dp
        val padX = Space.m
        val padY = Space.sm
        val dot = 8.dp
        val gap = Space.s
        val actionGap = Space.xs
        /** How far its text key's touch reaches past its words, each way. */
        val reach = Space.m
        val fill = DS.Colour.surface
    }

    /** A count pill or a state chip: Caption Medium `ink2` on `control`, 24 tall, full radius. */
    object ChipStyle {
        val height = Space.l
        val padding = Space.s
        val glyph = Space.sm
        val gap = Space.xs
        val fill = Colour.control
        val ink = Colour.ink2
        val round = Touch.target
        val roundGlyph = Space.m
    }

    /** The photo's lessons and whispers: one capsule in the notice's veil, over the photo's foot or under the bar. */
    object LessonStyle {
        /** The ghost fingertip: a disc of ink, its halo fading to nothing past its edge. */
        val ghost = 28.dp
        /** The edits made before Before is whispered. */
        const val beforeEdits = 3
    }

    /** A tag on the photo (direction §4.12): Caption Medium `ink` on the ground at 72 %, 24 tall, full radius, 12 inside the corner. */
    object TagStyle {
        val fill = Colour.ground.copy(alpha = 0.72f)
        val height = Space.l
        val padding = Space.s
        val margin = Space.sm
    }

    /** A wait's words, and the air between their lines and what shows the work. */
    object ProgressStyle {
        val lineGap = Space.s
    }

    /** A run in words (`RunWords`): its ring beside the figures, and how long a step stays before the next is told. */
    object RunStyle {
        val ring = 18.dp
        val line = 2.5.dp
        val underGap = Space.xs
        val track = Colour.control
        val fill = Colour.ink
        val gap = Space.s
        const val readMs = 330L
    }

    /**
     * The print on its stage: the mat it is fitted in at Fit, melting as it is zoomed, its height to spare split by
     * `bias` above; upright its sides on the bar's and the strip's line, on its side even gutters to rail and strip.
     */
    object PrintStyle {
        /** A line a physical pixel wide just outside the print, so a dark frame keeps its edge; gone by `hairlineGone` × Fit. */
        val hairline = Color(0x14FFFFFF)
        const val hairlineGone = 1.15f
        /** How long the print holds still before its line comes back. */
        const val stillMs = 160L
    }
}

/** A spring's stiffness from its response, the seconds one oscillation takes undamped: (2π / response)². */
fun stiffness(response: Float): Float = (2f * PI.toFloat() / response).let { it * it }
