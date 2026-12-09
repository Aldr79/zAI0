package com.example.game.analytics

/**
 * Единственная точка отправки продуктовой аналитики (`FEAT-03`).
 *
 * Инварианты: реализация НЕ бросает исключений, НЕ блокирует вызывающий поток,
 * не содержит сети и не знает про Android. По умолчанию — [NoOpGameAnalytics].
 *
 * `fun interface` (SAM) позволяет в тестах писать `GameAnalytics { events += it }`.
 */
fun interface GameAnalytics {
    fun track(event: AnalyticsEvent)
}

/** Заглушка по умолчанию: аналитика не подключена, поведение игры не меняется. */
object NoOpGameAnalytics : GameAnalytics {
    override fun track(event: AnalyticsEvent) = Unit
}
