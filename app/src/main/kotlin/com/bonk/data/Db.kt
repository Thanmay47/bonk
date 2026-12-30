package com.bonk.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.bonk.engine.Reason
import com.bonk.engine.StepIn
import com.bonk.engine.Trigger
import kotlinx.coroutines.flow.Flow

enum class QuestionType(val label: String) {
    CHOICE("Pick one"),
    SEVERAL("Pick any"),
    YES_NO("Yes or no"),
    SCALE("1 to 5"),
    NUMBER("Number"),
    NOTE("Note"),
}

/** When a question is asked. A check-in uses the questions that share its moment. */
enum class Moment(val label: String, val detail: String) {
    RANDOM("During the day", "At surprise times while you're awake"),
    AFTER("After scrolling", "When you leave a watched app, at most once an hour"),
    WAKE("Waking up", "When your day starts"),
    SLEEP("Going to sleep", "When you switch bonk to asleep"),
}

@Entity(tableName = "questions")
data class Question(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val type: QuestionType,
    val moment: Moment,
    /** One option per line. */
    val options: String = "",
    val enabled: Boolean = true,
    val position: Int = 0,
    /** Set on questions whose answers bonk uses itself. */
    val role: String? = null,
) {
    val optionList: List<String> get() = options.lines().filter { it.isNotBlank() }

    companion object {
        const val ROLE_WORTH_IT = "worth_it"
        const val ROLE_INTENT = "intent"
        const val ROLE_MOOD = "mood"
    }
}

@Entity(tableName = "check_ins", indices = [Index("at")])
data class CheckIn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val moment: Moment,
    /** True when the user started it instead of bonk. */
    val manual: Boolean = false,
    val sessionId: Long? = null,
    val closedAt: Long? = null,
)

@Entity(tableName = "answers", indices = [Index("checkInId"), Index("questionId")])
data class Answer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val checkInId: Long,
    val questionId: Long,
    /** Copied so old answers still make sense after the question is edited. */
    val question: String,
    val value: String,
    val at: Long,
)

@Entity(tableName = "sessions", indices = [Index("startedAt")])
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val app: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val reason: Reason? = null,
    val worthIt: Boolean? = null,
)

@Entity(tableName = "decisions", indices = [Index("at")])
data class DecisionLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val app: String,
    val sessionId: Long,
    val trigger: Trigger,
    /** Null when bonk held off. */
    val kind: StepIn?,
    val risk: Double,
    val why: String,
    /** Whether the user left soon after. Null until known, or when bonk held off. */
    val leftSoon: Boolean? = null,
    /** True when a rule the user set sent them back from short videos, so bonk made no choice. */
    val byRule: Boolean = false,
)

@Dao
interface BonkDao {
    @Query("SELECT * FROM questions ORDER BY moment, position, id")
    fun questions(): Flow<List<Question>>

    @Query("SELECT * FROM questions WHERE moment = :moment AND enabled = 1 ORDER BY position, id")
    suspend fun questionsFor(moment: Moment): List<Question>

    @Query("SELECT COUNT(*) FROM questions")
    suspend fun questionCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveQuestion(question: Question): Long

    @Insert
    suspend fun insertQuestions(questions: List<Question>)

    @Query("DELETE FROM questions WHERE id = :id")
    suspend fun deleteQuestion(id: Long)

    @Insert
    suspend fun insertCheckIn(checkIn: CheckIn): Long

    @Query("SELECT * FROM check_ins WHERE id = :id")
    suspend fun checkIn(id: Long): CheckIn?

    @Query("SELECT * FROM check_ins WHERE closedAt IS NULL AND manual = 0 AND at > :since ORDER BY at DESC LIMIT 1")
    suspend fun openCheckIn(since: Long): CheckIn?

    @Query("SELECT COUNT(*) FROM check_ins WHERE moment = :moment AND at > :since")
    suspend fun checkInCount(moment: Moment, since: Long): Int

