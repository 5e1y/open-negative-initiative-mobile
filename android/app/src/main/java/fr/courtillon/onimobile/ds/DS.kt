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
 * The studio's design system (`crates/oni-studio/src/ds`) group for group, bound to the generated `Studio` tokens so a
 * change of look on the desktop is one regeneration here; screens read `DS` through the components beside this file.
 */
object DS {
    /** A desktop length read at a phone's distance: a quarter larger, as iOS's body is to the Mac's. */
    const val PHONE = 1.25f

    /** A desktop length in points, at a phone's scale, rounded to a whole dp. */
    fun phone(points: Float): Dp = (points * PHONE).roundToInt().dp

    /**
     * `Colour`: the neutral stack, hollow < ground < raised < lifted, a surface one step from its parent, then its veils;
     * every one a grey (R = G = B), so the photo holds the only colour and no ambient light reaches a screen.
     */
    object Colour {
        val hollow = Studio.Keys.socket
        val ground = Studio.Palette.canvas
        val raised = Studio.Palette.panel
        val lifted = Studio.Palette.keycap
        val hand = Studio.Palette.hand
        val pressed = Studio.Palette.pressed
        /** A latch's lit lamp: the scanner's phosphor, not a green. */
        val latch = Studio.Palette.latch
        val screen = Studio.Palette.screen
        val separator = Studio.Palette.separator
        val track = Studio.Palette.track
        val rail = Studio.Sliders.rail
        val railLit = Studio.Sliders.railLit
        val skeleton = Studio.Palette.hand
        val scrim = Studio.Palette.sheetScrim
        val white = Studio.Sliders.white
        val black = Studio.Sliders.black
        /** A resting sheet's handle, a grip a thumb finds without a word. */
        val handle = Color(0x3DFFFFFF)
        /**
         * The carousel's lens: direction 1.1's one documented exception to the stack, a grey darker than the keycap's
         * so the lens is never the brightest thing over the dimmed photo.
         */
        val lens = Color(0xFF1C1C1C)
    }

    /** The words' and glyphs' inks, from the most read down; `full` is the measure's white. */
    object Ink {
        val primary = Studio.Palette.text
        val secondary = Studio.Palette.textSecondary
        // The phone's own: the studio's 0x87 cannot be told from secondary's 0x8C at a phone's distance.
        val tertiary = Color(0x5CFFFFFF)
        val full = Color(0xFFF2F2F2)
        /** A chosen thing's words, a bar's glyphs. */
        val selected = Studio.Palette.selected
        val onFill = Studio.Sliders.white
        val onLight = Studio.Sliders.gripInk.second
        val onWarning = Studio.Palette.onAwaited

        /** `of` as a disabled control shows it. */
        fun disabled(of: Color): Color = of.copy(alpha = of.alpha * State.disabled)
    }

    /** The hues that mean something: the accent marks the next step, once a screen. */
    object Signal {
        val accent = Studio.Palette.accent
        val warning = Studio.Palette.warning
        val awaited = Studio.Palette.awaited
        val destructive = Studio.Palette.destructive
    }

    /**
     * The hues a track is lit in, physical and muted, each pair one family of lightness (L* 65 to 80): blue and yellow
     * the blackbody's ends at 9000 K and 2500 K, so no ramp sits on the accent's hue.
     */
    object Ramp {
        val blue = Color(0xFF9DBBFF)
        val yellow = Color(0xFFFFB46B)
        val green = Color(0xFF8DB894)
        val magenta = Color(0xFFC48DBE)
        val red = Color(0xFFE58A82)
        val cyan = Color(0xFF8CCFD6)
    }

    /** The 4 dp scale, the studio's steps and the phone's own between them. */
    object Space {
        val none = 0.dp
        val xxs = Studio.Layout.spaceXxs.dp
        val xs = Studio.Layout.spaceXs.dp
        val s = Studio.Layout.spaceSm.dp
        val sm = s + xs
        val m = Studio.Layout.spaceMd.dp
        val ml = m + xs
        val l = Studio.Layout.spaceLg.dp
        val xl = m * 2
        val xxl = l * 2
    }

