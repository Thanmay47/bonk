package com.bonk.data

import java.time.Instant
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class Export(private val dao: BonkDao, private val apps: Apps) {

    suspend fun json(): String {
        val checkIns = dao.checkIns(0).first()
        val answers = dao.answers(0).first().groupBy { it.checkInId }
        return JSONObject()
            .put("exportedAt", Instant.now().toString())
            .put("checkIns", array(checkIns) { checkIn ->
                JSONObject()
                    .put("at", time(checkIn.at))
                    .put("moment", checkIn.moment.name)
                    .put("startedByYou", checkIn.manual)
                    .put("sessionId", checkIn.sessionId ?: JSONObject.NULL)
                    .put("answers", array(answers[checkIn.id].orEmpty()) {
                        JSONObject().put("question", it.question).put("answer", it.value).put("at", time(it.at))
                    })
            })
            .put("sessions", array(dao.sessions(0).first()) {
                JSONObject()
                    .put("id", it.id)
                    .put("app", apps.label(it.app))
                    .put("start", time(it.startedAt))
                    .put("end", it.endedAt?.let(::time) ?: JSONObject.NULL)
                    .put("reason", it.reason?.label ?: JSONObject.NULL)
                    .put("worthIt", it.worthIt ?: JSONObject.NULL)
            })
            .put("decisions", array(dao.decisions(0).first()) {
                JSONObject()
                    .put("at", time(it.at))
                    .put("app", apps.label(it.app))
                    .put("trigger", it.trigger.name)
                    .put("stepIn", it.kind?.name ?: JSONObject.NULL)
                    .put("risk", it.risk)
                    .put("why", it.why)
                    .put("leftSoon", it.leftSoon ?: JSONObject.NULL)
            })
            .toString(2)
    }

    suspend fun csv(): String {
        val checkIns = dao.checkIns(0).first().associateBy { it.id }
        return buildString {
            append("time,moment,started_by_you,question,answer\n")
            dao.answers(0).first().sortedBy { it.at }.forEach { answer ->
                val checkIn = checkIns[answer.checkInId]
                append(
                    listOf(time(answer.at), checkIn?.moment?.name.orEmpty(), checkIn?.manual?.toString().orEmpty(), answer.question, answer.value.replace("\n", "; "))
                        .joinToString(",") { csvCell(it) },
                )
                append('\n')
            }
        }
    }

    private fun time(at: Long) = Instant.ofEpochMilli(at).toString()

    private fun <T> array(items: List<T>, map: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(map(it)) } }
}

/** Quotes a cell, and stops spreadsheets from running answers that start like a formula. */
internal fun csvCell(value: String): String {
    val safe = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}
