package com.example.game.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import com.example.game.domain.isWon
import com.example.game.presentation.TicTacToeIntent
import com.example.game.presentation.TicTacToeUiState
import kotlin.math.min

@Composable
fun TicTacToeScreen(
    uiState: TicTacToeUiState,
    onIntent: (TicTacToeIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    // Анимация линии победы: прогресс 0f -> 1f за 300 мс.
    val lineProgress by animateFloatAsState(
        targetValue = if (uiState.status.isWon) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "winLineProgress"
    )

    // Цвета вычисляются в composable-контексте (не внутри Canvas-лямбд).
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    // Пока думает бот, клетки визуально приглушены и не принимают клики.
    val cellsEnabled = !uiState.isBotThinking

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("tictactoe_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SettingsPanel(uiState = uiState, onIntent = onIntent)

        // Счёт партии: три отдельных текста с собственными testTag.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "X: ${uiState.score.xWins}",
                modifier = Modifier.testTag("score_x"),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "O: ${uiState.score.oWins}",
                modifier = Modifier.testTag("score_o"),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Ничьи: ${uiState.score.draws}",
                modifier = Modifier.testTag("score_draws"),
                style = MaterialTheme.typography.titleLarge
            )
        }

        // Индикатор хода / статуса раунда. Во время раздумий бота это тот же
        // элемент, но с тегом bot_thinking_indicator (§5.2 допускает совпадение).
        Text(
            text = uiState.turnText,
            modifier = Modifier.testTag(
                if (uiState.isBotThinking) "bot_thinking_indicator" else "turn_indicator"
            ),
            style = MaterialTheme.typography.bodyLarge
        )

        // Игровое поле 3×3: квадрат, вписанное по ширине.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .align(Alignment.CenterHorizontally)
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
                            TicTacToeCell(
                                modifier = Modifier.weight(1f),
                                index = index,
                                cell = uiState.board[index],
                                isWinningCell = uiState.winningLine?.contains(index) == true,
                                enabled = cellsEnabled,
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

        // Кнопка «Новая игра» — всегда доступна, включая время анимации победы.
        Button(
            onClick = { onIntent(TicTacToeIntent.NewGameClicked) },
            modifier = Modifier
                .testTag("new_game_button")
                .width(200.dp)
        ) {
            Text(text = "Новая игра")
        }
    }
}

/**
 * Панель настроек режима. В PvP показывается только выбор режима;
 * сложность и первый ход — исключительно в VS_BOT.
 */
@Composable
private fun SettingsPanel(
    uiState: TicTacToeUiState,
    onIntent: (TicTacToeIntent) -> Unit
) {
    val config = uiState.config

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = config.mode == GameMode.PVP,
                onClick = { onIntent(TicTacToeIntent.ModeSelected(GameMode.PVP)) },
                label = { Text("PvP") },
                modifier = Modifier.testTag("mode_pvp")
            )
            FilterChip(
                selected = config.mode == GameMode.VS_BOT,
                onClick = { onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT)) },
                label = { Text("Против бота") },
                modifier = Modifier.testTag("mode_vs_bot")
            )
        }

        if (config.mode == GameMode.VS_BOT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("difficulty_selector")
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DifficultyChip(
                    label = "Лёгкий",
                    tag = "difficulty_easy",
                    selected = config.difficulty == BotDifficulty.EASY,
                    onSelect = { onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.EASY)) }
                )
                DifficultyChip(
                    label = "Средний",
                    tag = "difficulty_medium",
                    selected = config.difficulty == BotDifficulty.MEDIUM,
                    onSelect = { onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.MEDIUM)) }
                )
                DifficultyChip(
                    label = "Сложный",
                    tag = "difficulty_hard",
                    selected = config.difficulty == BotDifficulty.HARD,
                    onSelect = { onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.HARD)) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("first_move_selector")
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = config.firstMover == FirstMover.HUMAN,
                    onClick = { onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.HUMAN)) },
                    label = { Text("Вы") },
                    modifier = Modifier.testTag("first_human")
                )
                FilterChip(
                    selected = config.firstMover == FirstMover.BOT,
                    onClick = { onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT)) },
                    label = { Text("Бот") },
                    modifier = Modifier.testTag("first_bot")
                )
            }

            Text(
                text = uiState.humanSymbolLabel.orEmpty(),
                modifier = Modifier.testTag("human_symbol_label"),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun DifficultyChip(
    label: String,
    tag: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onSelect,
        label = { Text(label) },
        modifier = Modifier.testTag(tag)
    )
}

/**
 * Одиночная клетка поля. Рисует символ X или O с анимацией появления (alpha + scale, 180 мс).
 */
@Composable
private fun TicTacToeCell(
    modifier: Modifier = Modifier,
    index: Int,
    cell: Cell,
    isWinningCell: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (cell != EMPTY) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "cellAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (cell != EMPTY) 1f else 0.6f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "cellScale"
    )

    // Цвет и толщина линии вычисляются в composable-контексте.
    val cellColor = when (cell) {
        X -> MaterialTheme.colorScheme.primary
        O -> MaterialTheme.colorScheme.tertiary
        EMPTY -> Color.Unspecified
    }
    val strokeWidth = with(LocalDensity.current) { 6.dp.toPx() }
    val cellAlpha = if (enabled) 1f else 0.45f

    val description = when (cell) {
        EMPTY -> "пусто"
        X -> "X"
        O -> "O"
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("cell_$index")
            .graphicsLayer { this.alpha = cellAlpha }
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = "Клетка ${index + 1}, $description"
                role = Role.Button
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.alpha = alpha
                    this.scaleX = scale
                    this.scaleY = scale
                }
        ) {
            if (cell == EMPTY) return@Canvas

            val center = size.center
            val radius = min(size.width, size.height) * 0.34f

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

/**
 * Сетка поля 3×3.
 */
private fun DrawScope.drawGrid(color: Color) {
    val cellWidth = size.width / 3f
    val cellHeight = size.height / 3f
    val strokeWidth = 2.dp.toPx() // DrawScope сам является Density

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
 * прогресс отрисовки 0f -> 1f, клиппинг по границе поля.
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

        // Интерполируем конечную точку по прогрессу: линия «дрисовывается» от первой к третьей клетке.
        val currentEnd = Offset(
            start.x + (end.x - start.x) * progress,
            start.y + (end.y - start.y) * progress
        )

        val strokeWidth = 7.dp.toPx() // DrawScope сам является Density

        // Клиппинг по прямоугольнику поля — линия не выходит за границы.
        clipRect {
            drawLine(
                color = winColor,
                start = start,
                end = currentEnd,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