    /**
     * The air between things by the roles they play, never by a number at a call site: `Stack` lays its children by
     * the pair they make, `gutters` keeps a screen's sides.
     */
    object Rhythm {
        /** A title to the control it names. */
        val label = Space.s
        /** Rows of a group, controls of one block, one under the other. */
        val row = Space.sm
        /** A title to the group it heads. */
        val title = Space.sm
        /** A group to whatever comes next, or comes before it. */
        val group = Space.xl
        /** A control's foot to the next title, and the last content to the keys at a foot. */
        val foot = Space.ml
        /** A block's head to its first control's label, and one folded head to the next: the head's row is its air. */
        val lead = Space.xs
        val heads = 0.dp
        /** The least a key sits above the screen's foot, the system's gestures' inset if more. */
        val keyFoot = Space.l
        /** A screen's title under its top. */
        val head = Space.l
        /** Keys side by side. */
        val keys = Space.sm
        /** A glyph or a value beside words, on one line. */
        val inline = Space.s
        /** The lines of one text, a cover's words under it. */
        val caption = Space.xs
        /** A screen's sides upright, and on its side, past the cutout there. */
        val gutter = Space.ml
        val gutterWide = Space.m
    }

    /** The phone's own measures: the desktop's are a pointer's, these a thumb's. */
    object Touch {
        /** Android's least touch target. */
        val target = 48.dp
        /** The margin a screen keeps from the phone's sides. */
        val edge = Rhythm.gutter
        /** How far from a corner a finger still takes it. */
        val reach = target
    }

    /**
     * The corners, a scale of their own: a scan judged is square, a photo's tile all but, then wells, bands, cards and
     * sheets. A shape inside another takes `inner`, its parent's corner less the padding between them.
     */
    object Corner {
        val none = 0.dp
        val tile = 6.dp
        val well = 12.dp
        val band = 16.dp
        val card = 22.dp
        val sheet = 28.dp
        /** A capsule, a pill or a chip: rounded by half its short side whatever its size. */
        val full = RoundedCornerShape(percent = 50)

        /** The corner concentric inside `outer` laid `pad` in: the outer's less the pad, never tighter than a tile's. */
        fun inner(outer: Dp, pad: Dp): Dp = maxOf(outer - pad, tile)
    }

    /** The keycap's corner, decided apart from the scale (see `Caps`). */
    object DialogStyle {
        const val dim = 0.6f
        val veil = Color.Black.copy(alpha = dim)
        /** The card's side margin, past a screen's gutter, and its widest on a phone on its side. */
        val margin = Space.l
        val width = 560.dp
    }

    object Radius {
        val control = phone(Studio.Keys.keyRadius)
    }

    object Stroke {
        val line = Studio.Layout.rule.dp
        val hairline = 1.dp
        val emphasis = 2.dp
    }

    /**
     * The type roles, closed: ONI Sans for every word read, ONI Sans Expanded Black for names and big figures. Each is
     * a whole style, its line box the token itself; a figure role alone carries tabular figures.
     */
    object Type {
        private fun sized(points: Float): TextUnit = (points * PHONE).roundToInt().sp
        val regular = FontWeight.Normal
        val strong = FontWeight.SemiBold
        val label = sized(Studio.Text.labelSize)
        val labelLine = sized(Studio.Text.labelLine)
        val value = sized(Studio.Text.captionSize)
        val chip = sized(Studio.Text.captionSize)
        val captionLine = sized(Studio.Text.captionLine)
        val noteLine = sized(Studio.Text.noteLine)
        val title = sized(Studio.Text.headingSize)
        val section = sized(Studio.Text.titleSize)
        val sectionLine = sized(Studio.Text.titleLine)
        val headingLine = sized(Studio.Text.headingLine)
        val headline = sized(Studio.Text.headlineSize)
        val family = FontFamily(
            Font(R.font.oni_sans_regular, FontWeight.Normal),
            Font(R.font.oni_sans_medium, FontWeight.Medium),
            Font(R.font.oni_sans_semibold, FontWeight.SemiBold),
            Font(R.font.oni_sans_bold, FontWeight.Bold),
        )
        val brandFamily = FontFamily(Font(R.font.oni_sans_expanded_black, FontWeight.Black))
        // Tabular figures: the phone's fonts lay plain digits in one advance under tnum, the space left a word's.
        const val figures = "tnum"
        /** Capitals' figures and punctuation set to their height. */
        const val caps = "case"

