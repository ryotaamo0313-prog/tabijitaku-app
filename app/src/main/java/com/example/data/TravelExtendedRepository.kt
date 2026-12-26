package com.example.data

import com.example.ai.AiGuideSuggestion
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Modular Firestore repository for Budget Expenses, Bookings/Tickets, and Local Guide Items.
 */
class TravelExtendedRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Googleアカウントでサインインしてください。")
        if (expectedUid != null) {
            check(uid == expectedUid) { "アカウントが切り替わりました。再度お試しください。" }
        }
        return uid
    }

    private fun expensesCollection(tripId: String) =
        db.collection("trips").document(tripId).collection("expenses")

    private fun bookingsCollection(tripId: String) =
        db.collection("trips").document(tripId).collection("bookings")

    private fun guideCollection(tripId: String) =
        db.collection("trips").document(tripId).collection("guideItems")

    private fun logStreamErrorIfActive(error: Throwable, uid: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
    }

    // --- Budget & Expenses ---

    fun observeExpenses(userId: String, tripId: String): Flow<List<ExpenseItem>> = flow {
        val uid = requireUserId(userId)
        val path = "trips/$tripId/expenses"
        emitAll(
            expensesCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ExpenseItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<ExpenseItem> { it.date }.thenByDescending { it.amountJpy })
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun addExpense(
        userId: String,
        tripId: String,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        currencyCode: String,
        amountJpy: Long,
        paidBy: String,
        splitCount: Int,
        date: String,
        memo: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedPaidBy = paidBy.trim()
        val trimmedMemo = memo.trim()
        val cleanCurrency = TravelCurrencyUtils.optionFor(currencyCode).code
        var docPath = "trips/$tripId/expenses"
        return try {
            requireUserId(userId)
            require(trimmedTitle.length in 1..80) { "項目名は1〜80文字で入力してください。" }
            require(amount > 0.0 && amount <= 100_000_000.0) { "金額は0より大きい値を入力してください。" }
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }
            require(trimmedPaidBy.length <= 40) { "支払者名は40文字以内で入力してください。" }
            require(trimmedMemo.length <= 200) { "メモは200文字以内で入力してください。" }

            val ref = expensesCollection(tripId).document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "title" to trimmedTitle,
                "category" to category.name,
                "amount" to amount,
                "currencyCode" to cleanCurrency,
                "amountJpy" to amountJpy.coerceIn(0L, 100_000_000L),
                "splitCount" to splitCount.coerceIn(1, 20),
                "date" to date,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedPaidBy.isNotEmpty()) payload["paidBy"] = trimmedPaidBy
            if (trimmedMemo.isNotEmpty()) payload["memo"] = trimmedMemo
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        userId: String,
        tripId: String,
        expenseId: String,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        currencyCode: String,
        amountJpy: Long,
        paidBy: String,
        splitCount: Int,
        date: String,
        memo: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedPaidBy = paidBy.trim()
        val trimmedMemo = memo.trim()
        val cleanCurrency = TravelCurrencyUtils.optionFor(currencyCode).code
        val docPath = "trips/$tripId/expenses/$expenseId"
        return try {
            requireUserId(userId)
            require(trimmedTitle.length in 1..80) { "項目名は1〜80文字で入力してください。" }
            require(amount > 0.0 && amount <= 100_000_000.0) { "金額は0より大きい値を入力してください。" }
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }
            expensesCollection(tripId).document(expenseId).update(
                mapOf(
                    "title" to trimmedTitle,
                    "category" to category.name,
                    "amount" to amount,
                    "currencyCode" to cleanCurrency,
                    "amountJpy" to amountJpy.coerceIn(0L, 100_000_000L),
                    "paidBy" to trimmedPaidBy,
                    "splitCount" to splitCount.coerceIn(1, 20),
                    "date" to date,
                    "memo" to trimmedMemo,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, tripId: String, expenseId: String): Result<Unit> {
        val docPath = "trips/$tripId/expenses/$expenseId"
        return try {
            requireUserId(userId)
            expensesCollection(tripId).document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Bookings & Ticket Confirmations ---

    fun observeBookings(userId: String, tripId: String): Flow<List<BookingItem>> = flow {
        val uid = requireUserId(userId)
        val path = "trips/$tripId/bookings"
        emitAll(
            bookingsCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BookingItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<BookingItem> { it.date }.thenBy { it.time }.thenBy { it.title })
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun addBooking(
        userId: String,
        tripId: String,
        type: BookingType,
        title: String,
        provider: String,
        confirmationCode: String,
        date: String,
        time: String,
        endDate: String,
        location: String,
        seatOrRoom: String,
        memo: String,
        localImagePath: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val cleanTime = time.trim().takeIf { TravelDateUtils.isValidTime(it) }.orEmpty()
        val cleanEndDate = endDate.trim().takeIf { TravelDateUtils.isValidDate(it) && it >= date }.orEmpty()
        var docPath = "trips/$tripId/bookings"
        return try {
            requireUserId(userId)
            require(trimmedTitle.length in 1..80) { "予約タイトルは1〜80文字で入力してください。" }
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }

            val ref = bookingsCollection(tripId).document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "type" to type.name,
                "title" to trimmedTitle,
                "date" to date,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (provider.trim().isNotEmpty()) payload["provider"] = provider.trim().take(80)
            if (confirmationCode.trim().isNotEmpty()) payload["confirmationCode"] = confirmationCode.trim().take(60)
            if (cleanTime.isNotEmpty()) payload["time"] = cleanTime
            if (cleanEndDate.isNotEmpty()) payload["endDate"] = cleanEndDate
            if (location.trim().isNotEmpty()) payload["location"] = location.trim().take(120)
            if (seatOrRoom.trim().isNotEmpty()) payload["seatOrRoom"] = seatOrRoom.trim().take(60)
            if (memo.trim().isNotEmpty()) payload["memo"] = memo.trim().take(300)
            if (localImagePath.trim().isNotEmpty()) payload["localImagePath"] = localImagePath.trim().take(160)

            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBooking(
        userId: String,
        tripId: String,
        bookingId: String,
        type: BookingType,
        title: String,
        provider: String,
        confirmationCode: String,
        date: String,
        time: String,
        endDate: String,
        location: String,
        seatOrRoom: String,
        memo: String,
        localImagePath: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val cleanTime = time.trim().takeIf { TravelDateUtils.isValidTime(it) }.orEmpty()
        val cleanEndDate = endDate.trim().takeIf { TravelDateUtils.isValidDate(it) && it >= date }.orEmpty()
        val docPath = "trips/$tripId/bookings/$bookingId"
        return try {
            requireUserId(userId)
            require(trimmedTitle.length in 1..80) { "予約タイトルは1〜80文字で入力してください。" }
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }

            bookingsCollection(tripId).document(bookingId).update(
                mapOf(
                    "type" to type.name,
                    "title" to trimmedTitle,
                    "provider" to provider.trim().take(80),
                    "confirmationCode" to confirmationCode.trim().take(60),
                    "date" to date,
                    "time" to cleanTime,
                    "endDate" to cleanEndDate,
                    "location" to location.trim().take(120),
                    "seatOrRoom" to seatOrRoom.trim().take(60),
                    "memo" to memo.trim().take(300),
                    "localImagePath" to localImagePath.trim().take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBooking(userId: String, tripId: String, bookingId: String): Result<Unit> {
        val docPath = "trips/$tripId/bookings/$bookingId"
        return try {
            requireUserId(userId)
            bookingsCollection(tripId).document(bookingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Local Travel Guide Items ---

    fun observeGuideItems(userId: String, tripId: String): Flow<List<GuideItem>> = flow {
        val uid = requireUserId(userId)
        val path = "trips/$tripId/guideItems"
        emitAll(
            guideCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GuideItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<GuideItem> { it.resolvedKind.ordinal }.thenBy { it.title })
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun addGuideItem(
        userId: String,
        tripId: String,
        kind: GuideItemKind,
        title: String,
        content: String,
        pronunciation: String,
        phoneNumber: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        var docPath = "trips/$tripId/guideItems"
        return try {
            requireUserId(userId)
            require(trimmedTitle.length in 1..80) { "見出しは1〜80文字で入力してください。" }
            require(trimmedContent.length in 1..400) { "内容は1〜400文字で入力してください。" }

            val ref = guideCollection(tripId).document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "kind" to kind.name,
                "title" to trimmedTitle,
                "content" to trimmedContent,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (pronunciation.trim().isNotEmpty()) payload["pronunciation"] = pronunciation.trim().take(160)
            if (phoneNumber.trim().isNotEmpty()) payload["phoneNumber"] = phoneNumber.trim().take(40)
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGuideItemsBatch(
        userId: String,
        tripId: String,
        items: List<AiGuideSuggestion>
    ): Result<Int> {
        val docPath = "trips/$tripId/guideItems"
        return try {
            requireUserId(userId)
            if (items.isEmpty()) return Result.success(0)
            val batch = db.batch()
            items.forEach { item ->
                val ref = guideCollection(tripId).document()
                val map = mutableMapOf<String, Any>(
                    "tripId" to tripId,
                    "kind" to item.kind.name,
                    "title" to item.title.trim().take(80),
                    "content" to item.content.trim().take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (item.pronunciation.isNotBlank()) map["pronunciation"] = item.pronunciation.trim().take(160)
                if (item.phoneNumber.isNotBlank()) map["phoneNumber"] = item.phoneNumber.trim().take(40)
                batch.set(ref, map)
            }
            batch.commit().await()
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addStarterCarryOnRules(
        userId: String,
        tripId: String,
        existingTitles: Set<String>
    ): Result<Int> {
        val starters = listOf(
            AiGuideSuggestion(
                kind = GuideItemKind.RULE,
                title = "国際線の液体物持ち込みルール",
                content = "100ml（g）以下の容器に入れ、容量1リットル以下のジッパー付き透明プラスチック袋1枚にまとめる必要があります。",
                pronunciation = "",
                phoneNumber = ""
            ),
            AiGuideSuggestion(
                kind = GuideItemKind.RULE,
                title = "モバイルバッテリー・リチウム電池",
                content = "預け入れ手荷物には入れられません。必ず機内持ち込み手荷物に入れてください（160Wh超は不可）。",
                pronunciation = "",
                phoneNumber = ""
            ),
            AiGuideSuggestion(
                kind = GuideItemKind.EMERGENCY,
                title = "外務省 領事サービスセンター（海外緊急相談）",
                content = "パスポート紛失やトラブル時の相談窓口。渡航先の日本国大使館・領事館の番号も控えておくと安心です。",
                pronunciation = "",
                phoneNumber = "+81-3-3580-3311"
            )
        ).filter { it.title !in existingTitles }
        return addGuideItemsBatch(userId, tripId, starters)
    }

    suspend fun deleteGuideItem(userId: String, tripId: String, itemId: String): Result<Unit> {
        val docPath = "trips/$tripId/guideItems/$itemId"
        return try {
            requireUserId(userId)
            guideCollection(tripId).document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- California 3-Park Plans ---

    private fun parkPlansCollection(tripId: String) =
        db.collection("trips").document(tripId).collection("parkPlans")

    fun observeParkPlans(userId: String, tripId: String): Flow<List<ParkPlanItem>> = flow {
        val uid = requireUserId(userId)
        val path = "trips/$tripId/parkPlans"
        emitAll(
            parkPlansCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ParkPlanItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun setParkPlanStatus(
        userId: String,
        tripId: String,
        parkId: CaliforniaParkId,
        spotId: String,
        status: ParkPlanStatus,
        memo: String = ""
    ): Result<Unit> {
        val docPath = "trips/$tripId/parkPlans/$spotId"
        return try {
            requireUserId(userId)
            val ref = parkPlansCollection(tripId).document(spotId)
            if (status == ParkPlanStatus.NONE) {
                ref.delete().await()
                return Result.success(Unit)
            }
            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (memo.isNotBlank()) {
                    updates["memo"] = memo.trim().take(200)
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "tripId" to tripId,
                    "parkId" to parkId.name,
                    "spotId" to spotId,
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (memo.isNotBlank()) {
                    payload["memo"] = memo.trim().take(200)
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCaliforniaStarterBundle(
        userId: String,
        tripId: String,
        existingPackingNames: Set<String>,
        existingTaskTitles: Set<String>
    ): Result<Pair<Int, Int>> {
        val docPath = "trips/$tripId"
        return try {
            requireUserId(userId)
            val newPacking = CaliforniaParksCatalog.californiaStarterPackingItems
                .filter { (name, _, _) -> name !in existingPackingNames }
            val newTasks = CaliforniaParksCatalog.californiaStarterPrepTasks
                .filter { (title, _) -> title !in existingTaskTitles }
            if (newPacking.isEmpty() && newTasks.isEmpty()) {
                return Result.success(0 to 0)
            }
            val batch = db.batch()
            val packingCol = db.collection("trips").document(tripId).collection("packingItems")
            newPacking.forEach { (name, category, note) ->
                val ref = packingCol.document()
                batch.set(
                    ref,
                    mapOf(
                        "tripId" to tripId,
                        "name" to name.take(80),
                        "category" to category.name,
                        "quantity" to 1,
                        "packed" to false,
                        "essential" to true,
                        "note" to note.take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val taskCol = db.collection("trips").document(tripId).collection("prepTasks")
            newTasks.forEach { (title, timing) ->
                val ref = taskCol.document()
                batch.set(
                    ref,
                    mapOf(
                        "tripId" to tripId,
                        "title" to title.take(100),
                        "timing" to timing.name,
                        "completed" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(newPacking.size to newTasks.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Travel Journal Entries ---

    private fun journalCollection(tripId: String) =
        db.collection("trips").document(tripId).collection("journalEntries")

    fun observeJournalEntries(userId: String, tripId: String): Flow<List<JournalEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "trips/$tripId/journalEntries"
        emitAll(
            journalCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(JournalEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<JournalEntry> { it.date }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun addJournalEntry(
        userId: String,
        tripId: String,
        date: String,
        title: String,
        location: String,
        rating: Int,
        mood: JournalMood,
        content: String,
        localImagePath: String,
        authorName: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedLocation = location.trim()
        val trimmedContent = content.trim()
        val trimmedImage = localImagePath.trim()
        val trimmedAuthor = authorName.trim()
        var docPath = "trips/$tripId/journalEntries"
        return try {
            requireUserId(userId)
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }
            require(trimmedTitle.length in 1..80) { "タイトルは1〜80文字で入力してください。" }
            require(trimmedLocation.length <= 120) { "場所は120文字以内で入力してください。" }
            require(trimmedContent.length <= 600) { "思い出メモは600文字以内で入力してください。" }

            val ref = journalCollection(tripId).document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "date" to date,
                "title" to trimmedTitle,
                "rating" to rating.coerceIn(1, 5),
                "mood" to mood.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedLocation.isNotEmpty()) payload["location"] = trimmedLocation
            if (trimmedContent.isNotEmpty()) payload["content"] = trimmedContent
            if (trimmedImage.isNotEmpty()) payload["localImagePath"] = trimmedImage.take(160)
            if (trimmedAuthor.isNotEmpty()) payload["authorName"] = trimmedAuthor.take(40)

            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateJournalEntry(
        userId: String,
        tripId: String,
        entryId: String,
        date: String,
        title: String,
        location: String,
        rating: Int,
        mood: JournalMood,
        content: String,
        localImagePath: String,
        authorName: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val docPath = "trips/$tripId/journalEntries/$entryId"
        return try {
            requireUserId(userId)
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }
            require(trimmedTitle.length in 1..80) { "タイトルは1〜80文字で入力してください。" }

            journalCollection(tripId).document(entryId).update(
                mapOf(
                    "date" to date,
                    "title" to trimmedTitle,
                    "location" to location.trim().take(120),
                    "rating" to rating.coerceIn(1, 5),
                    "mood" to mood.name,
                    "content" to content.trim().take(600),
                    "localImagePath" to localImagePath.trim().take(160),
                    "authorName" to authorName.trim().take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteJournalEntry(userId: String, tripId: String, entryId: String): Result<Unit> {
        val docPath = "trips/$tripId/journalEntries/$entryId"
        return try {
            requireUserId(userId)
            journalCollection(tripId).document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Member Real-Time Presence ---

    private fun presenceCollection(tripId: String) =
        db.collection("trips").document(tripId).collection("memberPresence")

    fun observeMemberPresence(userId: String, tripId: String): Flow<List<MemberPresence>> = flow {
        val uid = requireUserId(userId)
        val path = "trips/$tripId/memberPresence"
        emitAll(
            presenceCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MemberPresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    emit(emptyList())
                }
        )
    }

    suspend fun upsertMemberPresence(
        userId: String,
        tripId: String,
        displayName: String,
        email: String,
        online: Boolean
    ): Result<Unit> {
        val docPath = "trips/$tripId/memberPresence/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = displayName.trim().take(40).ifBlank {
                auth.currentUser?.displayName?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
                    ?: auth.currentUser?.email?.substringBefore("@")?.take(40)
                    ?: "メンバー"
            }
            val safeEmail = email.trim().take(120).ifBlank {
                auth.currentUser?.email?.trim()?.take(120).orEmpty()
            }
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "uid" to uid,
                "displayName" to safeName,
                "platform" to PresencePlatform.ANDROID.name,
                "online" to online,
                "lastSeenAt" to FieldValue.serverTimestamp()
            )
            if (safeEmail.isNotEmpty()) {
                payload["email"] = safeEmail
            }
            presenceCollection(tripId).document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}

