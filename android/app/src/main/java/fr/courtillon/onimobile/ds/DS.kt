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
        /** `HANDOVER`: a label giving way to another, the old one fading as the new one comes. */
        const val handoverMs = 160
        /** A wait shows nothing for its grace, then holds its sign at least this long, so a quick end never flickers. */
        const val waitMs = 300L
        const val holdMs = 400L
        /** An open's wait offers a Stop after this, then says what it reads. */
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
        const val turnMs = 900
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
        /** `KEY_HOLD`: the shortest time a cap stays down, so a tap is seen. */
        const val holdMs = 140L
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
    object SheetStyle {
        val radius = Corner.sheet
        val top = Rhythm.foot
        val actions = Space.m
        /** The body's edges fade out: under the head once it has scrolled, over the foot while more lies under it. */
        val headFade = Space.sm
        val footFade = Space.l
        val nest = Rhythm.gutterWide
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

    /** Prepare's measuring window in white: the film it leaves out veiled, its corners and edges bars a finger finds. */
    object WindowStyle {
        val ink = Ink.full.copy(alpha = 0.9f)
        val corner = phone(Studio.Canvas.cropCorner)
        val cornerStroke = phone(Studio.Canvas.cropStroke)
        val edgeBar = phone(Studio.Canvas.cropEdge)
        val edge = Studio.Canvas.guideLine.dp
        val halo = Studio.Canvas.cropHalo.dp
        val haloInk = Studio.Canvas.contrastIdle
        /** The film outside the window, dimmed flat so the window reads. */
        const val shade = 0.55f
        val veil = Color.Black.copy(alpha = shade)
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
        /** A hole's corners as a share of its height: a soft square, trimmed by hand. */
        const val holeRound = 0.35f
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
        val compactTop = Space.m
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
        const val coverRatio = 1.5f
        const val heroRatio = 1.25f
        /** On a phone on its side: the hero a wide band, the mark's column under a third of the width. */
        const val heroWideRatio = 2.2f
        const val sideShare = 0.30f
        val sideGap = 32.dp
        val sideKey = 320.dp
        /** The hero's roll name in the title face, upright and on its side, and its words' inset. */
        val heroName = 28.sp
        val heroNameLine = 32.sp
        val heroWideName = 26.sp
        val heroWideNameLine = 30.sp
        val heroPad = 20.dp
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
        /** A twin's parent named by this many of its last folders. */
        const val twinDepth = 2
    }

    /** A roll's cover as a print on the table: lit as the keycap is, its tiles a contact print, never a line round it. */
    object PrintStyle {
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

    /** Home's springs by name until the motion verbs hold them: a press going down, a release coming back, a fold. */
    object Spring {
        fun <T> press(threshold: T? = null): SpringSpec<T> = spring(0.62f, 3263f, threshold)
        fun <T> pop(threshold: T? = null): SpringSpec<T> = spring(0.55f, 1542f, threshold)
        fun <T> settle(threshold: T? = null): SpringSpec<T> = spring(0.86f, 380f, threshold)
    }

    /** The switch the system's page holds, drawn as ONI's own on the canvas: its row, its corner, its sides' air. */
    object AccessStyle {
        val picture = 52.dp
        val pictureRadius = Corner.well
        val pictureInset = 14.dp
        /** A step's air above and under it, parting it from the next; the picture's over it, the sheet's keys' over them. */
        val stepPad = Rhythm.row
        val pictureAbove = Rhythm.row
        val keysAbove = Rhythm.foot
        /** The sheet access lost rises in: at most this wide, its margins to the screen. */
        val sheetMax = 420.dp
        val sheetMargin = Space.m
    }

    /**
     * A passing notice, standing in for the notice capsule: a raised capsule at a screen's top, its words in up to two
     * lines, one neutral text key, gone after its life.
     */
    object NoticeStyle {
        val minHeight = 40.dp
        val radius = 20.dp
        val padX = Space.m
        val padY = Space.s
        /** Under a screen's bar, from the top of what is safe to draw. */
        val top = Touch.target + Space.s
        /** Its key's touch reaching past its words. */
        val actionReach = Space.s
        const val lifeMs = 3200L
        const val actionLifeMs = 4000L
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

