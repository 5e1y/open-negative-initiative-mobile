package fr.courtillon.onimobile.ds

import androidx.compose.foundation.shape.RoundedCornerShape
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
        const val dissolveMs = 220
        const val handoverMs = 160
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
        /** `motion::SETTLE` as a spring, its rise and sink: stiffness (2π / response)². */
        const val settleDamping = Tokens.Motion.settleDamping
        val settleStiffness = (2 * Math.PI / Tokens.Motion.settleResponse).let { it * it }.toFloat()
        /** A rail's hues at this share of their chroma, whole `reveal` past the knob's sides, feathered over `feather`. */
        const val chroma = 0.55f
        val reveal = 12.dp
        val feather = 8.dp
        /** How long it stays once a turn ends or a finger leaves it, after a pick with no turn, and after an undo. */
        const val afterTurnMs = 2500L
        const val afterPickMs = 1000L
        const val afterUndoMs = 1200L
    }

    /** A word over the photo: `marks::tag`, on black at 60 %. */
    /** The band behind the carousel: its alpha near the lens and far from it, its reach in rows, feathers and fades. */
    object DimStyle {
        const val near = 0.72f
        const val far = 0.15f
        const val nearRows = 2.5f
        val feather = 96.dp
        /** On its side: held whole this far past the column, then faded across `sideFeather`. */
        val sideHold = 48.dp
        val sideFeather = 120.dp
        const val inMs = Motion.fadeInMs
        const val outMs = Motion.dissolveMs
    }

    /**
     * The photo's own gestures: the carousel a vertical drag walks, its rows and the travel a row takes, the detent a
     * sideways drag crosses for an option, and the readout laid over the photo while a value turns.
     */
    object DialStyle {
        val item = phone(32f)
        val step = phone(22f)
        val detent = phone(36f)
        val width = 340.dp
        /** A row's ink by its distance in rows from the lens, met linearly between, none from the table's end. */
        val ink = floatArrayOf(1f, 0.62f, 0.34f, 0.14f)
        /** The rows the window shows, those composed past each of its ends, and the share each end dissolves over. */
        const val window = 7
        const val spare = 1
        const val maskShare = 0.25f
        /** The block's caption above the window; on its side, the column's lead from the rail. */
        val captionGap = Space.sm
        val columnLead = Space.l
        /** The caption's swap: the old one fades out, the new one fades in as it rises. */
        const val captionOutMs = Motion.fadeOutMs
        const val captionInMs = Motion.fadeInMs
        val captionRise = Space.xs
        /** The lens the lit row lies in, a breath taller than a row, as wide as the column. */
        val lens = item + Space.xs
        /** The words' inset from the lens's ends, so label and value stand on two straight verticals. */
        val textInset = Rhythm.gutter
        /** A parameter changed on this frame: a dot of primary ink this far left of its label. */
        val dot = 4.dp
        val dotGap = Space.s
        /** The least air between a label and its value, and how much larger the lit value is than its label. */
        val labelGap = Space.m
        val litBoost = 1.sp
        /** The lit words' x-height midline stands this far above the lens's middle: its optical centre. */
        val lift = 1.dp
        /** A slow step swells the lens a breath; a landing squashes it once, wider and lower, then lets it go. */
        const val swell = 1.015f
        const val landX = 1.03f
        const val landY = 0.97f
        const val landInMs = 60
        /** Above this pace, in rows a second, the column glides and the lens holds still. */
        const val glideRows = 3f
        /** `motion::LIFT` as a spring (POP), the lens let go after a swell or a landing: stiffness (2π / response)². */
        const val popDamping = Tokens.Motion.liftDamping
        val popStiffness = (2 * Math.PI / Tokens.Motion.liftResponse).let { it * it }.toFloat()
        /** As the column opens: the lens with the band, the rows handed over just after. */
        const val lensInMs = Motion.fadeInMs
        const val rowsInMs = Motion.handoverMs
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
        /** A flick's glide: its friction and the least speed, in rows a second, that glides; the column's stay. */
        const val friction = 1f
        const val flingFloor = 1.5f
        const val lingerMs = 450L
        /** The full panel's sheet: its share of a portrait screen, its width beside a landscape photo. */
        const val sheetShare = 0.62f
        val sheetSide = 380.dp
        /** The bar as a rail down the photo's left on a phone on its side. */
        val railGap = Space.m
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

    /** The photo's lessons and whispers: one capsule in the notice's veil, over the photo's foot or under the bar. */
    object LessonStyle {
        /** The notice capsule's measures: its height, its words' inset, the glyph leading them and the air after it. */
        val height = Touch.target - Space.xs
        val pad = Space.m
        val glyph = 16.dp
        val gap = Space.s
        /** Above the photo's foot, and a whisper below the bar as a notice rests; the rise it comes in by. */
        val lift = 16.dp
        val below = Space.s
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
        /** A whisper's life, a notice's. */
        const val whisperLife = 2400L
        /** It comes on SETTLE and FADE_IN, hands its words over on HANDOVER, goes on DISSOLVE; its check traces on POP. */
        const val settleDamping = ReadoutStyle.settleDamping
        val settleStiffness = ReadoutStyle.settleStiffness
        const val inMs = Motion.fadeInMs
        const val handoverMs = Motion.handoverMs
        const val outMs = Motion.dissolveMs
        const val popDamping = DialStyle.popDamping
        val popStiffness = DialStyle.popStiffness
        /** A slider's share moved that counts as a turn; the zoom past which 100 % is whispered; edits before Before is. */
        const val turnShare = 0.01f
        const val zoomWhisper = 1.5
        const val beforeEdits = 3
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