    @Query("SELECT COUNT(DISTINCT c.id) FROM check_ins c JOIN answers a ON a.checkInId = c.id WHERE c.moment = :moment AND c.at > :since")
    suspend fun answeredCount(moment: Moment, since: Long): Int

    @Query("UPDATE check_ins SET closedAt = :at WHERE closedAt IS NULL AND id != :except")
    suspend fun closeOthers(except: Long, at: Long)

    @Query("UPDATE check_ins SET closedAt = :at WHERE id = :id")
    suspend fun closeCheckIn(id: Long, at: Long)

    @Query("DELETE FROM check_ins WHERE id = :id")
    suspend fun deleteCheckIn(id: Long)

    @Query("SELECT * FROM check_ins WHERE at > :since ORDER BY at DESC")
    fun checkIns(since: Long): Flow<List<CheckIn>>

    @Insert
    suspend fun insertAnswer(answer: Answer)

    @Query("SELECT * FROM answers WHERE checkInId = :checkInId")
    suspend fun answersTo(checkInId: Long): List<Answer>

    @Query("SELECT * FROM answers WHERE at > :since ORDER BY at DESC")
    fun answers(since: Long): Flow<List<Answer>>

    @Query("SELECT value FROM answers WHERE questionId = :questionId ORDER BY at DESC LIMIT 200")
    suspend fun recentValues(questionId: Long): List<String>

    @Query(
        "SELECT a.value FROM answers a JOIN questions q ON q.id = a.questionId " +
            "WHERE q.role = :role AND a.at > :since ORDER BY a.at DESC LIMIT 1",
    )
    suspend fun latestAnswer(role: String, since: Long): String?

    @Insert
    suspend fun insertSession(session: Session): Long

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun session(id: Long): Session?

    @Update
    suspend fun updateSession(session: Session)

    @Query("UPDATE sessions SET reason = :reason WHERE id = :id")
    suspend fun setReason(id: Long, reason: Reason)

    @Query("UPDATE sessions SET endedAt = :at WHERE id = :id")
    suspend fun endSession(id: Long, at: Long)

    @Query("UPDATE sessions SET worthIt = :worthIt WHERE id = :id")
    suspend fun setWorthIt(id: Long, worthIt: Boolean)

    @Query("SELECT * FROM sessions WHERE startedAt > :since ORDER BY startedAt DESC")
    fun sessions(since: Long): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE startedAt > :since AND (reason IS NOT NULL OR worthIt IS NOT NULL)")
    suspend fun ratedSessions(since: Long): List<Session>

    @Insert
    suspend fun insertDecision(decision: DecisionLog): Long

    @Query("UPDATE decisions SET leftSoon = :left WHERE id = :id AND leftSoon IS NULL")
    suspend fun setOutcome(id: Long, left: Boolean)

    @Query("SELECT * FROM decisions WHERE at > :since ORDER BY at DESC")
    fun decisions(since: Long): Flow<List<DecisionLog>>

    @Query("SELECT * FROM decisions WHERE at > :since AND leftSoon IS NOT NULL AND kind IS NOT NULL")
    suspend fun finishedStepIns(since: Long): List<DecisionLog>

    @Query("DELETE FROM check_ins")
    suspend fun deleteCheckIns()

    @Query("DELETE FROM answers")
    suspend fun deleteAnswers()

    @Query("DELETE FROM sessions")
    suspend fun deleteSessions()

    @Query("DELETE FROM decisions")
    suspend fun deleteDecisions()

    @Transaction
    suspend fun deleteHistory() {
        deleteCheckIns()
        deleteAnswers()
        deleteSessions()
        deleteDecisions()
    }
}

@Database(
    entities = [Question::class, CheckIn::class, Answer::class, Session::class, DecisionLog::class],
    version = 1,
)
abstract class BonkDb : RoomDatabase() {
    abstract fun dao(): BonkDao

    companion object {
        fun open(context: Context): BonkDb = Room.databaseBuilder(context, BonkDb::class.java, "bonk.db").build()
    }
}