        val micro = role(family, FontWeight.Medium, 11, 14)
        val print = role(family, FontWeight.Medium, 11, 14, 0.04.em)
        /** The Preparing rail's edge print, decorative, the film's own size. */
        val railPrint = role(family, FontWeight.Medium, 8, 10, 0.04.em)
        val caption = role(family, FontWeight.Normal, 13, 18)
        val body = role(family, FontWeight.Normal, 15, 22)
        val key = role(family, FontWeight.SemiBold, 16, 20)
        val heading = role(family, FontWeight.SemiBold, 20, 26)
        val zTitle = role(brandFamily, FontWeight.Black, 20, 24)
        val zScreen = role(brandFamily, FontWeight.Black, 28, 32)
        /** A screen's title on a phone on its side, a step less tall. */
        val zScreenWide = role(brandFamily, FontWeight.Black, 26, 30)
        val zFigure = role(brandFamily, FontWeight.Black, 56, 56, (-0.02).em, figures)
        /** "ONI" alone, and its compact form. */
        val mark = role(brandFamily, FontWeight.Black, 72, 72, (-2).sp)
        val markCompact = role(brandFamily, FontWeight.Black, 40, 40, (-1.5).sp)

        /** Figures among words: a value beside its label, a share on a tag, the carousel's lit value a size up. */
        val figure = role(family, FontWeight.Medium, 15, 22, features = figures)
        val microFigure = role(family, FontWeight.Medium, 11, 14, features = figures)
        val headingLit = role(family, FontWeight.SemiBold, 21, 26, features = figures)

        val words = listOf(micro, print, railPrint, caption, body, key, heading, zTitle, zScreen, zScreenWide, mark, markCompact)
        val numbers = listOf(figure, microFigure, headingLit, zFigure)
        val all = words + numbers

        /** The air between capitals, which set tight read cramped; the tagline's, a breath. */
        val capsTrack = 2.sp
        val taglineTrack = 0.4.sp
        /** A word's weight when it stands out from its role's regular. */
        val emphasis = FontWeight.Medium

        /** The system's font scale a role follows up to: words to 1.3; a big figure, the mark and the rail print not at all. */
        const val maxScale = 1.3f
        const val figureMaxScale = 1f

        /** The scale `style` stops growing at. */
        fun maxScaleOf(style: TextStyle): Float =
            if (style == zFigure || style == mark || style == markCompact || style == railPrint) figureMaxScale else maxScale

        /** `style` at `fontScale`, its sizes divided back so it grows no further than `max` times. */
        fun clamp(style: TextStyle, fontScale: Float, max: Float = maxScaleOf(style)): TextStyle {
            if (fontScale <= max) return style
            val by = fontScale / max
            return style.copy(
                fontSize = style.fontSize / by,
                lineHeight = style.lineHeight / by,
                letterSpacing = if (style.letterSpacing.isSp) style.letterSpacing / by else style.letterSpacing,
            )
        }

        /** `style` at the screen's font scale, no more than its role lets it grow. */
        @Composable
        @ReadOnlyComposable
        fun clamped(style: TextStyle, max: Float = maxScaleOf(style)): TextStyle = clamp(style, LocalDensity.current.fontScale, max)

        private fun role(
            face: FontFamily,
            weight: FontWeight,
            size: Int,
            line: Int,
            tracking: TextUnit = TextUnit.Unspecified,
            features: String? = null,
        ) = TextStyle(
            fontFamily = face,
            fontWeight = weight,
            fontSize = size.sp,
            lineHeight = line.sp,
            letterSpacing = tracking,
            fontFeatureSettings = features,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    }

    /** Opacities of a state, never of a colour. */
    object State {
        // The phone's own, a touch above the studio's 0.36 so a disabled word still reads in daylight.
        const val disabled = 0.38f
        val idle = Studio.Palette.idle.first
        const val locked = Studio.Palette.locked
        /** A well's shade and a knob's edge at rest, a share of their strength under the hand. */
        const val relief = Studio.Sliders.reliefAtRest
        /** The chrome stepping back while the photo is judged: a dial turned, Before held. */
        const val receded = 0.3f
    }

