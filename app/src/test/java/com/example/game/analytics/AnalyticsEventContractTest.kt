package com.example.game.analytics

import com.example.game.domain.BotDifficulty
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * Контрактные тесты `FEAT-03` — `AC-AL-20…22` из `docs/ANALYTICS.md` §7.
 *
 * Проверяют не поведение, а инварианты контракта: аналитика не протекает в UI,
 * в payload нет `String`/PII и wire-имена событий стабильны.
 */
class AnalyticsEventContractTest {

    private companion object {
        /** Имена схемы из `docs/ANALYTICS.md` §5.2. */
        val EXPECTED_NAMES = listOf(
            "session_started",
            "mode_selected",
            "difficulty_selected",
            "first_mover_selected",
            "round_started",
            "move_made",
            "round_finished",
            "round_abandoned",
            "new_game_clicked"
        )

        val ALLOWED_PRIMITIVES: Set<Class<*>> = setOf(
            Int::class.javaPrimitiveType!!,
            Long::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,
            Int::class.javaObjectType,
            Long::class.javaObjectType,
            Boolean::class.javaObjectType
        )
    }

    // --- AC-AL-20: нет трекинга в UI ---------------------------------------

    @Test
    fun `AC-AL-20 analytics types are not referenced from ui or MainActivity`() {
        val sourceRoot = findSourceRoot()
        val candidates = listOf(
            File(sourceRoot, "ui"),
            File(sourceRoot, "MainActivity.kt")
        )

        val files = candidates.flatMap { candidate ->
            if (candidate.isDirectory) {
                candidate.walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
                    .toList()
            } else {
                listOf(candidate)
            }
        }

        assertTrue(files.isNotEmpty(), "не найдены файлы UI-слоя в ${sourceRoot.absolutePath}")
        files.forEach { assertTrue(it.isFile, "ожидался файл: ${it.absolutePath}") }

        val offenders = files.filter { file ->
            val text = file.readText()
            text.contains("GameAnalytics") || text.contains("AnalyticsEvent")
        }.map { it.path }

        assertTrue(
            offenders.isEmpty(),
            "аналитика должна рождаться только в presentation/analytics, найдено в: $offenders"
        )
    }

    // --- AC-AL-21: нет String-полей и PII ----------------------------------

    @Test
    fun `AC-AL-21 event payloads have no String fields`() {
        val subclasses = eventSubclasses()
        assertEquals(EXPECTED_NAMES.size, subclasses.size, "ожидались все события схемы")

        subclasses.forEach { type ->
            val owner = type.simpleName
            type.declaredFields
                .filterNot { Modifier.isStatic(it.modifiers) }
                .forEach { field ->
                    assertNotEquals(
                        String::class.java,
                        field.type,
                        "$owner.${field.name}: String-поля в payload запрещены"
                    )
                    assertAllowedPayloadType(field.type, "$owner.${field.name}")
                }
            type.declaredConstructors.forEach { constructor ->
                constructor.parameterTypes.forEach { parameterType ->
                    assertNotEquals(
                        String::class.java,
                        parameterType,
                        "$owner: String-параметр конструктора запрещён"
                    )
                }
            }
        }
    }

    // --- AC-AL-22: стабильные имена ----------------------------------------

    @Test
    fun `AC-AL-22 every event exposes its stable wire name`() {
        val instances = listOf<AnalyticsEvent>(
            AnalyticsEvent.SessionStarted(
                GameMode.PVP, BotDifficulty.MEDIUM, FirstMover.HUMAN, false, 0
            ),
            AnalyticsEvent.ModeSelected(GameMode.PVP, GameMode.VS_BOT),
            AnalyticsEvent.DifficultySelected(BotDifficulty.HARD, BotDifficulty.EASY),
            AnalyticsEvent.FirstMoverSelected(FirstMover.BOT, FirstMover.HUMAN),
            AnalyticsEvent.RoundStarted(
                1, GameMode.PVP, BotDifficulty.MEDIUM, FirstMover.HUMAN, RoundStartTrigger.INITIAL
            ),
            AnalyticsEvent.MoveMade(MoveActor.HUMAN, Player.X, 0, 1, GameMode.PVP, BotDifficulty.MEDIUM),
            AnalyticsEvent.RoundFinished(
                1, RoundStatus.X_WON, Player.X, HumanResult.NOT_APPLICABLE, 5, 3000L,
                GameMode.PVP, BotDifficulty.MEDIUM, FirstMover.HUMAN
            ),
            AnalyticsEvent.RoundAbandoned(
                1, AbandonReason.NEW_GAME, 3, 100L, GameMode.PVP, BotDifficulty.MEDIUM
            ),
            AnalyticsEvent.NewGameClicked(1, RoundPhase.IN_PROGRESS, 3)
        )

        assertEquals(EXPECTED_NAMES, instances.map { it.name })
        assertEquals(EXPECTED_NAMES.size, instances.map { it.name }.toSet().size, "имена не должны повторяться")

        // Ведущее `name`-свойство есть у каждого наследника контракта.
        val eventSubclassNames = eventSubclasses().map { it.simpleName }.toSet()
        val instanceSubclassNames = instances.map { it.javaClass.simpleName }.toSet()
        assertEquals(eventSubclassNames, instanceSubclassNames)
        eventSubclasses().forEach { type ->
            assertTrue(
                type.methods.any { it.name == "getName" && it.parameterCount == 0 },
                "${type.simpleName}: нет публичного свойства name"
            )
        }
    }

    // --- Вспомогательное ---------------------------------------------------

    /**
     * Корень пакета `com.example.game` в исходниках. Юнит-тесты Gradle запускаются
     * из корня проекта или модуля, поэтому пробуем оба варианта и поднимаемся вверх.
     */
    private fun findSourceRoot(): File {
        val direct = listOf(
            File("app/src/main/java/com/example/game"),
            File("src/main/java/com/example/game")
        )
        direct.firstOrNull { it.isDirectory }?.let { return it }

        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            listOf(
                File(dir, "app/src/main/java/com/example/game"),
                File(dir, "src/main/java/com/example/game")
            ).firstOrNull { it.isDirectory }?.let { return it }
            dir = dir.parentFile
        }
        throw IllegalStateException("не найдена директория исходников com/example/game")
    }

    private fun eventSubclasses(): List<Class<*>> {
        val sealed = AnalyticsEvent::class.java
        val permitted: List<Class<*>> = sealed.permittedSubclasses?.toList().orEmpty()
        val declared = sealed.declaredClasses.filter { sealed.isAssignableFrom(it) }
        return (permitted + declared).distinct()
    }

    private fun assertAllowedPayloadType(type: Class<*>, owner: String) {
        val allowed = type in ALLOWED_PRIMITIVES || type.isEnum
        assertTrue(
            allowed,
            "$owner: недопустимый тип payload ${type.name} — разрешены enum/Int/Long/Boolean"
        )
    }
}
