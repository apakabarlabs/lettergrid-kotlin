package fm.apakabar.lettergrid

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.serializer
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlacementCheckTests {
    @Serializable
    private data class Rule(
        val directions: List<Direction>,
        val turns: Int,
    ) {
        val value: WordRule get() = WordRule(directions, turns)
    }

    @Serializable
    private data class Case(
        val name: String,
        val columns: Int,
        val rows: Int,
        val maxRows: Int? = null,
        val directions: List<Direction>? = null,
        val rules: List<Rule>? = null,
        val firstDirection: Direction? = null,
        val firstRule: Rule? = null,
        val leadingRules: List<Rule>? = null,
        val weights: Map<String, Double>,
        val downWords: List<Int>,
        val words: List<String>,
        val placement: String,
        val request: String,
    ) {
        fun generator(): BoardGenerator {
            val filler = LetterWeights(weights)
            val quota = downWords[0]..downWords[1]
            if (rules != null) {
                return BoardGenerator(
                    BoardSize(columns, rows, maxRows),
                    rules = rules.map { it.value },
                    filler = Filler(filler),
                    limits = PlacementLimits(downWords = quota),
                )
            }
            return BoardGenerator(
                BoardSize(columns, rows, maxRows),
                rules = listOf(WordRule.straight(checkNotNull(directions))),
                filler = Filler(filler),
                limits = PlacementLimits(downWords = quota),
            )
        }

        fun check(generator: BoardGenerator) {
            if (leadingRules != null) {
                generator.checkPlacement(words, leadingRules.map { it.value })
            } else {
                generator.checkPlacement(
                    words,
                    firstRule =
                        firstRule?.value ?: firstDirection?.let { WordRule.straight(listOf(it)) },
                )
            }
        }

        fun prepare(generator: BoardGenerator): BoardRequest =
            if (leadingRules != null) {
                generator.request(words, leadingRules.map { it.value })
            } else {
                generator.request(
                    words,
                    firstRule =
                        firstRule?.value ?: firstDirection?.let { WordRule.straight(listOf(it)) },
                )
            }

        fun assertFailure(
            outcome: String,
            failure: BoardGenerator.Failure,
        ) {
            val cells = words.map { it.cellUppercased }
            when (outcome) {
                "invalidConfiguration" -> {
                    assertIs<BoardGenerator.Failure.InvalidConfiguration>(failure, name)
                }

                "unsettled" -> {
                    assertEquals(BoardGenerator.Failure.Unsettled(cells, columns, maxRows ?: rows), failure, name)
                }

                else -> {
                    assertEquals(BoardGenerator.Failure.NoRoom(cells, columns, rows), failure, name)
                }
            }
        }
    }

    @Test
    fun placementAndCompletePreparationHaveSeparateGuarantees() {
        for (item in Fixtures.decode("placement-checks", ListSerializer(serializer<Case>()))) {
            val generator = item.generator()
            if (item.placement == "placed") {
                assertTrue(item.request == "prepared" || item.request == "unsettled", item.name)
                item.check(generator)
            } else {
                item.assertFailure(
                    item.placement,
                    assertFailsWith<BoardGenerator.Failure>(item.name) { item.check(generator) },
                )
            }
            if (item.request == "prepared") {
                val request = item.prepare(generator)
                for (seed in 0uL..2uL) {
                    assertEquals(
                        item.words.map { it.cellUppercased },
                        request.board(seed).placements.map { it.word },
                        item.name,
                    )
                }
            } else {
                item.assertFailure(
                    item.request,
                    assertFailsWith<BoardGenerator.Failure>(item.name) { item.prepare(generator) },
                )
            }
        }
    }
}