    /** The runs `Motion` eases, in milliseconds; its springs come from `Tokens.Motion`, the sheet's from here. */
    object Motion {
        const val quickMs = 140f
        const val slideMs = 200f
        const val riseMs = 120f
        const val grabMs = 220f
        const val screenMs = 320
        const val screenOutMs = 180
        const val lively = 0.62f
        /** Opacity: anything appearing, anything leaving, the carousel dissolving at rest, a stand-in giving way. */
        const val fadeInMs = 120
        const val fadeOutMs = 90
        /** One control's Before: the photo without it in, back out, and the strike drawn through its value. */
        const val peekInMs = 80
        const val peekOutMs = 120
        const val strikeMs = 160
        /**
         * SETTLE (chrome: folds, bands, a print turning) and REVEAL (the view fitting), as damping and stiffness; w1-06's
         * `DS.Spring.SETTLE` and `REVEAL` once it lands.
         */
        const val settleDamping = Tokens.Motion.settleDamping
        val settleStiffness = stiffness(Tokens.Motion.settleResponse)
        const val revealDamping = Tokens.Motion.revealDamping
        val revealStiffness = stiffness(Tokens.Motion.revealResponse)
        /** Every opacity's run while the system's animations are off, whatever it would be otherwise. */
        const val crossfadeMs = 90
        const val dissolveMs = 220
        const val handoverMs = 160
        /** The next frame surfacing, a negative developing, a digit rolling. */
        const val surfaceMs = 220
        const val developMs = 600
        const val rollMs = 160
        /** The loops: the work's sweep there and back, a skeleton's breath. */
        val sweepMs = Tokens.Motion.sweepDurationMs.toInt()
        const val breathMs = 1600
        /** Sheets and the photo refitted under them, the phone's own spring: 0.3 % overshoot. */
        const val sheetDamping = 0.88f
        const val sheetStiffness = 380f
        /** A screen coming in grows from this share of its size. */
        const val screenFrom = 0.98f
        /** Work shorter than `waitMs` shows nothing; a signal once shown stays `waitHeldMs`, so it never flickers. */
        const val waitMs = 300L
        const val waitHeldMs = 400L
        /** The longest a cold launch holds its first frame for the restored photo, the system's splash on the ground. */
        const val coldHoldMs = 350L
        /** A key's wait held at least this long once shown; an open's wait offers a Stop, then says what it reads. */
        const val holdMs = 400L
        const val stopAfterMs = 1000L
        const val wordsAfterMs = 1500L
        /** A step's number drawn over as a check, then held so the check is seen before what it allowed runs. */
        const val checkMs = 240
        const val grantHoldMs = 300L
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

    /**
     * The work signal on the chrome's edge, never on the photo: a segment, a quarter of the edge within its insets,
     * white at 40 %, fading over `fade` at its ends.
     */
    object WorkEdge {
        val thickness = Stroke.emphasis
        val inset = Space.m
        val fade = Space.l
        const val segment = 0.25f
        val ink = Colour.white.copy(alpha = 0.70f)
    }

    /**
     * Springs by what they do, from the studio's responses and dampings: `reveal` brings a thing to its place and never
     * overshoots, `grab` swells a thing held, `pop` lets one go.
     */
    object Spring {
        val reveal = spring<Float>(Tokens.Motion.revealDamping, stiffness(Tokens.Motion.revealResponse))
        val grab = spring<Float>(Tokens.Motion.grabDamping, stiffness(Tokens.Motion.grabResponse))
        val pop = spring<Float>(Tokens.Motion.liftDamping, stiffness(Tokens.Motion.liftResponse))
        /** A sheet, the island and the photo refitted beside them, under a key and after a release alike. */
        val sheet = spring<Float>(dampingRatio = 0.88f, stiffness = 380f)

        /** A spring's stiffness for a response in seconds, its mass one: (2π / response)². */
        private fun stiffness(response: Float): Float = (2 * PI.toFloat() / response).let { it * it }
    }

