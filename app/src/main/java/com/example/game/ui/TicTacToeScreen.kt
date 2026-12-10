package com.example.game.ui

import android.animation.ValueAnimator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.domain.BotDifficulty
import com.example.game.domain.Cell
import com.example.game.domain.Cell.EMPTY
import com.example.game.domain.Cell.O
import com.example.game.domain.Cell.X
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus
import com.example.game.domain.Score
import com.example.game.domain.isWon
import com.example.game.presentation.TicTacToeIntent
import com.example.game.presentation.TicTacToeUiState
import kotlin.math.min

/**
 * Экран игры, оформление FEAT-04 «Мягкий стол» (`docs/UI_UX_SPEC.md`).
 *
 * Композиция (§4.1): BrandHeader → счёт → hero-индикатор хода → поле в карточке →
 * CTA «Новая игра» → карточка настроек. Всё — внутри одного `verticalScroll`.
 *
 * Контракт FM-03 сохранён (§8.1): `contentDescription` клетки «Клетка {n}, пусто|X|O»,
 * отдельный `stateDescription`, `selected` у линии победы, `disabled` вне хода,
 * `liveRegion = Polite` на индикаторе, три отдельных узла счёта, цели ≥ 48 dp,
 * reduced motion через [ValueAnimator.areAnimatorsEnabled], никаких бесконечных анимаций.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TicTacToeScreen(
    uiState: TicTacToeUiState,
    onIntent: (TicTacToeIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    // Системные анимации выключены (API 26+, minSdk = 26) — сразу конечное состояние.
    val motionEnabled = ValueAnimator.areAnimatorsEnabled()
    val lineSpec: AnimationSpec<Float> =
        if (motionEnabled) {
            tween(durationMillis = TicTacToeDimens.WIN_LINE_DURATION_MS, easing = FastOutSlowInEasing)
        } else {
            snap()
        }

    // Анимация линии победы: прогресс 0f -> 1f за 300 мс (или мгновенно).
    val lineProgress by animateFloatAsState(
        targetValue = if (uiState.status.isWon) 1f else 0f,
        animationSpec = lineSpec,
        label = "winLineProgress"
    )

    // Цвета вычисляются в composable-контексте (не внутри Canvas-лямбд).
    // `outline` вместо `outlineVariant`: сетка читается и в светлой, и в тёмной теме.
    val gridColor = MaterialTheme.colorScheme.outline

    val cellsEnabled = !uiState.isBotThinking
    val roundInProgress = uiState.status == RoundStatus.IN_PROGRESS
    val roundFinished = uiState.status != RoundStatus.IN_PROGRESS

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TicTacToeDimens.SCREEN_HORIZONTAL_PADDING)
            .padding(
                top = TicTacToeDimens.SCREEN_TOP_PADDING,
                bottom = TicTacToeDimens.SCREEN_BOTTOM_PADDING
            )
            .testTag("tictactoe_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BrandHeader()

        Spacer(Modifier.height(TicTacToeDimens.HEADER_TO_SCORE))
        ScoreRow(score = uiState.score)

        Spacer(Modifier.height(TicTacToeDimens.SCORE_TO_BANNER))
        TurnBanner(uiState = uiState, motionEnabled = motionEnabled)

        Spacer(Modifier.height(TicTacToeDimens.BANNER_TO_BOARD))
        BoardCard(
            uiState = uiState,
            gridColor = gridColor,
            cellsEnabled = cellsEnabled,
            roundInProgress = roundInProgress,
            roundFinished = roundFinished,
            motionEnabled = motionEnabled,
            lineProgress = lineProgress,
            onIntent = onIntent
        )

        // CTA сразу под полем: главное действие в зоне большого пальца и в первом
        // экране при fontScale 1.0 (`TicTacToeScreenTest.ac01`, §4.1).
        Spacer(Modifier.height(TicTacToeDimens.BOARD_TO_CTA))
        Button(
            onClick = { onIntent(TicTacToeIntent.NewGameClicked) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TicTacToeDimens.CTA_MIN_HEIGHT)
                .testTag("new_game_button"),
            shape = RoundedCornerShape(TicTacToeDimens.CTA_CORNER_RADIUS),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(
                horizontal = TicTacToeDimens.CTA_HORIZONTAL_PADDING,
                vertical = TicTacToeDimens.CTA_VERTICAL_PADDING
            )
        ) {
            Text(text = "Новая игра", style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(TicTacToeDimens.CTA_TO_SETTINGS))
        SettingsCard(uiState = uiState, onIntent = onIntent)
    }
}

// --- Брендинг ----------------------------------------------------------------

/** Марка X/O + wordmark. Марка декоративная и исключена из дерева семантики. */
@Composable
private fun BrandHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TicTacToeDimens.HEADER_MIN_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TicTacToeDimens.HEADER_GAP)
    ) {
        BrandMark()
        Text(
            text = "Крестики-нолики",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Маленькая марка 28×28 dp: X в левой половине, O — в правой. */
@Composable
private fun BrandMark() {
    val xColor = MaterialTheme.colorScheme.primary
    val oColor = MaterialTheme.colorScheme.tertiary

    Canvas(
        modifier = Modifier
            .size(TicTacToeDimens.BRAND_MARK_SIZE)
            .clearAndSetSemantics {}
    ) {
        val stroke = TicTacToeDimens.BRAND_MARK_STROKE.toPx()
        val halfWidth = size.width / 2f
        val centerY = size.height / 2f
        val inset = TicTacToeDimens.BRAND_MARK_INSET.toPx()

        // X — левая половина марки.
        val xCenterX = halfWidth / 2f
        val xArm = min(halfWidth, size.height) / 2f - inset
        drawLine(
            color = xColor,
            start = Offset(xCenterX - xArm, centerY - xArm),
            end = Offset(xCenterX + xArm, centerY + xArm),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = xColor,
            start = Offset(xCenterX - xArm, centerY + xArm),
            end = Offset(xCenterX + xArm, centerY - xArm),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )

        // O — правая половина марки.
        val ringRadius = min(halfWidth, size.height) / 2f - inset - stroke / 2f
        drawCircle(
            color = oColor,
            radius = ringRadius,
            center = Offset(halfWidth + halfWidth / 2f, centerY),
            style = Stroke(width = stroke)
        )
    }
}

// --- Счёт --------------------------------------------------------------------

private enum class ScoreGlyph { X, O }

/**
 * Три пилюли счёта (`docs/UI_UX_SPEC.md` §5.2). [FlowRow] переносит их при
 * `fontScale 2.0`; сами пилюли не clickable и не `mergeDescendants`, поэтому
 * `score_x`/`score_o`/`score_draws` остаются отдельными узлами.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoreRow(score: Score) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TicTacToeDimens.SCORE_GAP),
        verticalArrangement = Arrangement.spacedBy(TicTacToeDimens.SCORE_GAP)
    ) {
        ScorePill(
            text = "X: ${score.xWins}",
            description = "Побед X: ${score.xWins}",
            tag = "score_x",
            glyph = ScoreGlyph.X
        )
        ScorePill(
            text = "O: ${score.oWins}",
            description = "Побед O: ${score.oWins}",
            tag = "score_o",
            glyph = ScoreGlyph.O
        )
        ScorePill(
            text = "Ничьи: ${score.draws}",
            description = "Ничьих: ${score.draws}",
            tag = "score_draws",
            glyph = null
        )
    }
}

@Composable
private fun ScorePill(
    text: String,
    description: String,
    tag: String,
    glyph: ScoreGlyph?
) {
    Surface(
        modifier = Modifier.defaultMinSize(minHeight = TicTacToeDimens.SCORE_PILL_MIN_HEIGHT),
        shape = RoundedCornerShape(TicTacToeDimens.SCORE_PILL_CORNER_RADIUS),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = TicTacToeDimens.SCORE_PILL_ELEVATION
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = TicTacToeDimens.SCORE_PILL_Horizontal_PADDING,
                vertical = TicTacToeDimens.SCORE_PILL_VERTICAL_PADDING
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TicTacToeDimens.SCORE_GLYPH_GAP)
        ) {
            if (glyph != null) {
                ScoreGlyphMark(glyph)
            }
            Text(
                text = text,
                // Текст и его чтение живут на том же узле, что и testTag: счёт остаётся
                // тремя отдельными текстовыми узлами (`AccessibilityContractE2eTest`).
                modifier = Modifier
                    .testTag(tag)
                    .semantics { contentDescription = description },
                style = MaterialTheme.typography.titleLarge,
                color = if (glyph == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

/** Глиф счёта 18 dp: X или O. Декоративный — вне дерева семантики. */
@Composable
private fun ScoreGlyphMark(glyph: ScoreGlyph) {
    val color = if (glyph == ScoreGlyph.X) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.tertiary
    }

    Canvas(
        modifier = Modifier
            .size(TicTacToeDimens.SCORE_GLYPH_SIZE)
            .clearAndSetSemantics {}
    ) {
        val stroke = TicTacToeDimens.SCORE_GLYPH_STROKE.toPx()
        val center = size.center
        val radius = size.minDimension / 2f - stroke / 2f

        if (glyph == ScoreGlyph.X) {
            drawLine(
                color = color,
                start = Offset(center.x - radius, center.y - radius),
                end = Offset(center.x + radius, center.y + radius),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(center.x - radius, center.y + radius),
                end = Offset(center.x + radius, center.y - radius),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        } else {
            drawCircle(
                color = color,
                radius = radius,
                center = center,
                style = Stroke(width = stroke)
            )
        }
    }
}

// --- Hero-баннер статуса -----------------------------------------------------

/** Состояние hero-баннера (`docs/UI_UX_SPEC.md` §5.3, таблица §6). */
private enum class BannerState {
    TURN_X,
    TURN_O,
    BOT_THINKING,
    WIN_X,
    WIN_O,
    DRAW
}

/**
 * Главный элемент экрана: фон/рамка по состоянию раунда, глиф 20 dp и текст
 * `uiState.turnText` (тег `turn_indicator` / `bot_thinking_indicator`, `liveRegion`).
 */
@Composable
private fun TurnBanner(uiState: TicTacToeUiState, motionEnabled: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    val state = when {
        uiState.isBotThinking -> BannerState.BOT_THINKING
        uiState.status == RoundStatus.X_WON -> BannerState.WIN_X
        uiState.status == RoundStatus.O_WON -> BannerState.WIN_O
        uiState.status == RoundStatus.DRAW -> BannerState.DRAW
        uiState.currentPlayer == Player.X -> BannerState.TURN_X
        else -> BannerState.TURN_O
    }

    val targetBackground = when (state) {
        BannerState.TURN_X, BannerState.TURN_O -> colorScheme.surface
        BannerState.BOT_THINKING, BannerState.DRAW -> colorScheme.surfaceVariant
        BannerState.WIN_X -> colorScheme.primaryContainer
        BannerState.WIN_O -> colorScheme.tertiaryContainer
    }
    val targetBorder = when (state) {
        BannerState.TURN_X, BannerState.WIN_X -> colorScheme.primary
        BannerState.TURN_O, BannerState.WIN_O -> colorScheme.tertiary
        BannerState.BOT_THINKING, BannerState.DRAW -> colorScheme.outline
    }
    val textColor = when (state) {
        BannerState.TURN_X, BannerState.TURN_O -> colorScheme.onSurface
        BannerState.BOT_THINKING, BannerState.DRAW -> colorScheme.onSurfaceVariant
        BannerState.WIN_X -> colorScheme.onPrimaryContainer
        BannerState.WIN_O -> colorScheme.onTertiaryContainer
    }

    val colorSpec: AnimationSpec<Color> = if (motionEnabled) {
        tween(durationMillis = TicTacToeDimens.BANNER_COLOR_DURATION_MS, easing = FastOutSlowInEasing)
    } else {
        snap()
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = colorSpec,
        label = "bannerBackground"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = colorSpec,
        label = "bannerBorder"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = TicTacToeDimens.BANNER_MIN_HEIGHT),
        shape = RoundedCornerShape(TicTacToeDimens.BANNER_CORNER_RADIUS),
        color = backgroundColor,
        border = BorderStroke(TicTacToeDimens.BANNER_BORDER_WIDTH, borderColor),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = TicTacToeDimens.BANNER_HORIZONTAL_PADDING,
                vertical = TicTacToeDimens.BANNER_VERTICAL_PADDING
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TicTacToeDimens.BANNER_GLYPH_GAP)
        ) {
            BannerGlyph(state = state)
            Text(
                text = uiState.turnText,
                modifier = Modifier
                    .weight(1f)
                    .testTag(
                        if (uiState.isBotThinking) "bot_thinking_indicator" else "turn_indicator"
                    )
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall,
                color = textColor
            )
        }
    }
}

