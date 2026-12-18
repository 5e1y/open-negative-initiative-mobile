package fr.courtillon.onimobile.ds

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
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
        /** A latch's lit lamp and a switch's lit slot: the scanner's phosphor, not a green. */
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
    object Radius {
        val control = phone(Studio.Keys.keyRadius)
    }

    object Stroke {
        val hairline = 1.dp
        val emphasis = 2.dp
    }

    /** The studio's faces: ONI Sans for every word read, Zalando Sans Expanded Black for titles; scaled points. */
    object Type {
        val family = FontFamily(
            Font(R.font.oni_sans_regular, FontWeight.Normal),
            Font(R.font.oni_sans_medium, FontWeight.Medium),
            Font(R.font.oni_sans_semibold, FontWeight.SemiBold),
            Font(R.font.oni_sans_bold, FontWeight.Bold),
        )
        val brandFamily = FontFamily(Font(R.font.zalando_sans_expanded_black, FontWeight.Black))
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
        val heading = sized(Studio.Text.headingSize)
        val headingLine = sized(Studio.Text.headingLine)
        val headline = sized(Studio.Text.headlineSize)
        /** The air between capitals, which set tight read cramped. */
        val capsTrack = 1.sp
        /** §1.6's roles the phone's steps read: Micro for tags and numbers under tiles, Body for notes and rows. */
        val micro = 11.sp
        val microLine = 14.sp
        val body = 15.sp
        val bodyLine = 22.sp
        /** The display face's sheet title and screen title, the latter a step smaller on a phone on its side. */
        val sheetTitle = 20.sp
        val sheetTitleLine = 24.sp
        val screen = 28.sp
        val screenLine = 32.sp
        val screenWide = 26.sp
        val screenWideLine = 30.sp

        /** Every role scaled alike, so the desktop's steps between them hold and a readout stays under its label. */
        private fun sized(points: Float): TextUnit = (points * PHONE).roundToInt().sp
    }

    /** Opacities of a state, never of a colour. */
    object State {
        // The phone's own, a touch above the studio's 0.36 so a disabled word still reads in daylight.
        const val disabled = 0.38f
        val idle = Studio.Palette.idle.first
        const val locked = Studio.Palette.locked
        /** A well's shade and a knob's edge at rest, a share of their strength under the hand. */
        const val relief = Studio.Sliders.reliefAtRest
    }

    object Motion {
        /** `motion::QUICK`, `SLIDE`, `SWEEP`, `RISE` and `GRAB` in milliseconds. */
        const val quickMs = 140f
        const val slideMs = 200f
        const val sweepMs = 1200f
        const val riseMs = 120f
        const val grabMs = 220f
        /** A screen coming in, from this share of its size, and the one it leaves fading. */
        const val screenMs = 320
        const val screenOutMs = 180
        const val screenFrom = 0.96f
        /** `motion::LIVELY`'s overshoot as a spring's damping ratio, the tabs' pill and a switch's knob. */
        const val lively = 0.62f
        /** Only opacity tweens: in this fast, out faster. */
        const val fadeInMs = 120
        const val fadeOutMs = 90
        /** A label or a value giving way to the next, and a skeleton giving way to its picture. */
        const val handoverMs = 160
        /** A digit rolling over. */
        const val rollMs = 160
        /** The one loop, while real work runs: a turn of the working key's ring. */
        const val sweepLoopMs = 1200

        /** A named spring of §1.9: its damping and its stiffness, (2π / response)² of the desktop's response. */
        class Named(val damping: Float, val stiffness: Float) {
            fun <T> spec(visibility: T? = null): SpringSpec<T> = spring(damping, stiffness, visibility)
        }

        private fun named(damping: Float, response: Float) = Named(damping, (2f * PI.toFloat() / response).let { it * it })

        /** The view and a choice's ring, critically damped. */
        val REVEAL = named(Tokens.Motion.revealDamping, Tokens.Motion.revealResponse)
        /** Chrome's content: folds, bands, a strip unfolding. */
        val SETTLE = named(Tokens.Motion.settleDamping, Tokens.Motion.settleResponse)
        /** A held thing growing: a long press's lift. */
        val GRAB = named(Tokens.Motion.grabDamping, Tokens.Motion.grabResponse)
        /** A release, a check landing. */
        val POP = named(Tokens.Motion.liftDamping, Tokens.Motion.liftResponse)
        /** The phone's own: sheets, a breath of overshoot. */
        val SHEET = Named(0.88f, 380f)
    }

    /** A key: a raised keycap for a commit, a flat key for the rest, a bare glyph in a bar. */
    object ButtonStyle {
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
        val label = Type.label
        val legend = Type.chip
        val weight = Type.strong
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
    }

    object SectionStyle {
        /** A block title's groove a line above its letters, its lit edge a line below. */
        val groove = Studio.Surfaces.groove
        val grooveLight = Studio.Surfaces.grooveLight
        val engrave = Studio.Surfaces.engrave.dp
        /** The fold's chevron, before the title, and the row it lies in. */
        val chevron = phone(Studio.Layout.chevronZone)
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
        /** A tab not taken: its words' ink, faded to over `fadeInMs`. */
        val unchosen = Color(0x73FFFFFF)
    }

    /**
     * KEYCAP (`cap`) acts: Button, the tabs' pill, the knobs. HOLLOW (`Hollow`) holds: Tabs, the switch's slot, the
     * rail, ValueRow, a sunk key. VEIL (`veil`) floats: Dialog, the sheets, the readout, Tag. Group is a surface step.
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
        val radius = Corner.card
        val padding = Space.m
    }

    /** A value that opens a picker, in a control's well. */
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

    /** A dialog's window: the screen under its card dimmed this much, as the platform's own dim. */
    object DialogStyle {
        const val dim = 0.6f
        val veil = Color.Black.copy(alpha = dim)
        /** The card's side margin, past a screen's gutter, and its widest on a phone on its side. */
        val margin = Space.l
        val width = 560.dp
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
        val radius = Corner.sheet
        val top = Rhythm.foot
        val actions = Space.m
        /** The body's edges fade out: under the head once it has scrolled, over the foot while more lies under it. */
        val headFade = Space.sm
        val footFade = Space.l
        val nest = Rhythm.gutterWide
        /** The handle a thumb finds, its place from the top, and the band round it a drag takes. */
        /** A maker's name over its stocks: air above it, less under it. */
        val brandTop = Space.m
        val brandBottom = Space.s
        /** A row's lifted ground, held in from the sheet's sides. */
        val rowInset = Space.s
        val handleWidth = 36.dp
        val handleHeight = 4.dp
        val handleTop = Space.s
        val handleInk = Color(0x3DFFFFFF)
        val grip = 28.dp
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
        /** The commit key's line above the screen's foot. */
        val foot = Space.m
        /** Under this font scale or above this window height the page never scrolls. */
        const val scrollScale = 1.3f
        val scrollHeight = 360.dp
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

    /** The roll's strip under the photo: tiles a thumb picks, the open one ringed on the ground round it. */
    object StripStyle {
        val tile = 104.dp
        /** Three by two, as the desktop's strip: a 3:2 frame fills its tile and the ring stands even round it. */
        val height = tile * 2 / 3
        val gap = Space.s
        val radius = Corner.tile
        val ring = Stroke.emphasis
        val ringGap = Space.xs
        val ringInk = Studio.Palette.text
        val hover = Studio.Sliders.marker
        /** The strip's run past its first and last tile down a photo's side, and its air under the tiles upright. */
        val ends = Space.l
        val foot = Space.s
    }

    /**
     * Prepare's measuring window, neutral: the film it leaves out greyed and veiled, its border and handles one white
     * shape on a dropped shade, the handle in hand grown and the others dimmed.
     */
    object WindowStyle {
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
        val frameRadius = 2.dp
        /** The band each side the perforations run in, a hole's size and the pitch between two. */
        val rail = 14.dp
        val holeWidth = 7.dp
        val holeHeight = 8.dp
        val holeRadius = 2.dp
        val holePitch = 13.dp
        /** A frame left out of the roll's measure is shown at this share. */
        const val unvoted = 0.55f
        /** A frame's negative growing in as it lands. */
        const val landMs = 420
        const val landFrom = 0.85f
        /** The count, in the title face, and how high its figures slide as one turns. */
        val count = 64.sp
        val countLine = 64.sp
        /** The beam sweeping the window while a frame is read: its glow, its line and one sweep's time. */
        val beamGlow = 36.dp
        val beamLine = 2.dp
        const val beamMs = 1600
        const val beamGlowInk = 0.30f
        /** The light table under the negative, its glow reaching this far past the frame at this share of white. */
        val tableGlow = 28.dp
        const val tableInk = 0.28f
    }

    /** A word over the photo: `marks::tag`, on black at 60 %. */
    /**
     * The photo's own gestures: the carousel a vertical drag walks, its rows and the travel a row takes, the detent a
     * sideways drag crosses for an option, and the readout laid over the photo while a value turns.
     */
    object DialStyle {
        val item = phone(32f)
        val step = phone(22f)
        val detent = phone(36f)
        val width = 340.dp
        val inset = Space.m
        val scrim = Color(0xB3000000)
        /** A row's ink lost per row away from the one lit, and the least it keeps. */
        const val fade = 0.16f
        const val floor = 0.1f
        /** The lens the lit row lies in, a breath taller than a row, and how it swells as a row lands. */
        val lens = phone(40f)
        const val pop = 1.045f
        const val popDamping = 0.42f
        const val popStiffness = 700f
        /** The drum: a row's lean per row away and its most, its shrink per row and its least, the eye's distance. */
        const val tilt = 11f
        const val tiltMax = 55f
        const val shrink = 0.035f
        const val shrinkFloor = 0.82f
        const val camera = 24f
        val blockTrack = 2.sp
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
        const val readoutMs = 1000L
        /** A flick's glide: its friction and the least speed, in rows a second, that glides; the column's stay and fade. */
        const val friction = 1f
        const val flingFloor = 1.5f
        const val lingerMs = 450L
        const val fadeMs = 220
        val readoutWidth = 420.dp
        /** The full panel's sheet: its share of a portrait screen, its width beside a landscape photo. */
        const val sheetShare = 0.62f
        val sheetSide = 380.dp
        /** The bar as a rail down the photo's left on a phone on its side. */
        val railGap = Space.m
        /** The readout's margin round its veil and its words' inset from the veil's top and foot; the hint's margin. */
        val readoutMargin = Space.s
        val readoutInset = Space.s
        val hintMargin = Space.l
        /** The block's name over the carousel, in from the photo's top. */
        val blockMargin = Space.m
    }

    /** The editor's bar over the photo: its keys' inset from the sides and top, the air between pairs, a rail's ends. */
    object BarStyle {
        val inset = Space.s
        val lift = Space.xs
        val pairs = Space.m
        val ends = Space.l
    }

    /** The home screen: ONI's mark, the roll left last as a wide cover, the others in a grid of covers. */
    object HomeStyle {
        val mark = 72.sp
        val markLine = 72.sp
        val markTrack = (-2).sp
        val top = Rhythm.head
        /** The last cover's air above the screen's foot, the mark's and the rolls' heading's to what follows them. */
        val foot = Rhythm.keyFoot
        val under = Rhythm.label
        val gap = Space.m
        val cardRadius = Corner.card
        const val coverRatio = 1.5f
        const val heroRatio = 1.25f
        /** On a phone on its side: the hero a wide band, the mark's column a third of the width. */
        const val heroWideRatio = 2.4f
        const val sideShare = 0.34f
        const val pressed = 0.97f
        const val columns = 2
        const val wideColumns = 3
        /** The hero's lower part shaded so its words read over any photo. */
        val shade = Color(0xE6000000)
        const val shadeFrom = 0.45f
    }

    object TagStyle {
        val fill = Color(0x99000000)
        val height = phone(20f)
        val padding = Space.s
        /** How far in from the photo's corner a tag or the photo's progress lies. */
        val margin = Space.s
    }

    object ProgressStyle {
        val height = Studio.Sliders.progressHeight.dp
        const val segment = Studio.Sliders.progressSegment
    }

    object StatusStyle {
        val height = Studio.Canvas.statusHeight.dp
    }

    /** `ScannerStyle`: the Lab keypad's keys and bands, the scanner's screen. */
    object ScannerStyle {
        val keyHeight = Tokens.Scanner.keyHeight
        val wideKey = Tokens.Scanner.wideKeyWidth
        val legend = Tokens.Scanner.keyLegendSize.value.sp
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
        val screenLabel = Studio.Prepare.crtLabelSize.sp
        val screenValue = Tokens.Scanner.screenValueSize.value.sp
        val scanlinePitch = Studio.Prepare.scanlinePitch.dp
        val scanline = Studio.Prepare.scanline
        val valueWeight = FontWeight.Bold
        val labelWeight = FontWeight.Medium
    }
}