    /** A key: a raised keycap for a commit, a flat key for the rest, a bare glyph in a bar. */
    object ButtonStyle {
        val label = Type.label
        val legend = Type.chip
        val weight = Type.strong
        val height = Touch.target
        val smallHeight = Touch.target
        /** A key in a sheet's head: its close key and its actions. */
        val compact = Touch.target - Space.s
        val radius = phone(Studio.Keys.keyRadius)
        val smallRadius = phone(Studio.Keys.keyRadius)
        val padding = phone(Studio.Keys.capPad)
        val smallPadding = Space.m
        val groupGap = Space.xs
        /** `plate`'s socket: the keys sit flush in it. */
        val socket = Studio.Keys.socket
        val plateInset = Studio.Keys.keyRing.dp
        val icon = phone(Studio.Layout.icon)
        /** A key's glyph to its word. */
        val iconGap = Space.xs
        val smallIcon = phone(Studio.Layout.icon)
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
        val commitHeight = 56.dp
        val commitRadius = radius + (commitHeight - height) / 2
        /** `KEY_HOLD`: the shortest time a cap stays down, so a tap is seen. */
        const val holdMs = 140L
        /** A key at work shows it after this, its ring for at least `workingLeastMs`, its stroke and side. */
        const val workingDelayMs = 300L
        const val workingLeastMs = 400L
        val working = 16.dp
        val workingStroke = Stroke.emphasis
        /** A flat key that is on: its face lifted toward white, never the white of a selection. */
        val on = Studio.Palette.onFace
    }

    object SliderStyle {
        val row = Touch.target
        val track = phone(Studio.Sliders.trackHeight)
        val trackRadius = phone(Studio.Sliders.trackHeight) / 2
        val knobWidth = phone(Studio.Sliders.knobWidth)
        val knobHeight = phone(Studio.Sliders.sliderHeight)
        val knobRadius = phone(Studio.Sliders.knobRadius)
        /** The knob's size as the touch target's share, kept for callers; the whole row takes the finger. */
        const val knobTouch = 1f
        val knobGrow = phone(Studio.Sliders.knobGrow)
        val grip = phone(Studio.Sliders.grip)
        val gripGap = phone(Studio.Layout.spaceXs)
        val wall = (Studio.Keys.smallWall - 1).dp
        val foot = (Studio.Keys.smallFoot - 1).dp
        val knob = Studio.Palette.keycap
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
        val restTick = phone(Studio.Sliders.ticks.first)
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
        val chevron = phone(Studio.Layout.chevronZone)
        /** A block title's groove a line above its letters, its lit edge a line below. */
        val groove = Studio.Surfaces.groove
        val grooveLight = Studio.Surfaces.grooveLight
        val engrave = Studio.Surfaces.engrave.dp
    }

    /** The settings panel: a block's head, its fold's chevron at the end, and the cue on the row the hand left lit. */
    object PanelStyle {
        val head = 56.dp
        val chevron = 20.dp
        /** A head's press: a pill a step past the gutters, in the pressed fill. */
        val pressBleed = Space.s
        val pressFill = Colour.pressed
        val pressRadius = Corner.well
        /** A bar the row's height, a step inside the sheet's edge, in near white: never the accent. */
        val cueWidth = 2.dp
        val cueInset = 6.dp
        val cueInk = Colour.white.copy(alpha = 0.85f)
        const val cueHoldMs = 900L
        val reasonGap = 6.dp
        val reasonChevron = 16.dp
        val reasonKey = 40.dp
    }

    /** A row that does one thing at a sheet's end: its title and note, a glyph at its end, a fill under the finger. */
    object ActionRowStyle {
        val height = 64.dp
        val glyph = 20.dp
        val pressFill = Colour.pressed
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
        /** The hollow's floor and the pill raised in it, the tabs' own. */
        val floor = Studio.Palette.canvas
        val pill = Studio.Palette.pill
        /** A tab not taken: its words' ink, handed over to as the choice moves. */
        val unchosen = Color(0x73FFFFFF)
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
            floor = Colour.rail,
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
    object VeilStyle {
        /** Its fill's opacity over the photo. */
        const val over = 0.92f
        val hairline = Color(0x1FFFFFFF)
        val hairlineDrop = 0.5.dp
        val hairlineBlur = 0.5.dp
        /** A sheet's shadow, wide and undropped; a small float's, tighter and dropped. */
        val sheetShadow = Color(0x66000000)
        val sheetBlur = 24.dp
        val floatShadow = Color(0x59000000)
        val floatBlur = 12.dp
        val floatDrop = 4.dp
    }

