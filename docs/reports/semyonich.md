📋 **Федька (Аналитик) — FEAT-03: продуктовая аналитика**

Спроектировал измерение игры, которую раньше не наблюдали: `docs/ANALYTICS.md`.

Что внутри:
- 8 вопросов и 12 KPI с формулами: активация ≥ 80 %, первый ход за ≤ 10 с, 2.5+ раунда за сессию, завершаемость раунда ≥ 85 %, реванш после поражения ≥ 50 %.
- win rate по сложности как контроль качества бота: на `HARD` побед человека быть не должно, `EASY` 55–70 %, `MEDIUM` 30–50 %; ненулевой `HARD` — сигнал регрессии `BotEngine`.
- воронка из 5 шагов, 9 событий: `session_started`, `mode_selected`, `difficulty_selected`, `first_mover_selected`, `round_started`, `move_made` (HUMAN/BOT раздельно), `round_finished`, `round_abandoned`, `new_game_clicked` — только реальные изменения.
- контракт под текущий код: `fun interface GameAnalytics` + `sealed interface AnalyticsEvent`, no-op по умолчанию, два параметра конструктора `TicTacToeViewModel` с дефолтами — 98 тестов не трогаем, `domain`/`ui` не меняются.
- 23 AC `AC-AL-01…23`: exactly-once, `duration_ms = null` для восстановленного раунда, запрет `String`-полей (никакого PII).

Риски Петьке: ход бота в `scheduleBotMoveIfNeeded` пишет `_uiState` напрямую — свести в `applyState`, иначе два пути эмиссии; нужен флаг «восстановлено», чтобы не эмитить `round_started` после process death; abandonment при смерти процесса неизмерим — осознанный недосчёт.

Ветка — `refactor/tictactoe`, STATE → `READY_FOR_DEV`.
