package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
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
     * blue, a screen state's next step and nothing else. Ratios are WCAG's, checked in `DesignSystemTest`.
     */
    object Colour {
        /** The screen, the canvas under every photo, the panel. */
        val ground = Color(0xFF0D0D0D)
        /** Sheets, cards, menus, the bar's disc and capsule, a pressed row on the ground, the ON switch's thumb. */
        val surface = Color(0xFF232323)
        /** A neutral key's face, the close disc, a pressed row on a surface, count pills, the sleeve's body. */
        val control = Color(0xFF383838)
        /** The chosen segment's face, the strip's pad, the OFF switch's thumb, every slider and progress track. */
        val chosen = Color(0xFF666666)
        /** The ON switch's track only. */
        val switchOn = Color(0xFF9E9E9E)
        /** The owner's hollow: the segmented control's well and the switch's slot only. */
        val hollow = Studio.Keys.socket

        /** Titles, values, labels of rows and keys, fills on tracks. */
        val ink = Color(0xFFEDEDED)
        /** Grey lines, control labels, idle glyphs, values at rest, frame numbers. Never on `chosen`. */
        val ink2 = Color(0xFFADADAD)
        /** Disabled glyphs and labels only, always with a reason line in `ink2`. */
        val inkOff = Color(0xFF666666)

        /** The one blue; white on it. */
        val accent = Color(0xFF0071E3)
        val onAccent = Color(0xFFFFFFFF)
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
        /** The Preparing film strip only: its base and its edge print. */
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

    /** The radii: 0 the judged photo, 6 tiles, 10 the strip's pad, 12, 16, 20 cards and menus, 28 sheets, full keys. */
    object Corner {
        val none = 0.dp
        val tile = 6.dp
        val pad = 10.dp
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
        val veil = Colour.scrim
        val margin = Space.l
        val width = 560.dp
    }

    object Stroke {
        val hairline = 1.dp
        val emphasis = 2.dp
    }

    /**
     * The type scale (direction §2.4): one family, ONI Sans, on five roles, every figure tabular; the Mark alone in
     * the display face. No role is clamped but the Mark; text wraps, it never clips.
     */
    object Type {
        val family = FontFamily(
            Font(R.font.oni_sans_regular, FontWeight.Normal),
            Font(R.font.oni_sans_medium, FontWeight.Medium),
        )
        val markFamily = FontFamily(Font(R.font.oni_sans_expanded_black, FontWeight.Black))
        const val figures = "tnum"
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
        /** "ONI" on Home only. */
        val mark = role(markFamily, FontWeight.Black, 32, 32, (-1).sp)

        /** Every role in the one family, smallest first. */
        val scale = listOf(caption, captionMedium, body, bodyMedium, title, headline)

        /** The Mark stops growing at this font scale; nothing else does. */
        const val markMaxScale = 1.3f

        /** The Mark at `fontScale`, its sizes divided back so it grows no further than `markMaxScale` times. */
        fun clampMark(fontScale: Float): TextStyle {
            if (fontScale <= markMaxScale) return mark
            val by = fontScale / markMaxScale
            return mark.copy(fontSize = mark.fontSize / by, lineHeight = mark.lineHeight / by, letterSpacing = mark.letterSpacing / by)
        }

        /** The Mark at the screen's font scale. */
        @Composable
        @ReadOnlyComposable
        fun markStyle(): TextStyle = clampMark(LocalDensity.current.fontScale)

        private fun role(face: FontFamily, weight: FontWeight, size: Int, line: Int, tracking: TextUnit = TextUnit.Unspecified) = TextStyle(
            fontFamily = face,
            fontWeight = weight,
            fontSize = size.sp,
            lineHeight = line.sp,
            letterSpacing = tracking,
            fontFeatureSettings = figures,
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
        /** Every fade while the system's animations are off. */
        const val crossfadeMs = 90
        /** The indeterminate progress's one pass, linear: the only loop. */
        const val sweepMs = 1200
        /** Work shorter than `waitMs` shows nothing; a signal once shown stays `waitHeldMs`, so it never flickers. */
        const val waitMs = 300L
        const val waitHeldMs = 400L
        /** The longest a cold launch holds its first frame for the restored photo. */
        const val coldHoldMs = 350L
        /** A key's wait held at least this long once shown; an open's wait offers a Stop, then says what it reads. */
        const val holdMs = 400L
        const val stopAfterMs = 1000L
        const val wordsAfterMs = 1500L
        /** A granted permission's check held so it is seen before what it allowed runs. */
        const val grantHoldMs = 300L
    }

    /** The three springs as specs, for what moves outside a `Motion.kt` verb. */
    object Spring {
        val press = spring<Float>(Motion.pressDamping, Motion.pressStiffness)
        val chrome = spring<Float>(Motion.chromeDamping, Motion.chromeStiffness)
        val release = spring<Float>(Motion.releaseDamping, Motion.releaseStiffness)
    }

    /** A wait on a key: an ink arc turning in its glyph's box. */
    object SpinnerStyle {
        val size = 16.dp
        val stroke = Stroke.emphasis
        const val sweep = 270f
        /** The track's share of the arc's ink. */
        const val track = 0.25f
        const val turnMs = 900
    }

    /** A key: a raised keycap for a commit, a flat key for the rest, a bare glyph in a bar. */
    object ButtonStyle {
        /** The close disc's ×, and how long a glyph key's name stays after a long press. */
        val closeGlyph = 18.dp
        const val tipMs = 1500L
        /** A commit key: 52 tall, a full pill, its label Body Medium 20 in from its ends, an optional 20 dp glyph 8 before it. */
        val label = DS.Type.bodyMedium
        val height = Touch.commit
        /** A bar's key and pill, 44 drawn; a compact key and the close disc, 40 drawn; both in a 48 target. */
        val smallHeight = Touch.bar
        val compact = Touch.compact
        val radius = Touch.commit / 2
        val smallRadius = Touch.bar / 2
        val padding = Space.ml
        val smallPadding = Space.m
        val groupGap = Space.s
        /** The accent face with its white label; the neutral face with `ink`. */
        val accent = Colour.accent
        val neutral = Colour.control
        /** `plate`'s socket: the keys sit flush in it. */
        val socket = Studio.Keys.socket
        val plateInset = Studio.Keys.keyRing.dp
        val icon = Touch.chevron
        /** A key's glyph to its word. */
        val iconGap = Space.s
        val smallIcon = Touch.chevron
        val lamp = phone(Studio.Sliders.lamp)
        /** A keycap's socket ring, lit top wall and foot, and how far a press sinks it. */
        val ring = Studio.Keys.keyRing.dp
        // The desktop's small cap's walls, unscaled: on a phone's dense screen the full walls read as a thick rim.
        val wall = Studio.Keys.smallWall.dp
        val foot = Studio.Keys.smallFoot.dp
        val travel = Studio.Keys.keyTravel.dp
        val pressInset = Studio.Keys.keyPressInset.dp
        /** The hollow a key that is on sinks into, concentric in its cap's place. */
        val sunk = 40.dp
        /** How far a lit toggle's glyph sits lower in its well. */
        val litDrop = 0.5.dp
        /** A quiet key: its glyph, the gap to its word, and the margin its hollow keeps round them when pressed. */
        val quietIcon = 14.dp
        val quietGap = Space.s
        val quietPadding = Rhythm.gutter
        /** A screen's commit: the keycap at a thumb's size, its corners grown with it so they stay concentric. */
        val commitHeight = Touch.commit
        val commitRadius = commitHeight / 2
        /** `KEY_HOLD`: the shortest time a cap stays down, so a tap is seen. */
        const val holdMs = 140L
        /** A key at work shows it after this, its ring for at least `workingLeastMs`, its stroke and side. */
        const val workingDelayMs = 300L
        const val workingLeastMs = 400L
        /** A key at work: a Progress along its foot, `workingInset` in from its ends and its foot. */
        val workingInset = Space.ml
        val workingFoot = Space.s
        /** A key that is on: the chosen grey, never the accent. */
        val on = Colour.chosen
    }

    object SliderStyle {
        val row = Touch.target
        /** Direction §4.9: a 4 dp `chosen` track, its rest-to-value segment in `ink`, a 24 dp `cap()` knob in `ink`. */
        val track = Space.xs
        val trackFill = Colour.chosen
        val trackRadius = track / 2
        val knobWidth = Space.l
        val knobHeight = Space.l
        val knobRadius = knobHeight / 2
        /** The knob's size as the touch target's share, kept for callers; the whole row takes the finger. */
        const val knobTouch = 1f
        val knobGrow = Space.xs / 2
        val grip = phone(Studio.Sliders.grip)
        val gripGap = phone(Studio.Layout.spaceXs)
        val wall = (Studio.Keys.smallWall - 1).dp
        val foot = (Studio.Keys.smallFoot - 1).dp
        val knob = Colour.ink
        val knobEdge = Studio.Sliders.black
        val gripInk = Studio.Sliders.gripInk.first
        val metalDark = Studio.Sliders.metal.first
        val metalLight = Studio.Sliders.metal.second
        const val rampStart = 0.45f
        const val rampEnd = 0.9f
        /** A rail of hues rests this faint at its ends and clear `hueReach` in; the hand brings it out whole. */
        const val hueRest = Studio.Sliders.hueRest
        const val hueReach = Studio.Sliders.hueReach
        val shade = Studio.Sliders.railShade.first
        val edge = Studio.Sliders.trackEdge
        val lip = Studio.Sliders.wellLip.first
        /** The rest's tick and a notch's, shorter and fainter. */
        val restTick = Space.sm
        val notchTick = phone(Studio.Sliders.ticks.second)
        val notchInk = Studio.Sliders.notchInk
        val labelGap = Space.xs
        /** Held this long on a control's first line without moving, the photo shows without it; its knob's ghost there. */
        const val holdMs = 350L
        const val ghost = 0.4f
    }

    object SectionStyle {
        val inset = Touch.edge
        val before = Space.m
        val after = Space.m
        val gap = Space.s
        val chevron = Touch.chevron
        /** A block title's groove a line above its letters, its lit edge a line below. */
        val groove = Studio.Surfaces.groove
        val grooveLight = Studio.Surfaces.grooveLight
        val engrave = Studio.Surfaces.engrave.dp
    }

    /** The settings panel: a block's head, its fold's chevron at the end, and the cue on the row the hand left lit. */
    /** The panel's block head (direction §4.6): a 56 dp disclosure row, its chevron, its count pill, its press fill. */
    object PanelStyle {
        val head = Touch.row
        val chevron = Touch.chevron
        /** The row's fill inset from the panel's edge, on the ground in `surface`, its corner the ground's 16. */
        val pressBleed = Rhythm.rowInset
        val pressFill = Colour.surface
        val pressRadius = Corner.band
        /** The count pill of values off rest: Caption Medium `ink2` on `control`, 24 tall, 8 before the chevron. */
        val count = Space.l
        val countPad = Space.s
        val countFill = Colour.control
        /** The open block's air above and under it. */
        val open = Space.s
        /** A row the hand left lit: a line the row's height a step inside the edge, in `ink`, never the accent. */
        val cueWidth = Stroke.emphasis
        val cueInset = Space.s
        val cueInk = Colour.ink
        const val cueHoldMs = 900L
        val reasonGap = Space.xs
        val reasonChevron = Space.m
        val reasonKey = Touch.target
    }

    /** A row that does one thing at a sheet's end: its title and note, a glyph at its end, a fill under the finger. */
    /** A row that does one thing in a sheet or menu: 56 tall, a 20 dp glyph, the press fill `control` inset 8, corner 12. */
    object ActionRowStyle {
        val height = Touch.row
        val glyph = Touch.chevron
        val pressFill = Colour.control
        val pressRadius = Corner.well
    }

    object TabsStyle {
        val height = Touch.target
        val radius = Touch.target / 2
        val inset = Studio.Surfaces.tabsInset.dp
        val pillRadius = Touch.target / 2
        val shade = Studio.Surfaces.tabsShade
        val reach = Studio.Surfaces.tabsReach.dp
        val drop = Studio.Surfaces.tabsDrop.dp
        val wellEdge = Studio.Surfaces.wellEdge
        /** The hollow's floor, and the chosen option's `cap()` face (3.38:1 to the ground). */
        val floor = Studio.Palette.canvas
        val pill = Colour.chosen
    }

    /**
     * KEYCAP (`cap`) acts: Button, the tabs' pill, the knobs. HOLLOW (`Hollow`) holds: Tabs, the switch's slot, the rail,
     * ValueRow, a sunk key. VEIL (`veil`) floats: the trouble card, Dialog, the notice, the sheets, the readout, Tag.
     */
    enum class Material { KEYCAP, HOLLOW, VEIL }

    /** The hollows' recipes, one set a well: today's tabs' well is the reference every other follows. */
    object HollowStyle {
        /** A well: its floor, its lit lip under its foot, its rim's shade and edge; the defaults are the tabs'. */
        data class Set(
            val floor: Color,
            val lip: Color,
            val shade: Color,
            /** How far down the shade reaches, the whole well if null. */
            val reach: Dp?,
            val edge: Color,
            /** The rail's lip fades to this under its foot: the studio's rail lip is a gradient, the tabs' a flat line. */
            val lipFoot: Color? = null,
            /** How far under the foot the lip shows: the rail's two dp, as the studio's slider well rises its lip. */
            val lipRise: Dp = Stroke.hairline,
            /** How many pixels the lip's corners round wider: the rail's lip, two dp deep, flares past its thin well. */
            val lipFlare: Float = 0f,
            /** A shade blurred and dropped is an inner shadow; unblurred, a gradient over `reach`. */
            val blur: Dp = 0.dp,
            val drop: Dp = 0.dp,
            /** The edge's line inside the border, or across it: the rail strokes its border, as the studio's track. */
            val edgeInside: Boolean = true,
        )

        /** A control's well, depth 1: the hollow's floor under the tabs' shade, edge and lip. */
        val control = Set(
            floor = Colour.hollow,
            lip = SliderStyle.lip,
            shade = TabsStyle.shade,
            reach = TabsStyle.reach + TabsStyle.drop,
            edge = TabsStyle.wellEdge,
        )
        /** The tabs' own, on the ground's floor, as they stand. */
        val tabs = control.copy(floor = Colour.ground)
        /** A switch's slot: its shade reaches without the tabs' drop. */
        val slot = tabs.copy(reach = TabsStyle.reach)
        /** A slider's rail: shaded down its whole height, its edge across its border, its lip a gradient a step deep. */
        val rail = Set(
            floor = DS.Colour.chosen,
            lip = SliderStyle.lip,
            shade = Color.Black.copy(alpha = SliderStyle.shade),
            reach = null,
            edge = SliderStyle.edge,
            lipFoot = Studio.Sliders.wellLip.second,
            lipRise = 2.dp,
            lipFlare = 1f,
            edgeInside = false,
        )
        /** A tray, depth 0.5: the ground's floor, a soft inner shade, the lip at half its light, no edge stroked. */
        val tray = Set(
            floor = Colour.ground,
            lip = SliderStyle.lip.copy(alpha = SliderStyle.lip.alpha / 2),
            // The phone's own: the studio draws no blurred well.
            shade = Color(0x40000000),
            reach = null,
            edge = Color.Transparent,
            blur = 4.dp,
            drop = Stroke.hairline,
        )
        /** A well's floor under the finger, a step toward the raised grey. */
        val pressedFloor = Color(0xFF121212)
    }

    /** A veil floating a fact: the raised grey, a lit hairline inside its top, the shadow it casts by what it is. */
    /** A floating surface (direction §2.2): `surface`, its lit top hairline, its float shadow y 4 blur 16 black 60 %. */
    object VeilStyle {
        /** Its fill's opacity: surfaces are opaque. */
        const val over = 1f
        val hairline = Colour.lit
        val hairlineDrop = Stroke.hairline
        val sheetShadow = Colour.shadow
        val sheetBlur = Space.m
        val floatShadow = Colour.shadow
        val floatBlur = Space.m
        val floatDrop = Space.xs
    }

    /** A group of rows: a card one step above what it lies on, the veil's hairline, no shadow. */
    /** A card of rows: `surface`, corner 20, its rows inset 8. */
    object GroupStyle {
        val gap = Space.sm
        val radius = Corner.card
        val padding = Rhythm.rowInset
    }

    /** A value that opens a picker, in a control's well. */
    /** A readout's lean, a word's space from its value. */
    object FigureStyle {
        val lean = Space.xs
    }

    /** A value row (direction §4.5): 56 tall, its fill inset 8, its text 12 inside, the value 8 before a 20 dp chevron. */
    object ValueRowStyle {
        val height = Touch.row
        val inset = Rhythm.rowInset
        val padding = Rhythm.rowText
        val chevron = Touch.chevron
        val gap = Space.s
    }

    /** The phone's keycap of one shape (`cap`): its walls are blurred inner shadows in each wall's tint. */
    object CapStyle {
        /** The walls' blur, Android's radius: its Gaussian's sigma is `sigma` of it, moved `reach` of it inward. */
        val blur = 3.dp
        const val sigma = 0.577f
        const val reach = 0.6f
        /** A pressed cap's walls, as a share of its rest's blur. */
        const val pressed = 0.7f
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
        /** The carousel's ticks: `loud` to `slow` rows a second, `soft` from `fast`, every other row past `skip`. */
        const val slow = 4f
        const val fast = 20f
        const val skip = 25f
        const val loud = 1f
        const val soft = 0.3f
        /** The rows a walk crosses before its rest lands, a fling always landing. */
        const val landRows = 3
        /** The share of a span that counts as standing on a limit. */
        const val on = 1e-4f
        /** A bound re-armed once the hand is this share of its span back from it. */
        const val rearm = 0.01f
        /** The share a pinch may fall short of what it asked before the engine is read as holding it at a bound. */
        const val held = 0.001f
    }

    /**
     * A switch (direction §4.9): Material's 52 × 32 in a 48 target. OFF, the owner's hollow slot with a 16 dp `chosen`
     * thumb; ON, a `switchOn` track and a 24 dp `cap()` thumb in `surface`; 28 under the finger.
     */
    object SwitchStyle {
        val width = Space.xxl + Space.xs
        val height = Space.xl
        val thumbOff = Space.m
        val thumbOn = Space.l
        val thumbPressed = Space.l + Space.xs
        val inset = Space.xs
        val offThumb = Colour.chosen
        val onTrack = Colour.switchOn
        val onThumb = Colour.surface
        /** The old slot's sizes, for the hollow's recipe. */
        val slot = height
        val travel = width - height
    }

    object FieldStyle {
        val height = Touch.target
        val radius = Corner.well
        val padding = Rhythm.rowText
    }

    /** A passing fact on the chrome's edge: a pill that floats in, stays its life and leaves, or is swiped away. */
    /**
     * The snackbar (direction §4.14): `ink` fill, Body `ground` words, its action Body Medium `ground` (never blue),
     * corner 16, at least 48 tall, 8 above whatever floats at the foot; 4 s, 6 s with an action.
     */
    object NoticeStyle {
        val fill = Colour.ink
        val radius = Corner.band
        /** The orientation offer comes down from `slide` above its rest and leaves `exit` up. */
        val slide = Space.l
        val exit = Space.sm
        const val exitMs = DS.Motion.fadeOutMs
        const val swapMs = DS.Motion.fadeInMs
        val height = Touch.target
        val padding = Space.m
        val glyph = Touch.chevron
        val minWidth = 160.dp
        val maxWidth = Tokens.Control.noticeWidth
        /** Its words wrap, never an ellipsis. */
        const val lines = Int.MAX_VALUE
        val paddingV = Space.sm
        /** Its air above what floats at the foot. */
        val below = Rhythm.float
        /** It comes up from this share of its height below its rest. */
        const val from = 0.5f
        /** Its life before the system's accessibility timeout stretches it: 4 s, 6 s with an action. */
        const val life = 4000L
        const val longLife = 4000L
        const val actionLife = 6000L
        const val long = 40
        /** A swipe past this, or any fling, sends it away. */
        val swipe = Space.m
    }

    /** A fault said whole: what happened, what is kept, what to do, the engine's words folded under Details. */
    object TroubleStyle {
        val margin = Rhythm.float
        val maxWidth = Tokens.Control.noticeWidth
        val radius = Corner.sheet
        val padding = Rhythm.rowInset + Rhythm.rowText
        /** The screen under it, dimmed in the canvas's own grey, never the system's. */
        val scrim = Colour.scrim
        /** Over the navigation bar. */
        val lift = Space.sm
        /** It rises from this share of its height below its rest. */
        const val rise = 0.25f
        val keptGap = Space.s
        val detailsGap = Space.sm
        val keyGap = Space.l
        val keysGap = Space.s
        val detailsRow = Touch.row
        val chevron = Touch.chevron
        /** The fade at the foot of the engine's words while more lies under it. */
        val reasonFade = Space.sm
        const val reasonLines = 6
        const val shortReasonLines = 3
        /** A window less tall than this folds the reason shorter and the privacy line into Details. */
        val shortWindow = 360.dp
        val key = Touch.commit
        val foot = Touch.target
        val shareGlyph = Touch.chevron
        /** The same reason again within this is not shown again. */
        const val repeatMs = 10_000L
    }

    /**
     * A sheet's anatomy: its title at the gutter under `top`, the close keycap at its right, its actions `actions` under
     * it; the body scrolls between faded edges, the keys at its foot. Its wells round at its corner less `nest`.
     */
    /**
     * A notice in the screen's flow, a capsule on the raised step: one line, or a second for what to do; a close key at
     * its end, a text key before it when the fact has more to show.
     */
    object InlineNoticeStyle {
        val height = 44.dp
        val tall = 60.dp
        val fill = DS.Colour.surface
        val glyph = Studio.Layout.icon.dp
        val glyphInk = DS.Colour.ink2
        /** The close key's side, the capsule's height, so the glyph sits in a square of its own. */
        val close = height
        val padding = Space.m
        /** Above and below its words, once they run past one line. */
        val lines = Space.sm
        val keyPadding = Space.s
        /** Coming in, it slides this far down as it fades in. */
        val slide = Space.s
        /** Its air above, under the words it follows. */
        val above = Space.s
        /** How long a notice that needs nothing stays. */
        const val lifeMs = 8_000L
    }

    object SheetStyle {
        /** Direction §4.8: `surface`, corner 28, 8 from the sides and the bottom inset; text 20 inside (row fill 8 + 12). */
        val padding = Rhythm.rowInset + Rhythm.rowText
        val gap = Space.m
        val radius = Corner.sheet
        val top = DS.Rhythm.content
        val actions = Space.m
        /** The body's edges fade out: under the head once it has scrolled, over the foot while more lies under it. */
        val headFade = Space.sm
        val footFade = Space.l
        val nest = Rhythm.gutterWide
        /** A resting sheet floats this far in from the sides and above the strip, which stays in view under it. */
        val float = Space.s
        /** Its rests, shares of the room between the bar's foot and the strip's top; the photo keeps `photoLeast`. */
        const val peek = 0.40f
        const val half = 0.60f
        val photoLeast = 120.dp
        /** The canvas left between the photo and a sheet's edge. */
        val photoAir = Space.m
        /** Under this much room the photo gives way and the sheet takes it whole. */
        val photoGone = 80.dp
        /** Let go past this share of the way to its next rest, or flung faster than `flingClose` a second, it goes on. */
        const val closeShare = 0.25f
        val flingClose = 1200.dp
        /** The handle, wider while held, `handleTop` under the sheet's top, centred in the `grip` band a thumb drags. */
        val handle = 36.dp
        val handleThick = Space.xs
        val handleHeld = 44.dp
        val handleTop = Space.s
        val grip = Space.xl
        /** On a phone on its side: the export card's width and its inset from the top, the foot and the strip. */
        val side = 320.dp
        val sideInset = Space.sm
        /** A maker's name over its stocks: air above it, less under it. */
        val brandTop = Space.m
        val brandBottom = Space.s
        /** A row's lifted ground, held in from the sheet's sides. */
        val rowInset = Space.s
        val handleWidth = 36.dp
        val handleHeight = 4.dp
        val handleInk = Colour.chosen
        /** A picked row's check, popping in from this share of its size. */
        val check = Touch.chevron
        const val popFrom = 0.6f
        /** A floating sheet: its margins to the screen's sides and foot, its corners all round, its widest. */
        val margin = Space.s
        val floatRadius = Corner.sheet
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
        /** A pick's check seen landing before the sheet goes. */
        const val pickedMs = 180L
    }

    /** Prepare's first step on one page: its fixed parts, and how it gives room back before it scrolls. */
    object PrepareStyle {
        /** The flat-field ONI found, large, then smaller on a short screen. */
        val foundTile = 112.dp
        val foundTileSmall = 96.dp
        /** A column's widest on a phone on its side, the gutter between two, and the commit key's widest there. */
        val column = 480.dp
        val columnGap = 32.dp
        val pillMax = 360.dp
        /** The fade over words scrolling under the foot. */
        val fade = 32.dp
        /** The air between sections, then the step it gives back to on a short screen. */
        val air = DS.Rhythm.section
        val airTight = Space.l
        /** Label to its control; the header's line under the top. */
        val label = Space.s
        val top = Space.s
        /** The header's line to the title under it, on both steps. */
        val headGap = Space.s
        /** The commit key's line above the screen's foot. */
        val foot = Space.m
        /** Under this font scale or above this window height the page never scrolls. */
        const val scrollScale = 1.3f
        val scrollHeight = 360.dp
        const val commitAtLeast = 3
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
        /** The column's line under the top of the screen, and the air under its title. */
        val headTop = Space.sm
        val titleBottom = Space.m
        /** The widest the column's one key grows. */
        val keyMax = PrepareStyle.pillMax
        /** The fade over words scrolling under the foot. */
        val fade = PrepareStyle.fade
        /** The column's words leaving and coming: how far they slide, how long each takes, the wait before they come. */
        val shift = Space.l
        const val outMs = 160
        const val inMs = 220
        const val inDelayMs = 60
        /** The window fading onto the film, and the film's tint turning to grey and back. */
        const val windowMs = 200
        const val tintMs = 220
        /** The thumbnail at the flat-field row's end. */
        val thumb = 32.dp
        /** A frame not read yet stands at a 35 mm frame's shape. */
        const val blankAspect = 1.5f
    }

    /** The flat-field strip: square tiles of photos, the None tile dashed, one ring round the one chosen. */
    object FlatStyle {
        val tile = 88.dp
        val gap = Space.s
        val radius = Corner.tile
        val well = Color(0xFF141414)
        val ring = Stroke.emphasis
        val ringGap = 3.dp
        val ringInk = Color(0xEBFFFFFF)
        /** A tile's number under it, and the line it takes. */
        val numberGap = Space.xs
        val numberLine = 14.sp
        /** The None tile: its dashes and gaps, their stroke and ink, its glyph. */
        val dash = 6.dp
        val dashGap = 4.dp
        val dashStroke = 1.5.dp
        val dashInk = Color(0x3DFFFFFF)
        val noneGlyph = 20.dp
        /** The found photo's words beside it, and the key under them a thumb takes. */
        val beside = Space.m
        val key = 44.dp
        /** The trade name's tag beside the caption: its outline and ink, its height and padding. */
        val tagEdge = Color(0x24FFFFFF)
        val tagHeight = 18.dp
        val tagPad = 6.dp
        /** The ring drawn round once a roll, then the wait before it starts. */
        const val drawMs = 420
        const val drawDelayMs = 250L
        /** A held tile's peek: the window's share it grows to, its tallest, its corners, the ground under it. */
        const val peekWidth = 0.88f
        const val peekHeight = 0.7f
        val peekRadius = Corner.band
        val peekScrim = Color(0xB3000000)
        /** A tile under the finger. */
        const val pressed = 0.96f
    }

    /** The export sheet and the strip's marks while it writes. */
    object ExportStyle {
        /** The folder chip, its glyph and its sides, a tile's check, a single photo's thumbnail and the View key beside Share. */
        val chip = 32.dp
        val chipIcon = 16.dp
        val chipPadding = Space.sm
        val check = 14.dp
        val checkStroke = 1.75.dp
        val checkInset = Space.xs
        val checkDisc = Color.Black.copy(alpha = 0.6f)
        val thumb = 72.dp
        const val thumbPx = 216
        val thumbRadius = Corner.tile
        val view = 112.dp
        /** The stroke tracing round the tile being written, its spring, and its close and fade once the file lands. */
        val stroke = Stroke.emphasis
        const val strokeDamping = 1f
        const val strokeStiffness = 200f
        const val closeMs = 120
        const val fadeMs = 160
        /** A tile waiting, and the flat-field set aside. */
        const val waitingAlpha = 0.4f
        const val asideAlpha = 0.25f
        /** A written tile's landing: it swells to `pop` and settles; its check pops in. */
        const val pop = 1.04f
        const val popInMs = 80
        const val landDamping = 0.5f
        const val landStiffness = 600f
        const val checkDamping = 0.6f
        const val checkStiffness = 500f
        /** A tile changed since its file was written: a hollow ring this wide in white at this share. */
        val changed = 6.dp
        const val changedInk = 0.7f
        /** The strip follows the photo written, unless a hand moved it this recently. */
        const val followAfterMs = 4_000L
        /** The idle card's air between its two choices, the note under it, and the key above the foot. */
        val choices = DS.Rhythm.content
        val note = Space.sm
        val above = Space.sm
        /** The count arriving at its end, a single photo's groove filled over at least this long. */
        const val countMs = 500
        const val singleMs = 650
        /** The key's number rolling as the choice changes. */
        val roll = Space.s
        val figure = 56.sp
        val figureLine = 56.sp
        val figureSide = 36.sp
        val figureSideLine = 36.sp
        /** Under this content width the figure takes its side size. */
        val figureFits = 320.dp
        val figureTracking = (-0.02).em
        val chipRadius = 16.dp
        val chipGlyph = 16.dp
        /** The head's close keycap, View's keycap beside Share, the gap over the foot. */
        val close = 40.dp
        val gap = Space.s + Space.xs
        val chevron = 12.dp
        /** The log's privacy line under its key. */
        val privacy = 11.sp
        const val detailsLines = 6
    }

    /** A key held to act (`HoldKey`): how long, its sweep's shade of the face, its drain, its hint's time. */
    object HoldStyle {
        val height = ButtonStyle.height
        const val holdMs = 600
        /** The face that sweeps across while held: lit, the words over it dark. */
        val fill = DS.Colour.ink
        const val drainDamping = 1f
        const val drainStiffness = 400f
        const val hintMs = 1_500L
        /** A press shorter than this is a tap: the hint says to hold. */
        const val tapMs = 200L
    }

    /**
     * The roll's strip under the photo: tiles of each frame's own shape sliding through the gate, a keycap pad fixed in
     * its middle, the edge print under them; and Prepare's flat-field picker, its tiles alike and the chosen one ringed.
     */
    object StripStyle {
        /** Direction §4.10. Upright: 8 over the tiles, tiles 52 tall, 6, the number line, 6: 88 at font scale 1. */
        val band = 88.dp
        val top = Space.s
        val tile = 52.dp
        val under = 6.dp
        val numberLine = Space.m
        val foot = 6.dp
        val gap = Space.xs
        /** On its side: 12 each side of tiles 64 wide, frames 8 apart, each number under its tile. */
        val column = 88.dp
        val columnTile = 64.dp
        val columnSide = Space.sm
        val columnGap = Space.s
        /** A frame's width over its height as a tile shows it, held between an upright and a wide frame; 3:2 unread. */
        const val aspectMin = 0.66f
        const val aspectMax = 1.6f
        const val aspectUnknown = 1.5f
        val radius = Corner.tile
        /** The open frame's flat pad, 4 larger than its tile all round, radius 10. */
        val rim = Space.xs
        val padRadius = Corner.pad
        val padFace = DS.Colour.chosen
        /** The state marks in a tile's top-right corner, 4 inside: the unmeasured dot ringed in ground, the exported check. */
        val markInset = Space.xs
        val dot = 6.dp
        val dotRing = 1.5.dp
        val check = Space.sm
        val checkStroke = 1.5.dp
        /** How far the tiles dissolve into the ground at an end with more to scroll. */
        val fade = Space.l
        /** A release slower than this, a second, is no flick: the nearest frame takes the gate. */
        val flick = 400.dp
        /** How long the roll rests on a frame before it opens. */
        const val restMs = 250L
        /** A tile's picture fading in once drawn, opacity only. */
        const val revealStaggerMs = 40L
        const val revealWindowMs = 100L
        const val developMs = Motion.fadeInMs
        /** A stand-in giving way to the picture it stood for. */
        const val handoverMs = 160
        /** A tile still to draw: a still skeleton, never breathing. */
        val skeleton = Color(0x1FFFFFFF)
        /** The flat-field picker's tiles, three by two, and the chosen one's ring a step out from it. */
        val pickTile = 104.dp
        val pickHeight = pickTile * 2 / 3
        val pickRing = Stroke.emphasis
        val pickRingGap = Space.xs
        val pickRingInk = Studio.Palette.text
        val ring = Stroke.emphasis
        val ringGap = Space.xs
        val ringInk = Studio.Palette.text
        val hover = Studio.Sliders.marker
        /** The room kept round every tile for the chosen one's ring, and the ring's least air to anything past it. */
        val ringRoom = pickRingGap + pickRing
        /** The band under each tile its work mark stands in, at its right: grey, never blue, never over the photo. */
        val markBand = 12.dp
        val markInk = DS.Colour.ink2
        val markDot = 4.dp
        val markCheckWidth = 7.dp
        val markCheckHeight = 5.dp
        val markCheckStroke = 1.25.dp
        val markRing = 5.dp
        val markRingStroke = 1.dp
        /** An export's written marks popping in, from the open tile outwards, one `markStaggerMs` after the last. */
        const val markFrom = 0.6f
        const val markDamping = 0.6f
        const val markStiffness = 800f
        const val markStaggerMs = 30L
    }

    /**
     * The editor (direction §3.1–3.2): bands top to bottom upright, the stage, the strip and a column side by side on its
     * side; the bar's disc, capsule and pill; the panel under them.
     */
    object EditorStyle {
        val bar = Touch.row
        val strip = StripStyle.band
        val panelLeast = 168.dp
        /** The stage's most, a share of the height between the insets; the photo fitted 8 inside it. */
        const val stageShare = 0.48f
        val stageInset = Rhythm.float
        /** On its side, the column at the right: 320 under 640 of window, never past 400. */
        val column = 360.dp
        val columnNarrow = 320.dp
        val narrowWindow = 640.dp
        val columnMost = 400.dp
        /** From this width the editor takes its side-by-side layout in any orientation. */
        val wideFrom = 600.dp
        /** Back's disc, the glyph capsule and the Export pill, 44 drawn in 48 targets, 8 apart. */
        val disc = Touch.bar
        val capsulePad = Space.xs
        val barGap = Space.s
        /** Export's face inside its target, so its edge and Back's disc stand as far from either side. */
        val faceInset = (Touch.target - Touch.bar) / 2
        /** The bar's keys from the screen's side: their glyphs' discs on the gutter. */
        val barSide = Rhythm.gutter - (Touch.target - Touch.bar) / 2
        /** The docked menu from the screen's sides and the bottom inset, its half keys inside its card. */
        val menuMargin = Rhythm.float
        val menuInset = Rhythm.rowInset
        /** The menu's Pivoter and Miroir: two half keys a row tall, concentric in the card. */
        val halfKey = Touch.row
        val halfRadius = Corner.inner(Corner.card, Rhythm.rowInset)
        /** The Export pill takes its word from this window width at font scale 1; a disc otherwise. */
        val pillFrom = 400.dp
        const val pillScale = 1.0f
        /** The open photo's tile is copied from the screen this long after its last edit. */
        const val retileMs = 600L
        /** No gap: a row laid against the next. */
        val flush = 0.dp
        /** An open block keeps 8 above and below it. */
        val openGap = Space.s
        /** A slider row: its label line, then its 48 band. */
        val sliderLine = Space.l
        /** Held this still on a slider's band, the drag runs at a quarter of the finger's travel. */
        const val fineMs = 400L
        const val fine = 0.25f
        /** A ramp slider's ramp, along its whole track. */
        val ramp = 6.dp
        /** A typed value is found on its track in this many halvings. */
        const val entrySteps = 18
    }

    /**
     * Rotate and Mirror moving the photo: a snapshot turned and flipped over the stage's ground, handed back to the
     * engine's frame once it lays the new geometry, on `Motion`'s SETTLE and REVEAL; the fade is HANDOVER (w1-06's
     * `DS.Spring.HANDOVER` once it lands).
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
        val corner = phone(Studio.Canvas.cropCorner)
        val cornerStroke = phone(Studio.Canvas.cropStroke)
        val edge = Studio.Canvas.guideLine.dp
        val halo = Studio.Canvas.cropHalo.dp
        val haloInk = Studio.Canvas.contrastIdle
        /** The note's line under the step's title. */
        val noteTop = Space.xs
        val ink = DS.Colour.ink
        /** The white's share at rest; a hand on the window brings it whole. */
        const val inkRest = 0.9f
        val veil = Colour.ground
        const val veilRest = 0.60f
        const val veilHeld = 0.68f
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
        /** A side held at a limit is felt again once it has come this share of the frame back. */
        const val rearm = 0.01
        /** The default window and the least a side may be, as shares of the frame. */
        const val inset = 0.08
        const val least = 0.05
        /** A step of the window's accessibility actions, each side. */
        const val nudge = 0.02
        /** A frame read longer than this says it is reading; an undo is offered this long. */
        const val readingMs = 600L
        const val undoMs = 4000L
        /** The step's key before any frame is read: its accent faint, never grey. */
        const val waiting = 0.4f
        /** A window decided: the canvas over what it leaves out, its edge a faint hairline, its corners alone bracketed. */
        val decidedVeil = Colour.ground.copy(alpha = 0.55f)
        val decidedEdge = DS.Colour.ink.copy(alpha = 0.35f)
        val bracket = Stroke.emphasis
        val bracketInk = DS.Colour.ink
        /** The brackets before the engine has begun. */
        const val bracketsWaiting = 0.6f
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
        /** How far a digit travels as it rolls. */
        val roll = Space.s
    }

    /**
     * The roll as Prepare reads it: a strip of film, its base, its perforations and its edge print, each frame's
     * negative landing in it as it is measured, the last one large under the measuring window's beam.
     */
    object FilmStyle {
        const val beamMs = 1600
        /** A colour negative's base under the panel's light: its orange mask, deep; a black and white base's grey. */
        val base = Color(0xFF24160C)
        val monoBase = Color(0xFF1E1E1E)
        /** The edge print, Kodak's amber on a colour base, light grey on a black and white one. */
        val edgeInk = Color(0xFFE3A257)
        val monoEdgeInk = Color(0xFFA8A8A8)
        val hole = Studio.Palette.canvas
        val frameWidth = 108.dp
        val frameHeight = 72.dp
        val frameGap = 6.dp
        val frameRadius = Corner.tile
        /** The band each side the perforations run in, a hole's size and the pitch between two: eight a frame, as 35 mm. */
        val rail = 14.dp
        val holeWidth = 7.dp
        val holeHeight = 8.dp
        val holeRadius = 2.dp
        val holePitch = (frameWidth + frameGap) / 8
        /** A frame not yet measured: the base darkened by the canvas, ringed faintly in the edge print's ink. */
        val pending = Colour.ground.copy(alpha = 0.6f)
        const val pendingEdge = 0.12f
        /** The flat-field's frame: a hollow ring this wide in the edge print's ink at this share. */
        val flatMark = 10.dp
        const val flatInk = 0.40f
        /** The gauge under the film: its fill and track, their inks, and its gap under the film. */
        val gauge = 2.dp
        val gaugeTrack = 1.dp
        val gaugeInk = DS.Colour.ink.copy(alpha = 0.85f)
        val gaugeTrackInk = DS.Colour.ink.copy(alpha = 0.06f)
        val gaugeGap = 6.dp
        /** The film fades to the canvas over this much at either end. */
        val fade = Space.m
        /** A drag lets the film be read: its following waits this long after the hand leaves. */
        const val followAfterMs = 4_000L
        /** A hole's corners as a share of its height: a soft square, trimmed by hand. */
        const val holeRound = 0.35f
        /** A frame left out of the roll's measure is shown at this share. */
        const val unvoted = 0.80f
        /** A new figure rises from this share of its height as the last leaves upward. */
        const val countRise = 0.5f
        /** A frame's negative growing in as it lands. */
        const val landMs = 420
        const val landFrom = 0.85f
        /** The gap between two landing ticks: a burst read in one poll is felt once. */
        const val landTickMs = 250L
        /** The readout's words changing: the old rising out, the new fading in; how far a name and a time rise. */
        const val readoutInMs = 220
        const val readoutOutMs = 180
        val nameRise = Space.s
        val timeRise = 6.dp
        /** The header's air under the screen's top and over the hero. */
        val head = DS.Rhythm.content
        /** The readout's gaps: the name over the count, the count over the film, the film over Stop. */
        val nameGap = Space.xs
        val countGap = Space.m
        val stopGap = Space.l
        /** The leave hint: this far above Stop, once, so long after a Prepare began and only for a finish this far off, held so long. */
        val hintGap = Space.s
        const val leaveAfterMs = 30_000L
        const val leaveOverMs = 3 * 60_000L
        const val leaveHoldMs = 12_000L
        /** Frames landed while the app was away grow in this far apart once it is back. */
        const val catchUpMs = 40L
        /** The count, in the title face, and how high its figures slide as one turns. */
        val count = 64.sp
        val countLine = 64.sp
        /** The beam passing down the window while a photo is read: its glow and its line. */
        val beamGlow = 36.dp
        val beamLine = 2.dp
        const val beamGlowInk = 0.30f
        /** The light table under the negative, its glow reaching this far past the frame at this share of white. */
        val tableGlow = 28.dp
        const val tableInk = 0.28f
    }

    /**
     * The roll ready on the Preparing screen, in ms from the finale's start: the marks fading, the big frame developing,
     * the strip's frames wiping to positives one after another, a check for the total, then the editor.
     */
    object FinaleStyle {
        /** How long the positives are waited for before the finale plays as a plain crossfade. */
        const val waitMs = 1500L
        const val fadeMs = 300f
        const val heroMs = 400f
        const val wipeMs = 240f
        const val staggerMs = 60f
        /** The total leaving, this far down, as the check comes in. */
        const val totalOutMs = 150f
        val slide = 8.dp
        const val eyebrowMs = 200f
        /** The editor opens this long after the start. */
        const val totalMs = 1200f
        /** With animations off: one crossfade, and the editor this long after the start. */
        const val reducedMs = 200f
        const val reducedOpenMs = 600f
        /** A finale reached while away: the stop key giving way to the open key. */
        const val heldMs = 200f
        /** The check's disc in white at this share, its glyph, and its spring in from this scale. */
        val check = 24.dp
        val checkGlyph = 14.dp
        const val checkFill = 0.16f
        const val checkFrom = 0.8f
        const val checkDamping = 0.6f
        const val checkStiffness = 500f
    }

    /**
     * The turned dial's readout over the photo's foot: one height for every kind of control, its padding, line and
     * control each a token, so the photo's foot never jumps.
     */
    object ReadoutStyle {
        val padTop = 10.dp
        val line = 20.dp
        val control = 44.dp
        val padBottom = 8.dp
        val height = padTop + line + control + padBottom
        val pad = 18.dp
        /** A well on the control's line, inset at its sides as the line is at its foot: concentric with the capsule. */
        val wellPad = padBottom
        val radius = Corner.sheet
        /** Its width: the photo's less `margin`, at most `widthMax`; below `narrow`, less `narrowMargin`. */
        val widthMax = 360.dp
        val margin = 32.dp
        val narrow = 320.dp
        val narrowMargin = 24.dp
        /** Its foot above the photo area's, upright and on its side. */
        val lift = 24.dp
        val liftSide = 16.dp
        /** How far it rises as it comes, sinks as it goes, and its content slides as another dial takes it. */
        val enter = 12.dp
        val exit = 6.dp
        val swap = 6.dp
        /** A rail's hues at this share of their chroma, whole `reveal` past the knob's sides, feathered over `feather`. */
        const val chroma = 0.55f
        val reveal = 12.dp
        val feather = 8.dp
        /** How long it stays once a turn ends or a finger leaves it, after a pick with no turn, and after an undo. */
        const val afterTurnMs = 2500L
        const val afterPickMs = 1000L
        const val afterUndoMs = 1200L
    }

    /**
     * The photo's own gestures: the carousel a vertical drag walks, its rows and the travel a row takes, the detent a
     * sideways drag crosses for an option, and the readout laid over the photo while a value turns.
     */
    object DialStyle {
        val inset = Space.m
        val scrim = Color(0xB3000000)
        const val fade = 0.16f
        const val floor = 0.1f
        const val pop = 1.045f
        const val popDamping = 0.42f
        const val popStiffness = 700f
        val blockTrack = 2.sp
        const val readoutMs = 1000L
        const val fadeMs = 220
        val readoutWidth = 420.dp
        const val sheetShare = 0.62f
        val item = phone(32f)
        val step = phone(22f)
        val detent = phone(36f)
        val width = 340.dp
        /** On its side, the column's lead from the rail. */
        val columnLead = Space.l
        /** The lens the lit row lies in, a breath taller than a row, as wide as the column. */
        val lens = item + Space.xs
        /** The words' inset from the lens's ends, so label and value stand on two straight verticals. */
        val textInset = Rhythm.gutter
        /** A parameter changed on this frame: a dot of primary ink this far left of its label. */
        val dot = 4.dp
        val dotGap = Space.s
        /** The least air between a label and its value. */
        val labelGap = Space.m
        /** The lit words' x-height midline stands this far above the lens's middle: its optical centre. */
        val lift = 1.dp
        /** A slow step swells the lens a breath; a landing squashes it once, wider and lower, then lets it go. */
        const val swell = 1.015f
        const val landX = 1.03f
        const val landY = 0.97f
        const val landInMs = 60
        /** Above this pace, in rows a second, the column glides and the lens holds still. */
        const val glideRows = 3f
        /** The drum: a row's lean per row away and its most, its shrink per row and its least, the eye's distance. */
        const val tilt = 11f
        const val tiltMax = 55f
        const val shrink = 0.035f
        const val shrinkFloor = 0.82f
        const val camera = 24f
        /** The whole track in this share of the photo's width at speed; slow, a fifth of that, in finger speed dp per ms. */
        const val reach = 1.1f
        const val fine = 0.2f
        const val fineSpeed = 0.12f
        const val fastSpeed = 0.7f
        /** The share of the track round a rest that catches the knob, and the wider share it must leave to be let go. */
        const val magnet = 0.012f
        const val magnetOff = 0.02f
        /** How far past a detent's half the finger goes before it is crossed, in detents, either way. */
        const val detentHold = 0.15f
        /** A flick's glide: its friction and the least speed, in rows a second, that glides; the column's stay. */
        const val friction = 1f
        const val flingFloor = 1.5f
        const val lingerMs = 450L
        /** The full panel docked beside a photo on its side. */
        val sheetSide = 380.dp
        /** The bar as a rail down the photo's left on a phone on its side. */
        val railGap = Space.m
        /** How long a hold on a control at rest says so, and its tag's gap above the readout. */
        const val atRestMs = 1000L
        val peekGap = 6.dp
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
        val ends = Space.l
        /** The rail's width; Back's ink a landscape gutter under its top, Export `railFoot` or more over its foot. */
        val rail = 64.dp
        val railTop = Rhythm.gutterWide
        val railFoot = Rhythm.keyFoot
        /** A roll's state chip beside Back. */
        val chip = Space.xs
    }

    /** The home screen: ONI's mark, the roll left last as a wide print, the others in a grid of prints. */
    object HomeStyle {
        /** A first roll's steps: a step's number in its round, each row's least height. */
        val badge = 28.dp
        val badgeGlyph = 14.dp
        /** The badge swelling in from this share as its check comes. */
        const val badgeFrom = 0.85f
        val stepMin = 64.dp
        /**
         * The leader on an empty home, still: its band, the tongue cut from its start (its depth, its flat run, the
         * slope up to the full band) rounded so, its edge print every `edgePrintPitch` at a share of its ink.
         */
        val leaderHeight = 112.dp
        val leaderTongue = 48.dp
        val leaderRun = 80.dp
        val leaderSlope = 44.dp
        val leaderRound = 10.dp
        val edgePrintPitch = 160.dp
        const val edgePrintAlpha = 0.35f
        /** The access card among rolls, at most this wide. */
        val accessCardMax = 480.dp
        /** The card coming in from this far under its place, and its air to the rolls under it. */
        val accessRise = 12.dp
        val accessBelow = DS.Rhythm.section
        /** The leader's air to the title under it. */
        val leaderBelow = DS.Rhythm.sectionBelow
        /** The side column's end, a Stop's air over the key on its side and beside it upright, a band's under the key. */
        val sideEnd = Rhythm.gutter
        val stopGap = Rhythm.keys
        val bandAbove = Rhythm.keys
        /** A card's Stop in from its print's end; a card's lines under its print. */
        val stopEnd = Space.s
        val cardLines = DS.Space.xs
        /** The line saying how the last run ended: under the mark, at most this wide, its glyph. */
        val toldAbove = Space.m
        val toldMax = 480.dp
        val toldGlyph = 16.dp
        /** The line upright: the mark's own foot taken from its air, and its air to what follows. */
        val toldUnderMark = toldAbove - Space.s
        val toldBelow = Space.s
        /** The glyph set on the words' first line; the link under the words, its touch reaching past them. */
        val toldGlyphTop = DS.Space.xs
        val toldLinkInset = toldGlyph + Rhythm.inline
        val toldLinkReach = Space.s
        /** The mark alone on an empty home, as a signature over rolls, and in the column of a phone on its side. */
        val mark = 72.sp
        val markLine = 72.sp
        val markTrack = (-2).sp
        val top = DS.Rhythm.content
        /** The last cover's air above the screen's foot, the mark's and the rolls' heading's to what follows them. */
        val foot = Rhythm.keyFoot
        val under = Rhythm.label
        val gap = Space.m
        val compactMark = 40.sp
        val compactMarkTrack = (-1.5).sp
        val wideMark = 56.sp
        val wideMarkTrack = (-1.5).sp
        /** The mark's air under the status bar, alone and as a signature; the signature's row. */
        val markTop = Space.xl + Space.s
        val compactTop = Space.l
        /** The masthead's air to the first roll under it. */
        val mastBelow = Space.m
        val compactRow = 56.dp
        /** The tagline beside the signature, and under the mark; under this width the signature stands alone. */
        val taglineGap = 12.dp
        val taglineUnder = Space.s
        val taglineTrack = 0.4.sp
        val compactFrom = 380.dp
        /** The masthead's two forms crossing. */
        const val mastheadMs = 240
        /** The bar pinned once the masthead scrolls away: its height under the status bar, its ground, its fade. */
        val pinned = 48.dp
        const val pinnedOver = 0.92f
        val pinnedFade = Space.m
        val pinnedMark = 24.sp
        const val pinnedMs = 160
        /** How far the grid scrolls before the bar is pinned. */
        val pinnedAfter = 56.dp
        val heroRadius = Corner.sheet
        val cardRadius = Corner.card
        /** A roll never seen and the first run's leader: bare film in a neutral base, never a brown placeholder. */
        val blank = FilmStyle.monoBase
        val blankPrint = FilmStyle.monoEdgeInk
        const val coverRatio = 1.5f
        const val heroRatio = 1.25f
        /** On a phone on its side: the hero a wide band, the mark's column under a third of the width. */
        const val heroWideRatio = 2.2f
        const val sideShare = 0.30f
        const val sideMost = 0.42f
        /** The column's width that holds the open key's longest words ("Autoriser et ouvrir un rouleau"). */
        val sideColumn = 360.dp
        val sideGap = 32.dp
        val sideKey = 320.dp
        /** The hero's roll name in the title face, upright and on its side, and its words' inset. */
        val heroName = 28.sp
        val heroNameLine = 32.sp
        val heroWideName = 26.sp
        val heroWideNameLine = 30.sp
        val heroPad = Space.l
        val heroLines = Space.xs
        /** A card's roll name and the air between its print and its words. */
        val cardName = 15.sp
        val cardNameLine = 20.sp
        val cardGap = Space.s
        val track = 0.4.sp
        /** The grid's gaps: cards need air for their two lines of words. */
        val columnGap = Space.m
        val rowGap = Space.l
        /** The section's title, the air over it and under it. */
        val section = 20.sp
        val sectionLine = 26.sp
        val sectionAbove = Space.l
        val sectionBelow = 12.dp
        val countGap = Space.s
        /** A print shrinks this much under the finger, and stays so while its roll opens. */
        const val pressed = 0.97f
        /** While a roll opens, what was not pressed fades to this and takes no tap. */
        const val dimmed = 0.45f
        /**
         * The opening print's track along its foot, in the band a film's lower perforations run in: sprocket dashes
         * running on it at the film's pitch, right to left.
         */
        val trackHeight = 3.dp
        val trackInset = Space.m
        val trackFoot = (FilmStyle.rail - trackHeight) / 2
        val trackFill = Color(0x1FFFFFFF)
        val dash = Color(0xB3FFFFFF)
        val dashWidth = FilmStyle.holeWidth
        /** A hole of the film shrunk to the track: its length the hole's, its corners the hole's at the track's scale. */
        val dashRadius = FilmStyle.holeRadius * (trackHeight / FilmStyle.holeHeight)
        val dashPitch = FilmStyle.holePitch
        /** The dashes' run, in dp a second. */
        const val dashSpeed = 24f
        /** The Stop scaling in from this share of its size, under the film's top rail. */
        const val stopFrom = 0.8f
        val stopTop = FilmStyle.rail + Space.s
        const val columns = 2
        const val wideColumns = 3
        /** A roll's export said on its cover: a pill on the keycap's grey. */
        val pill = 24.dp
        val pillPadding = Space.s
        val pillFill = DS.Colour.control
        /** The hero's lower part shaded so its words read over any photo. */
        val shade = Color(0xE6000000)
        const val shadeFrom = 0.45f
        /** A twin's parent named by this many of its last folders. */
        const val twinDepth = 2
    }

    /** A roll's cover as a print on the table: lit as the keycap is, its tiles a contact print, never a line round it. */
    object CoverStyle {
        /** The top wall's light and the foot wall's shade, the keycap's Gaussians in the print's own tints. */
        val lit = Color(0x12FFFFFF)
        val shade = Color(0x38000000)
        /** A contact print's tiles: their inner corners and the ground showing between them. */
        val tileRadius = Corner.tile
        val gap = Space.xs
        /** The contact print's photo left open, its share of the width. */
        const val lead = 2f / 3f
        /** The hero's words read over its lower part, shaded in four eased stops so no band shows. */
        const val scrimFrom = 0.62f
        val scrim = listOf(0f to Color(0x00000000), 0.35f to Color(0x2E000000), 0.7f to Color(0x7A000000), 1f to Color(0xB3000000))
    }

    /** The key docked at a screen's foot, over a fade of the ground, its height reported to what scrolls under it. */
    object DockStyle {
        /** The ground's fade: its least height past the system's bar, the air it keeps over the key, where it is whole. */
        val fade = 96.dp
        val headroom = Space.l
        const val solid = 0.55f
        /** The key's least air over the screen's foot, and over the system's bar. */
        val foot = Space.l
        val overBar = Space.m
        /** The air kept between the last thing scrolled and the key. */
        val gap = 32.dp
        val side = Space.l
        /** The docked key, a commit key: its height, its words' inset and their air, its glyph, its least width. */
        val key = Touch.commit
        val keyPad = 28.dp
        val keyPadV = Space.m
        val icon = 20.dp
        val iconGap = 10.dp
        val keyMin = 200.dp
        /** Its words changing: how far they slide and for how long. */
        val slide = Space.s
        const val slideMs = 180
    }

    /**
     * Compare held on the photo and split by a sideways slide: the split's entry and the release's fades, the lean that
     * reads a slide as sideways, the tags riding the seam and the room they need, the seam's inks as the engine lays them.
     */
    object CompareStyle {
        const val splitInMs = 120
        const val outMs = 120
        const val dominance = 1.5f
        val labelInset = 12.dp
        val labelGap = 8.dp
        val labelRoom = 48.dp
        val labelFade = 16.dp
        /** A pixel of white at 80 % on the seam, one of black at 35 % either side of it. */
        const val seamPx = 1f
        val seamInk = Color(0xCCFFFFFF)
        val seamShade = Color(0x59000000)
        const val holdMs = 380L
        val handoff = Space.l
        const val backstopMs = 250L
        const val spokenMs = 3000L
        val tagInset = Space.sm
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

    /** The switch the system's page holds, drawn as ONI's own on the canvas: its row, its corner, its sides' air. */
    object AccessStyle {
        /** The home under the risen access sheet, dimmed as the platform dims under a dialog. */
        val veil = Color.Black.copy(alpha = 0.6f)
        val picture = 52.dp
        val pictureRadius = Corner.well
        val pictureInset = 14.dp
        /** A step's air above and under it, parting it from the next; the picture's over it, the sheet's keys' over them. */
        val stepPad = DS.Rhythm.sectionBelow
        val pictureAbove = DS.Rhythm.sectionBelow
        val keysAbove = DS.Rhythm.content
        /** A step's own key under its words. */
        val keyAbove = DS.Rhythm.sectionBelow
        /** The sheet access lost rises in: at most this wide, its margins to the screen. */
        val sheetMax = 420.dp
        val sheetMargin = Space.m
    }

    /** An impossible act refused: the object it started from shaken through these offsets over `ms`. */
    object Shake {
        val amps = listOf(0.dp, (-6).dp, 6.dp, (-4).dp, 4.dp, 0.dp)
        const val ms = 320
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

    /** A chip: a state said in grey beside what it is about, no colour, no line; `round` its glyph alone. */
    /** A count pill or a state chip: Caption Medium `ink2` on `control`, 24 tall, full radius. */
    object ChipStyle {
        val height = Space.l
        val padding = Space.s
        val glyph = Space.sm
        val gap = Space.xs
        val fill = Colour.control
        val ink = Colour.ink2
        val weight = FontWeight.Medium
        val round = Touch.target
        val roundGlyph = Space.m
    }

    /** The photo's lessons and whispers: one capsule in the notice's veil, over the photo's foot or under the bar. */
    object LessonStyle {
        /** The glyph's air before the words, as a notice's; above the photo's foot, and the rise it comes in by. */
        val gap = Space.s
        val lift = 16.dp
        val rise = 8.dp
        /** The ghost fingertip: a disc of ink, its halo fading to nothing past its edge. */
        val ghost = 28.dp
        val halo = 10.dp
        val ghostInk = DS.Colour.ink.copy(alpha = 0.22f)
        /** The ghost's legs, out then through the centre to the far side, for a walk and for a turn. */
        val travelWalk = 64.dp
        val travelWalkBack = 128.dp
        val travelTurn = 56.dp
        val travelTurnBack = 112.dp
        /** The demonstration's tempo: the ghost's whole run, its fade, and the wait before its one replay over an untouched photo. */
        const val legMs = 1000
        const val ghostFadeMs = 150
        const val replayMs = 5000L
        /** The pill's wait after the editor's first frame, after what hid it goes; its check's trace and hold. */
        const val appearMs = 600L
        const val returnMs = 300L
        const val checkMs = 240
        const val doneHoldMs = 600L
        /** A slider's share moved that counts as a turn; the zoom past which 100 % is whispered; edits before Before is. */
        const val turnShare = 0.01f
        const val zoomWhisper = 1.5
        const val beforeEdits = 3
    }

    /** A word over the photo: `marks::tag`, on black at 60 %. */
    /** A tag on the photo (direction §4.12): Caption Medium `ink` on the ground at 72 %, 24 tall, full radius, 12 inside the corner. */
    /**
     * The roll object (direction §4.11): a square sleeve, corner 20, body `control`; prints corner 6 with a 2 dp
     * `print` border and their own shadow, fanned at −4°, 0°, +5° out of its top; the front face white 8 % over a blur.
     */
    object RollObjectStyle {
        val radius = Corner.card
        val body = Colour.control
        val printRadius = Corner.tile
        val printBorder = Stroke.emphasis
        val printEdge = Colour.print
        val printShadow = Colour.black.copy(alpha = 0.5f)
        val printBlur = Space.s
        val printDrop = Space.xs / 2
        val fan = listOf(-4f, 0f, 5f)
        /** The prints' width and their rise above the front face, as shares of the sleeve's side. */
        const val printWide = 0.62f
        const val printTall = 0.42f
        const val front = 0.56f
        /** How far the outer prints lean out from the middle one, as a share of the room either side. */
        const val spread = 0.35f
        val frontFill = Colour.white.copy(alpha = 0.08f)
        val frontBlur = Space.m
        val gap = Space.s
        const val missing = 0.4f
        val glyph = 14.dp
    }

    object TagStyle {
        val fill = Colour.ground.copy(alpha = 0.72f)
        val height = Space.l
        val padding = Space.s
        val margin = Space.sm
    }

    /** A progress: a fill near white on a track of white's sixth, legible on the canvas and on a sheet alike. */
    /**
     * Progress (direction §4.7): one determinate bar 4 dp, full radius, track `chosen`, fill `ink` (4.9:1 to the track);
     * indeterminate, a 30 % fill sliding linearly in `sweepMs`, the only loop.
     */
    object ProgressStyle {
        val height = Space.xs
        const val segment = 0.3f
        val track = Colour.chosen
        val fill = Colour.ink
        /** Its line above it: Body Medium `ink` left, Body `ink2` right, 8 above the bar. */
        val lineGap = Space.s
    }

    /** A roll still to prepare opening cold: its name a little above the middle, a sweep under it. */
    object OpeningStyle {
        /** Where the name's middle stands, as a share of the screen's height. */
        const val at = 0.42f
        val gap = 12.dp
        val sweep = 120.dp
    }

    object StatusStyle {
        val height = Studio.Canvas.statusHeight.dp
    }

    /** `ScannerStyle`: the Lab keypad's keys and bands, the scanner's screen. */
    object ScannerStyle {
        val legend = Tokens.Scanner.keyLegendSize.value.sp
        val screenLabel = Studio.Prepare.crtLabelSize.sp
        val screenValue = Tokens.Scanner.screenValueSize.value.sp
        val valueWeight = FontWeight.Bold
        val labelWeight = FontWeight.Medium
        val keyHeight = Tokens.Scanner.keyHeight
        val wideKey = Tokens.Scanner.wideKeyWidth
        val keyPadding = Tokens.Scanner.keyPaddingH
        val keyRadius = Corner.tile
        val keyGap = DS.Space.xs
        const val keyHoldMs = ButtonStyle.holdMs
        val socketRadius = keyRadius + keyGap
        val socket = Studio.Keys.socket
        val capLight = Studio.Palette.keycap
        val bandDark = Tokens.Scanner.bandDark
        val bandLight = Tokens.Scanner.bandLight
        val bandRed = Tokens.Scanner.bandRed
        val bandCyan = Tokens.Scanner.bandCyan
        val bandGreen = Tokens.Scanner.bandGreen
        val bandMagenta = Tokens.Scanner.bandMagenta
        val bandBlue = Tokens.Scanner.bandBlue
        val bandYellow = Tokens.Scanner.bandYellow
        val bandCool = Tokens.Scanner.bandCool
        val bandWarm = Tokens.Scanner.bandWarm
        /** `LabKeyboard.band`: a fill this light in Rec. 709 luma takes the dark ink. */
        const val lightLuma = 0.55f
        val glass = Studio.Palette.screen
        val lcdInk = Studio.Sliders.lcdInk
        val screen = Tokens.Control.mainHistogramHeight
        val scanlinePitch = Studio.Prepare.scanlinePitch.dp
        val scanline = Studio.Prepare.scanline
    }

    /**
     * The print on its stage: the mat it is fitted in at Fit, melting as it is zoomed, its height to spare split by
     * `bias` above; upright its sides on the bar's and the strip's line, on its side even gutters to rail and strip.
     */
    object PrintStyle {
        val side = Touch.edge
        val top = Space.m
        val foot = Space.m
        val wideSide = Space.l
        val wideEnds = Space.m
        /** The least mat a side keeps whatever the chrome's ink beside it. */
        val least = Space.xs
        /** The zoom over Fit by which the mat is gone, the share of the height above, the widest frame biased. */
        const val release = 1.3f
        const val bias = 0.46f
        const val panorama = 3f
        /** A line a physical pixel wide just outside the print, so a dark frame keeps its edge; gone by `hairlineGone` × Fit. */
        val hairline = Color(0x14FFFFFF)
        const val hairlineGone = 1.15f
        /** How long the print holds still before its line comes back. */
        const val stillMs = 160L
    }

    /** The view's own zoom: a scale within `detent` of Fit is Fit, a double tap goes from there to 100 %. */
    object ViewStyle {
        const val detent = 0.04f
        /** The deepest zoom of the pictures, in fitted scales. */
        const val most = 8f
    }

}

/** A spring's stiffness from its response, the seconds one oscillation takes undamped: (2π / response)². */
fun stiffness(response: Float): Float = (2f * PI.toFloat() / response).let { it * it }