    /** A group of rows: a card one step above what it lies on, the veil's hairline, no shadow. */
    object GroupStyle {
        val gap = 12.dp
        val radius = Corner.card
        val padding = Space.m
    }

    /** A value that opens a picker, in a control's well. */
    /** A readout's lean, a word's space from its value. */
    object FigureStyle {
        val lean = Space.xs
    }

    object ValueRowStyle {
        val height = Touch.target
        val padding = Space.m
        val chevron = 16.dp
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

    /** The haptic grammar (`Haptics.kt`): the words' gaps and lags in ms, their strengths, the carousel's curve. */
    object HapticStyle {
        /** The least gap between two words, a chapter aside; a later word inside it is dropped, never queued. */
        const val gapMs = 30L
        /** The lags inside a word, and the signature's tick after its commit. */
        const val chapterLagMs = 30
        const val landLagMs = 40
        const val refuseLagMs = 70
        const val signatureLagMs = 80L
        /** Files written within this window are felt as one tick. */
        const val mergeMs = 150L
        /** Each word's strengths, its echo's after it: a tick's own is the TICK primitive's amplitude. */
        const val tick = 0.5f
        const val chapter = 0.8f
        const val chapterEcho = 0.4f
        const val edge = 0.6f
        const val edgeClick = 0.5f
        const val rest = 0.6f
        const val land = 0.9f
        const val landEcho = 0.4f
        const val commit = 1f
        const val refuse = 0.6f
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

    object SwitchStyle {
        val slot = phone(Studio.Sliders.switchSlot)
        val travel = phone(Studio.Sliders.switchTravel)
    }

    object FieldStyle {
        val height = Touch.target
        val radius = ButtonStyle.radius
        val padding = Space.s + Space.xs
    }

    /** A passing fact on the chrome's edge: a pill that floats in, stays its life and leaves, or is swiped away. */
    object NoticeStyle {
        /** The orientation offer comes down from `slide` above its rest and leaves `exit` up, on its own runs. */
        val slide = Studio.Surfaces.noticeSlide.dp
        val exit = Space.s + Space.xs
        const val exitMs = 180
        const val swapMs = 150
        val height = 44.dp
        val padding = Space.m
        val glyph = 16.dp
        val minWidth = 160.dp
        val maxWidth = Tokens.Control.noticeWidth
        /** A long notice takes a second line, never an ellipsis on its first; air above and below it then. */
        const val lines = 2
        val paddingV = Space.xs
        /** How far under its room's top it rests, and the least air it keeps above and below where it is centred. */
        val below = Space.s
        /** It comes down from this share of its height above its rest. */
        const val from = 0.5f
        /** Its life: a short line, a long one (past `long` characters), one with an action. */
        const val life = 2400L
        const val longLife = 3200L
        const val actionLife = 4000L
        const val long = 40
        /** A swipe up past this, or any fling up, sends it away. */
        val swipe = Space.m
    }