/** Глиф баннера 20 dp: X / O / три точки / «=». Декоративный. */
@Composable
private fun BannerGlyph(state: BannerState) {
    val colorScheme = MaterialTheme.colorScheme
    val glyphColor = when (state) {
        BannerState.TURN_X, BannerState.WIN_X -> colorScheme.primary
        BannerState.TURN_O, BannerState.WIN_O -> colorScheme.tertiary
        BannerState.BOT_THINKING, BannerState.DRAW -> colorScheme.onSurfaceVariant
    }

    Canvas(
        modifier = Modifier
            .size(TicTacToeDimens.BANNER_GLYPH_SIZE)
            .clearAndSetSemantics {}
    ) {
        val center = size.center

        when (state) {
            BannerState.TURN_X, BannerState.WIN_X -> {
                val stroke = TicTacToeDimens.BANNER_GLYPH_STROKE.toPx()
                val radius = size.minDimension * TicTacToeDimens.GLYPH_RADIUS_RATIO
                drawLine(
                    color = glyphColor,
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = glyphColor,
                    start = Offset(center.x - radius, center.y + radius),
                    end = Offset(center.x + radius, center.y - radius),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }

            BannerState.TURN_O, BannerState.WIN_O -> {
                drawCircle(
                    color = glyphColor,
                    radius = size.minDimension * TicTacToeDimens.GLYPH_RADIUS_RATIO,
                    center = center,
                    style = Stroke(width = TicTacToeDimens.BANNER_GLYPH_STROKE.toPx())
                )
            }

            // Статичные три точки вместо спиннера: бесконечная анимация не даёт
            // Compose-тестам дойти до idle (`docs/UI_UX_SPEC.md` §5.3).
            BannerState.BOT_THINKING -> {
                val dotDiameter = TicTacToeDimens.BOT_DOT_SIZE.toPx()
                val dotRadius = dotDiameter / 2f
                val gap = TicTacToeDimens.BOT_DOT_GAP.toPx()
                val alphas = TicTacToeDimens.BOT_DOT_ALPHAS
                val totalWidth = 3 * dotDiameter + 2 * gap
                val startX = center.x - totalWidth / 2f + dotRadius
                repeat(3) { index ->
                    drawCircle(
                        color = glyphColor.copy(alpha = alphas[index]),
                        radius = dotRadius,
                        center = Offset(startX + index * (dotDiameter + gap), center.y)
                    )
                }
            }

            BannerState.DRAW -> {
                val stroke = TicTacToeDimens.BANNER_GLYPH_STROKE.toPx()
                val half = size.minDimension * TicTacToeDimens.GLYPH_RADIUS_RATIO
                val offsetY = TicTacToeDimens.EQUALS_LINE_OFFSET.toPx()
                drawLine(
                    color = glyphColor,
                    start = Offset(center.x - half, center.y - offsetY),
                    end = Offset(center.x + half, center.y - offsetY),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = glyphColor,
                    start = Offset(center.x - half, center.y + offsetY),
                    end = Offset(center.x + half, center.y + offsetY),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

// --- Поле --------------------------------------------------------------------

/** Карточка поля 3×3 (`docs/UI_UX_SPEC.md` §5.4): `surface`, обводка `outline`, тень 2 dp. */
@Composable
private fun BoardCard(
    uiState: TicTacToeUiState,
    gridColor: Color,
    cellsEnabled: Boolean,
    roundInProgress: Boolean,
    roundFinished: Boolean,
    motionEnabled: Boolean,
    lineProgress: Float,
    onIntent: (TicTacToeIntent) -> Unit
) {
    val winnerColor = when (uiState.status) {
        RoundStatus.X_WON -> MaterialTheme.colorScheme.primary
        RoundStatus.O_WON -> MaterialTheme.colorScheme.tertiary
        else -> Color.Unspecified
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(TicTacToeDimens.BOARD_CARD_CORNER_RADIUS),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            TicTacToeDimens.BOARD_CARD_BORDER_WIDTH,
            MaterialTheme.colorScheme.outline
        ),
        shadowElevation = TicTacToeDimens.BOARD_CARD_ELEVATION
    ) {
        Box(modifier = Modifier.padding(TicTacToeDimens.BOARD_CARD_PADDING)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .testTag("board")
            ) {
                // Сетка (нижний слой).
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawGrid(gridColor)
                }

                // Клетки — интерактивный слой с testTag.
                Column(modifier = Modifier.fillMaxSize()) {
                    repeat(3) { row ->
                        Row(modifier = Modifier.weight(1f)) {
                            repeat(3) { col ->
                                val index = row * 3 + col
                                val cell = uiState.board[index]
                                val isWinningCell = uiState.winningLine?.contains(index) == true
                                // Кликабельна только свободная клетка в идущем раунде:
                                // занятая клетка и поле после финала — disabled для a11y.
                                val canPlay = cellsEnabled && roundInProgress && cell == EMPTY
                                TicTacToeCell(
                                    modifier = Modifier.weight(1f),
                                    index = index,
                                    cell = cell,
                                    isWinningCell = isWinningCell,
                                    winnerColor = winnerColor,
                                    enabled = canPlay,
                                    dimmed = uiState.isBotThinking,
                                    faded = roundFinished && uiState.status.isWon &&
                                        !isWinningCell && cell != EMPTY,
                                    onClickLabel = if (canPlay) {
                                        "Поставить ${uiState.currentPlayer}"
                                    } else {
                                        null
                                    },
                                    motionEnabled = motionEnabled,
                                    onClick = { onIntent(TicTacToeIntent.CellClicked(index)) }
                                )
                            }
                        }
                    }
                }

                // Линия победы (верхний слой, поверх клеток).
                val winningLine = uiState.winningLine
                if (uiState.status.isWon && winningLine != null) {
                    WinLine(
                        winner = if (uiState.status == RoundStatus.X_WON) Player.X else Player.O,
                        winningLine = winningLine,
                        progress = lineProgress,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

/**
 * Одиночная клетка поля (`docs/UI_UX_SPEC.md` §5.5, порядок модификаторов §5.9).
 *
 * Семантика:
 * - `contentDescription` — «Клетка {n}, пусто|X|O» (точный формат androidTest);
 * - `stateDescription` — «свободно» / «занято X» / «занято O», у линии победы + «выигрышная клетка»;
 * - `selected` и `disabled` — состояние линии победы и доступность действия;
 * - `onClickLabel` — что произойдёт по нажатию («Поставить X»).
 *
 * `graphicsLayer` для приглушения стоит до `semantics`, поэтому новый семантический
 * узел не появляется, а тег остаётся на узле с `contentDescription`.
 */
@Composable
private fun TicTacToeCell(
    modifier: Modifier = Modifier,
    index: Int,
    cell: Cell,
    isWinningCell: Boolean,
    winnerColor: Color,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    faded: Boolean = false,
    onClickLabel: String? = null,
    motionEnabled: Boolean = true,
    onClick: () -> Unit
) {
    val appearSpec: AnimationSpec<Float> = if (motionEnabled) {
        tween(durationMillis = TicTacToeDimens.CELL_APPEAR_DURATION_MS, easing = FastOutSlowInEasing)
    } else {
        snap()
    }
    val dimSpec: AnimationSpec<Float> = if (motionEnabled) {
        tween(durationMillis = TicTacToeDimens.CELL_DIM_DURATION_MS, easing = FastOutSlowInEasing)
    } else {
        snap()
    }

    val appearAlpha by animateFloatAsState(
        targetValue = if (cell != EMPTY) 1f else 0f,
        animationSpec = appearSpec,
        label = "cellAlpha"
    )
    val appearScale by animateFloatAsState(
        targetValue = if (cell != EMPTY) 1f else 0.6f,
        animationSpec = appearSpec,
        label = "cellScale"
    )
    val symbolAlpha by animateFloatAsState(
        targetValue = when {
            dimmed -> TicTacToeDimens.BOT_DIM_ALPHA
            faded -> TicTacToeDimens.LOSER_DIM_ALPHA
            else -> 1f
        },
        animationSpec = dimSpec,
        label = "cellDim"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressOverlayColor = MaterialTheme.colorScheme.onSurface

    // Победная подсветка приоритетнее press/hover: во время подсветки клетка уже неактивна.
    val cellBackground = when {
        isWinningCell && winnerColor != Color.Unspecified -> winnerColor.copy(alpha = 0.08f)
        enabled && pressed -> pressOverlayColor.copy(alpha = 0.06f)
        enabled && hovered -> pressOverlayColor.copy(alpha = 0.04f)
        else -> Color.Transparent
    }

    // Цвет и толщина линии вычисляются в composable-контексте.
    val cellColor = when (cell) {
        X -> MaterialTheme.colorScheme.primary
        O -> MaterialTheme.colorScheme.tertiary
        EMPTY -> Color.Unspecified
    }

    val description = when (cell) {
        EMPTY -> "пусто"
        X -> "X"
        O -> "O"
    }
    val stateText = when (cell) {
        EMPTY -> "свободно"
        X -> "занято X"
        O -> "занято O"
    }
    val fullStateText = if (isWinningCell) "$stateText, выигрышная клетка" else stateText

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("cell_$index")
            .graphicsLayer { alpha = symbolAlpha }
            .clip(RoundedCornerShape(TicTacToeDimens.CELL_CORNER_RADIUS))
            .background(cellBackground)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                contentDescription = "Клетка ${index + 1}, $description"
                stateDescription = fullStateText
                role = Role.Button
                if (isWinningCell) selected = true
                if (!enabled) disabled()
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.alpha = appearAlpha
                    this.scaleX = appearScale
                    this.scaleY = appearScale
                }
        ) {
            if (cell == EMPTY) return@Canvas

            val center = size.center
            val radius = min(size.width, size.height) * TicTacToeDimens.SYMBOL_RADIUS_RATIO
            val strokeWidth = TicTacToeDimens.SYMBOL_STROKE.toPx()

            if (cell == X) {
                drawLine(
                    color = cellColor,
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = cellColor,
                    start = Offset(center.x - radius, center.y + radius),
                    end = Offset(center.x + radius, center.y - radius),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            } else {
                drawCircle(
                    color = cellColor,
                    center = center,
                    radius = radius,
                    style = Stroke(width = strokeWidth)
                )
            }
        }
    }
}

/** Сетка поля 3×3: четыре линии 2 dp, `outline`, круглые концы (§5.4). */
private fun DrawScope.drawGrid(color: Color) {
    val cellWidth = size.width / 3f
    val cellHeight = size.height / 3f
    val strokeWidth = TicTacToeDimens.GRID_STROKE.toPx() // DrawScope сам является Density

    // Вертикальные линии.
    drawLine(
        color = color,
        start = Offset(cellWidth, 0f),
        end = Offset(cellWidth, size.height),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(2f * cellWidth, 0f),
        end = Offset(2f * cellWidth, size.height),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    // Горизонтальные линии.
    drawLine(
        color = color,
        start = Offset(0f, cellHeight),
        end = Offset(size.width, cellHeight),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(0f, 2f * cellHeight),
        end = Offset(size.width, 2f * cellHeight),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

/**
 * Линия победы: от центра первой клетки линии к центру третьей,
 * прогресс отрисовки 0f -> 1f за 300 мс, клиппинг по границе поля.
 */
@Composable
private fun WinLine(
    winner: Player,
    winningLine: List<Int>,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val winColor = when (winner) {
        Player.X -> MaterialTheme.colorScheme.primary
        Player.O -> MaterialTheme.colorScheme.tertiary
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cellSize = min(size.width, size.height) / 3f

        fun centerOf(index: Int): Offset {
            val row = index / 3
            val col = index % 3
            return Offset((col + 0.5f) * cellSize, (row + 0.5f) * cellSize)
        }

        val start = centerOf(winningLine[0])
        val end = centerOf(winningLine[2])

        // Интерполируем конечную точку по прогрессу: линия «дрисовывается».
        val currentEnd = Offset(
            start.x + (end.x - start.x) * progress,
            start.y + (end.y - start.y) * progress
        )

        // Клиппинг по прямоугольнику поля — линия не выходит за границы.
        clipRect {
            drawLine(
                color = winColor,
                start = start,
                end = currentEnd,
                strokeWidth = TicTacToeDimens.WIN_LINE_STROKE.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

// --- Настройки ---------------------------------------------------------------

/**
 * Карточка настроек (`docs/UI_UX_SPEC.md` §5.7). Группа «Режим» — последняя:
 * при выборе «Против бота» строки сложности и первого хода раскрываются над ней,
 * оставаясь в вьюпорте после `performScrollTo(mode_vs_bot)` (контракт §4.1).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCard(
    uiState: TicTacToeUiState,
    onIntent: (TicTacToeIntent) -> Unit
) {
    val config = uiState.config

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_panel"),
        shape = RoundedCornerShape(TicTacToeDimens.SETTINGS_CARD_CORNER_RADIUS),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            TicTacToeDimens.SETTINGS_CARD_BORDER_WIDTH,
            MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(TicTacToeDimens.SETTINGS_CARD_PADDING)) {
            if (config.mode == GameMode.VS_BOT) {
                GroupCaption(text = "Сложность")
                Spacer(Modifier.height(TicTacToeDimens.CAPTION_TO_CHIPS))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .testTag("difficulty_selector"),
                    horizontalArrangement = Arrangement.spacedBy(TicTacToeDimens.CHIP_GAP),
                    verticalArrangement = Arrangement.spacedBy(TicTacToeDimens.CHIP_GAP)
                ) {
                    SettingsChip(
                        label = "Лёгкий",
                        tag = "difficulty_easy",
                        selected = config.difficulty == BotDifficulty.EASY,
                        onClick = {
                            onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.EASY))
                        }
                    )
                    SettingsChip(
                        label = "Средний",
                        tag = "difficulty_medium",
                        selected = config.difficulty == BotDifficulty.MEDIUM,
                        onClick = {
                            onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.MEDIUM))
                        }
                    )
                    SettingsChip(
                        label = "Сложный",
                        tag = "difficulty_hard",
                        selected = config.difficulty == BotDifficulty.HARD,
                        onClick = {
                            onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.HARD))
                        }
                    )
                }

                Spacer(Modifier.height(TicTacToeDimens.GROUP_GAP))
                GroupCaption(text = "Первый ход")
                Spacer(Modifier.height(TicTacToeDimens.CAPTION_TO_CHIPS))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .testTag("first_move_selector"),
                    horizontalArrangement = Arrangement.spacedBy(TicTacToeDimens.CHIP_GAP),
                    verticalArrangement = Arrangement.spacedBy(TicTacToeDimens.CHIP_GAP)
                ) {
                    SettingsChip(
                        label = "Вы",
                        tag = "first_human",
                        selected = config.firstMover == FirstMover.HUMAN,
                        onClick = {
                            onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.HUMAN))
                        }
                    )
                    SettingsChip(
                        label = "Бот",
                        tag = "first_bot",
                        selected = config.firstMover == FirstMover.BOT,
                        onClick = {
                            onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
                        }
                    )
                }
                Spacer(Modifier.height(TicTacToeDimens.CAPTION_TO_CHIPS))
                Text(
                    text = uiState.humanSymbolLabel.orEmpty(),
                    modifier = Modifier.testTag("human_symbol_label"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(TicTacToeDimens.GROUP_GAP))
            }

            // Группа «Режим» — последняя в карточке (см. KDoc выше).
            GroupCaption(text = "Режим")
            Spacer(Modifier.height(TicTacToeDimens.CAPTION_TO_CHIPS))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(TicTacToeDimens.CHIP_GAP),
                verticalArrangement = Arrangement.spacedBy(TicTacToeDimens.CHIP_GAP)
            ) {
                SettingsChip(
                    label = "PvP",
                    tag = "mode_pvp",
                    selected = config.mode == GameMode.PVP,
                    onClick = { onIntent(TicTacToeIntent.ModeSelected(GameMode.PVP)) }
                )
                SettingsChip(
                    label = "Против бота",
                    tag = "mode_vs_bot",
                    selected = config.mode == GameMode.VS_BOT,
                    onClick = { onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT)) }
                )
            }
        }
    }
}

/** Подпись группы чипов: `labelMedium`, `onSurfaceVariant`, отступ 4 dp. */
@Composable
private fun GroupCaption(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = TicTacToeDimens.CAPTION_START_PADDING),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Чип настройки (§5.7): `FilterChip` с `selected`-семантикой, фактической целью ≥ 48 dp
 * и четырьмя признаками выбора — заливка, рамка, галочка, вес шрифта.
 */
@Composable
private fun SettingsChip(
    label: String,
    tag: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag),
        shape = RoundedCornerShape(TicTacToeDimens.CHIP_CORNER_RADIUS),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = colorScheme.onSurfaceVariant,
            selectedContainerColor = colorScheme.secondaryContainer,
            selectedLabelColor = colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = colorScheme.onSecondaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colorScheme.outline,
            selectedBorderColor = colorScheme.secondary,
            borderWidth = TicTacToeDimens.CHIP_BORDER_WIDTH,
            selectedBorderWidth = TicTacToeDimens.CHIP_BORDER_WIDTH
        ),
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(TicTacToeDimens.CHIP_CHECK_SIZE),
                    tint = colorScheme.onSecondaryContainer
                )
            }
        } else {
            null
        }
    )
}

/**
 * Размерные константы экрана (`docs/UI_UX_SPEC.md` §4.2, §5). Собраны в одном месте,
 * чтобы значения спеки не расползались по композаблам.
 */
private object TicTacToeDimens {
    // Корень и вертикальный ритм (§4.2).
    val SCREEN_HORIZONTAL_PADDING = 16.dp
    val SCREEN_TOP_PADDING = 12.dp
    val SCREEN_BOTTOM_PADDING = 8.dp
    val HEADER_TO_SCORE = 8.dp
    val SCORE_TO_BANNER = 8.dp
    val BANNER_TO_BOARD = 12.dp
    val BOARD_TO_CTA = 12.dp
    val CTA_TO_SETTINGS = 12.dp

    // BrandHeader (§5.1).
    val HEADER_MIN_HEIGHT = 40.dp
    val HEADER_GAP = 8.dp
    val BRAND_MARK_SIZE = 28.dp
    val BRAND_MARK_STROKE = 2.5.dp
    val BRAND_MARK_INSET = 1.5.dp

    // Счёт (§5.2).
    val SCORE_GAP = 8.dp
    val SCORE_PILL_MIN_HEIGHT = 44.dp
    val SCORE_PILL_CORNER_RADIUS = 14.dp
    val SCORE_PILL_ELEVATION = 1.dp
    val SCORE_PILL_Horizontal_PADDING = 12.dp
    val SCORE_PILL_VERTICAL_PADDING = 8.dp
    val SCORE_GLYPH_SIZE = 18.dp
    val SCORE_GLYPH_STROKE = 2.dp
    val SCORE_GLYPH_GAP = 6.dp

    // Hero-баннер (§5.3).
    val BANNER_MIN_HEIGHT = 56.dp
    val BANNER_CORNER_RADIUS = 16.dp
    val BANNER_BORDER_WIDTH = 1.5.dp
    val BANNER_HORIZONTAL_PADDING = 16.dp
    val BANNER_VERTICAL_PADDING = 12.dp
    val BANNER_GLYPH_SIZE = 20.dp
    val BANNER_GLYPH_STROKE = 2.5.dp
    val BANNER_GLYPH_GAP = 12.dp
    val GLYPH_RADIUS_RATIO = 0.34f
    val BOT_DOT_SIZE = 4.dp
    val BOT_DOT_GAP = 4.dp
    val BOT_DOT_ALPHAS = floatArrayOf(0.45f, 0.7f, 1f)
    val EQUALS_LINE_OFFSET = 3.dp

    // Поле (§5.4–5.6).
    val BOARD_CARD_CORNER_RADIUS = 20.dp
    val BOARD_CARD_BORDER_WIDTH = 1.dp
    val BOARD_CARD_ELEVATION = 2.dp
    val BOARD_CARD_PADDING = 12.dp
    val GRID_STROKE = 2.dp
    val CELL_CORNER_RADIUS = 12.dp
    val SYMBOL_STROKE = 6.dp
    val SYMBOL_RADIUS_RATIO = 0.34f
    val WIN_LINE_STROKE = 7.dp

    // Движение (§7).
    const val WIN_LINE_DURATION_MS = 300
    const val CELL_APPEAR_DURATION_MS = 180
    const val CELL_DIM_DURATION_MS = 200
    const val BANNER_COLOR_DURATION_MS = 200
    const val BOT_DIM_ALPHA = 0.45f
    const val LOSER_DIM_ALPHA = 0.35f

    // CTA (§5.8).
    val CTA_MIN_HEIGHT = 52.dp
    val CTA_CORNER_RADIUS = 16.dp
    val CTA_HORIZONTAL_PADDING = 16.dp
    val CTA_VERTICAL_PADDING = 12.dp

    // Настройки (§5.7).
    val SETTINGS_CARD_CORNER_RADIUS = 16.dp
    val SETTINGS_CARD_BORDER_WIDTH = 1.dp
    val SETTINGS_CARD_PADDING = 12.dp
    val GROUP_GAP = 12.dp
    val CAPTION_TO_CHIPS = 4.dp
    val CAPTION_START_PADDING = 4.dp
    val CHIP_GAP = 8.dp
    val CHIP_CORNER_RADIUS = 12.dp
    val CHIP_BORDER_WIDTH = 1.dp
    val CHIP_CHECK_SIZE = 16.dp
}
