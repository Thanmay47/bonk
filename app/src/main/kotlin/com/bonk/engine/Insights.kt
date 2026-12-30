package com.bonk.engine

data class RiskSpot(val app: String, val part: DayPart, val risk: Risk)

data class StepInResult(val kind: StepIn, val left: Int, val total: Int)

object Insights {
    /** Ratings needed before a time of day is worth pointing at. */
    private const val ENOUGH = 3

    /** The app and time of day that go wrong most often, or null when nothing stands out yet. */
    fun riskiest(history: History, policy: StepInPolicy = StepInPolicy()): RiskSpot? =
        history.sessions.map { it.app to it.part }.distinct()
            .map { (app, part) -> RiskSpot(app, part, policy.risk(app, part, history)) }
            .filter { it.risk.rated >= ENOUGH && it.risk.unwanted * 2 >= it.risk.rated }
            .maxByOrNull { it.risk.value }

    fun stepInResults(history: History): List<StepInResult> = StepIn.entries.mapNotNull { kind ->
        val tries = history.stepIns.filter { it.kind == kind }
        if (tries.isEmpty()) null else StepInResult(kind, tries.count { it.left }, tries.size)
    }

    /** Counts answers, most common first. Answers with several picks hold one per line. */
    fun ranked(values: List<String>): List<Pair<String, Int>> =
        values.flatMap { it.lines() }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().toList().sortedWith(compareBy({ -it.second }, { it.first }))

    /**
     * How many prompts were followed by opening a watched app within five minutes. If this climbs, the
     * prompts are causing the habit they're meant to measure.
     */
    fun promptsThatLedToScrolling(promptTimes: List<Long>, sessionStarts: List<Long>): Int =
        promptTimes.count { prompt -> sessionStarts.any { it in prompt..prompt + 5 * 60_000L } }
}
