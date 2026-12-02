package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class DailyProgress(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val dateKey: String = "",
    val year: Int = 0,
    val month: Int = 0,
    val dayOfMonth: Int = 0,
    val focusSessions: Int = 0,
    val completedCycles: Int = 0,
    val focusMinutes: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CalendarDateParts(
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
) {
    val dateKey: String
        get() = String.format(Locale.US, "%04d-%02d-%02d", year, month, dayOfMonth)
}

object DateKeyUtils {
    fun today(): CalendarDateParts {
        val cal = Calendar.getInstance()
        return CalendarDateParts(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun fromCalendar(cal: Calendar): CalendarDateParts {
        return CalendarDateParts(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )
    }
}

class DailyProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeAllProgress(userId: String): Flow<List<DailyProgress>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/dailyProgress"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("dailyProgress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordFocusSession(
        minutesFocused: Int,
        completedCycle: Boolean = false,
        dateParts: CalendarDateParts = DateKeyUtils.today(),
    ): Result<Unit> = recordDelta(
        sessionsDelta = 1,
        cyclesDelta = if (completedCycle) 1 else 0,
        minutesDelta = minutesFocused.coerceIn(1, 180),
        dateParts = dateParts,
    )

    suspend fun recordCompletedCycle(
        dateParts: CalendarDateParts = DateKeyUtils.today(),
    ): Result<Unit> = recordDelta(
        sessionsDelta = 0,
        cyclesDelta = 1,
        minutesDelta = 0,
        dateParts = dateParts,
    )

    private suspend fun recordDelta(
        sessionsDelta: Int,
        cyclesDelta: Int,
        minutesDelta: Int,
        dateParts: CalendarDateParts,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/dailyProgress/${dateParts.dateKey}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("dailyProgress")
                .document(dateParts.dateKey)
            docPath = docRef.path

            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (!snapshot.exists()) {
                    val createPayload = mapOf(
                        "dateKey" to dateParts.dateKey,
                        "year" to dateParts.year.coerceIn(2020, 2100),
                        "month" to dateParts.month.coerceIn(1, 12),
                        "dayOfMonth" to dateParts.dayOfMonth.coerceIn(1, 31),
                        "focusSessions" to sessionsDelta.coerceIn(0, 200),
                        "completedCycles" to cyclesDelta.coerceIn(0, 100),
                        "focusMinutes" to minutesDelta.coerceIn(0, 1440),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    transaction.set(docRef, createPayload)
                } else {
                    val existingSessions = (snapshot.getLong("focusSessions") ?: 0L).toInt()
                    val existingCycles = (snapshot.getLong("completedCycles") ?: 0L).toInt()
                    val existingMinutes = (snapshot.getLong("focusMinutes") ?: 0L).toInt()

                    val updatePayload = mapOf(
                        "focusSessions" to (existingSessions + sessionsDelta).coerceIn(0, 200),
                        "completedCycles" to (existingCycles + cyclesDelta).coerceIn(0, 100),
                        "focusMinutes" to (existingMinutes + minutesDelta).coerceIn(0, 1440),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    transaction.update(docRef, updatePayload)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDayProgress(
        dateKey: String = DateKeyUtils.today().dateKey,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/dailyProgress/$dateKey"
        return try {
            val uid = requireUserId()
            require(dateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) {
                "Invalid dateKey format"
            }
            val docRef = db.collection("users")
                .document(uid)
                .collection("dailyProgress")
                .document(dateKey)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