    /** A fault said whole: what happened, what is kept, what to do, the engine's words folded under Details. */
    object TroubleStyle {
        val margin = Space.m
        val maxWidth = Tokens.Control.noticeWidth
        val radius = Corner.sheet
        val padding = Space.l
        /** The screen under it, dimmed in the canvas's own grey, never the system's. */
        val scrim = Colour.ground.copy(alpha = 0.6f)
        /** Over the navigation bar. */
        val lift = Space.sm
        /** It rises from this share of its height below its rest. */
        const val rise = 0.25f
        val keptGap = Space.s
        val detailsGap = Space.sm
        val keyGap = Space.l
        val keysGap = Space.s
        val detailsRow = 40.dp
        val chevron = 12.dp
        /** The fade at the foot of the engine's words while more lies under it. */
        val reasonFade = Space.sm
        const val reasonLines = 6
        const val shortReasonLines = 3
        /** A window less tall than this folds the reason shorter and the privacy line into Details. */
        val shortWindow = 360.dp
        val key = 52.dp
        val foot = Touch.target
        val shareGlyph = 16.dp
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
        val fill = Colour.raised
        val glyph = Studio.Layout.icon.dp
        val glyphInk = Ink.secondary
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
        val padding = Space.l
        val gap = Space.m
        val radius = Corner.sheet
        val top = Rhythm.foot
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
        val handleInk = Color(0x3DFFFFFF)
        /** A picked row's check, popping in from this share of its size. */
        val check = 20.dp
        const val popFrom = 0.6f
        /** A floating sheet: its margins to the screen's sides and foot, its corners all round, its widest. */
        val margin = Space.s
        val floatRadius = Corner.sheet
        val width = 560.dp
        /** Its title's row and the gutter its words keep. */
        val head = 56.dp
        val gutter = Rhythm.gutter
        /** A list's row. */
        val row = 52.dp
        /** Its tallest, as the window's share: upright, and on its side. */
        const val maxShare = 0.85f
        const val maxShareWide = 0.9f
        /** A fling past this, in dp a second, sends it away whatever its height. */
        const val fling = 1200f
        /** Dragged this share of its height down, it goes. */
        const val away = 0.25f
        /** The ground under it dimmed this much while it is open. */
        val scrim = Color(0x80000000)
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
        val air = Rhythm.group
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
        val choices = Rhythm.foot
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
        val fill = Colour.latch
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
        val tile = 104.dp
        val height = tile * 2 / 3
        /** A tile's side across the roll's run: its height in the row, its width in the column beside a photo on its side. */
        val cross = 72.dp
        val column = 88.dp
        /** A frame's width over its height as a tile shows it, held between an upright and a wide frame; 3:2 unread. */
        const val aspectMin = 0.66f
        const val aspectMax = 1.6f
        const val aspectUnknown = 1.5f
        val gap = Space.s
        val radius = Corner.tile
        /** How far the gate's pad reaches past the tile it holds, and its corners, the tile's a rim further out. */
        val rim = 6.dp
        val padRadius = radius + rim
        val padFace = Colour.raised
        /** The pad while the roll moves under it, and how far it swells as a frame opens. */
        const val padMoving = 0.7f
        const val breath = 1.025f
        /** A tile more than one frame from the gate. */
        const val beyond = 0.85f
        /** The air over the row, the edge print's line under it. */
        val air = Space.m
        val printLine = 14.dp
        val printInk = Ink.secondary
        val printFaint = Ink.tertiary
        val clear = Space.xs
        /** How far the tiles dissolve into the ground at an end with more to scroll. */
        val fade = Space.l
        /** The air under the strip upright, and each side of its column on its side. */
        val margin = Space.s + Space.xs
        val columnWidth = column + margin * 2
        /** A release slower than this, a second, is no flick: the nearest frame takes the gate. */
        val flick = 400.dp
        /** How long the roll rests on a frame before it opens. */
        const val restMs = 250L
        /** Tiles landing within the window come up this far apart, each over `developMs` from `developBlur`. */
        const val revealStaggerMs = 40L
        const val revealWindowMs = 100L
        const val developMs = 220
        val developBlur = 6.dp
        /** A stand-in giving way to the picture it stood for. */
        const val handoverMs = 160
        /** A tile still developing breathes from `skeleton` to `skeletonLit` and back, seen on the canvas and the film. */
        val skeleton = Color(0x1FFFFFFF)
        val skeletonLit = Color(0x3DFFFFFF)
        const val breathMs = 1600
        /** The strip stepped back while a dial turns or Before shows: its share, its shift, how long it stays after. */
        const val back = 0.30f
        val backShift = Space.xs
        const val backOutMs = 160
        const val backInMs = 220
        const val backHoldMs = 400L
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
        val markInk = Ink.secondary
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
        val ink = Ink.full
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
        val decidedEdge = Ink.full.copy(alpha = 0.35f)
        val bracket = Stroke.emphasis
        val bracketInk = Ink.full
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
        val gaugeInk = Ink.full.copy(alpha = 0.85f)
        val gaugeTrackInk = Ink.full.copy(alpha = 0.06f)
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
        val head = Rhythm.head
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
     * The parameters under the photo: the rail of dials a finger's height, its lens, each word's inset in it, the air
     * a block keeps from the next, the ends' fade, a changed dial's dot; the capsule under it; on its side, a column.
     */
    object TunerStyle {
        val rail = Touch.target
        val lens = Touch.target - Space.s
        val pad = Space.m
        val blockGap = Space.m
        val fade = Space.xl
        val dot = 4.dp
        val between = Space.xs
        /** The air over the rail and under the capsule upright; on its side a row's height and the column's width and side air. */
        val lead = Space.s
        val foot = Space.s
        val item = Touch.target
        val column = 216.dp
        val columnSide = Space.s
        /** The most of the rail one word may take before it is cut; the least room a key of a well needs. */
        const val widest = 0.5f
        val keyWidth = 64.dp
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
        val gapLeast = Space.xs + Space.xxs
        val exportAir = Space.xs
        /** Export's word shows only with this much more room than the word; its pill's padding, glyph and gap. */
        val wordAir = Space.s
        val wordPad = Space.sm
        val wordGlyph = glyph - Space.xxs
        val wordGap = Space.xs + Space.xxs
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
        /** The access card among rolls, at most this wide, and how far it swells as the key points at it. */
        val accessCardMax = 480.dp
        const val beat = 1.02f
        /** The card coming in from this far under its place, and its air to the rolls under it. */
        val accessRise = 12.dp
        val accessBelow = Rhythm.group
        /** The leader's air to the title under it. */
        val leaderBelow = Rhythm.title
        /** The side column's end, a Stop's air over the key on its side and beside it upright, a band's under the key. */
        val sideEnd = Rhythm.gutter
        val stopGap = Rhythm.keys
        val bandAbove = Rhythm.keys
        /** A card's Stop in from its print's end; a card's lines under its print. */
        val stopEnd = Space.s
        val cardLines = Space.xxs
        /** The line saying how the last run ended: under the mark, at most this wide, its glyph. */
        val toldAbove = Space.m
        val toldMax = 480.dp
        val toldGlyph = 16.dp
        /** The line upright: the mark's own foot taken from its air, and its air to what follows. */
        val toldUnderMark = toldAbove - Space.s
        val toldBelow = Space.s
        /** The glyph set on the words' first line; the link under the words, its touch reaching past them. */
        val toldGlyphTop = Space.xxs
        val toldLinkInset = toldGlyph + Rhythm.inline
        val toldLinkReach = Space.s
        /** The hero breathing once as the line shows, this long after it. */
        const val breathAfterMs = 400L
        const val breathMs = 300
        /** The mark alone on an empty home, as a signature over rolls, and in the column of a phone on its side. */
        val mark = 72.sp
        val markLine = 72.sp
        val markTrack = (-2).sp
        val top = Rhythm.head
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
        val pillFill = Colour.lifted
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
        /** The docked key: its height, its words' inset and their air, its glyph, its least width. */
        val key = 56.dp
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
        val stepPad = Rhythm.row
        val pictureAbove = Rhythm.row
        val keysAbove = Rhythm.foot
        /** A step's own key under its words. */
        val keyAbove = Rhythm.row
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
        val fill = Colour.raised
        /** The light on its top, and a chip's: the ink at 6 %. */
        val light = Color(0x0FFFFFFF)
    }

    /** A chip: a state said in grey beside what it is about, no colour, no line; `round` its glyph alone. */
    object ChipStyle {
        val height = 28.dp
        val padding = 10.dp
        val glyph = 12.dp
        val gap = 6.dp
        val fill = Colour.raised
        val ink = Ink.secondary
        val weight = FontWeight.Medium
        val round = 32.dp
        val roundGlyph = 14.dp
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
        val ghostInk = Ink.primary.copy(alpha = 0.22f)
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
    object TagStyle {
        /** The raised grey seen through: a tag reads over any print and cuts no hole in it. */
        val fill = Colour.raised.copy(alpha = 0.72f)
        val height = 24.dp
        val padding = 10.dp
        /** How far in from the photo's corner a tag or the photo's progress lies. */
        val margin = Space.s
    }

    /** A progress: a fill near white on a track of white's sixth, legible on the canvas and on a sheet alike. */
    object ProgressStyle {
        val height = 6.dp
        const val segment = Studio.Sliders.progressSegment
        val track = Colour.white.copy(alpha = 0.16f)
        val fill = Ink.full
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
        val keyGap = Space.xxs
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
