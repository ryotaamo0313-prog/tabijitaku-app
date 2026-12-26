package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.ai.AiPackingSuggestion
import com.example.ai.AiScheduleSuggestion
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
import java.security.SecureRandom

class TravelRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Googleアカウントでサインインしてください。")
        if (expectedUid != null) {
            check(uid == expectedUid) { "アカウントが切り替わりました。再度お試しください。" }
        }
        return uid
    }

    private fun currentDisplayName(): String =
        auth.currentUser?.displayName?.trim()?.take(30)?.takeIf { it.isNotEmpty() }
            ?: auth.currentUser?.email?.substringBefore("@")?.take(30)
            ?: "メンバー"

    private fun tripsCollection() = db.collection("trips")
    private fun invitesCollection() = db.collection("tripInvites")
    private fun packingCollection(tripId: String) = tripsCollection().document(tripId).collection("packingItems")
    private fun scheduleCollection(tripId: String) = tripsCollection().document(tripId).collection("scheduleEvents")
    private fun prepTasksCollection(tripId: String) = tripsCollection().document(tripId).collection("prepTasks")

    /**
     * One-time silent migration for any trips created under the legacy `/users/{uid}/trips` path.
     */
    suspend fun migrateLegacyTripsIfNeeded(userId: String) {
        try {
            val uid = requireUserId(userId)
            val legacyTripsRef = db.collection("users").document(uid).collection("trips")
            val legacySnap = legacyTripsRef.get().await()
            if (legacySnap.isEmpty) return

            val displayName = currentDisplayName()
            for (legacyDoc in legacySnap.documents) {
                val tripId = legacyDoc.id
                val targetRef = tripsCollection().document(tripId)
                val tzId = TravelTimeZoneUtils.normalizeTimeZoneId(legacyDoc.getString("timeZoneId"))
                val inferredCurrency = TravelCurrencyUtils.inferCurrencyForTimeZone(tzId)

                val newTripPayload = mutableMapOf<String, Any>(
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "memberNames" to mapOf(uid to displayName),
                    "title" to (legacyDoc.getString("title")?.take(60)?.ifBlank { "旅行プラン" } ?: "旅行プラン"),
                    "destination" to (legacyDoc.getString("destination")?.take(60)?.ifBlank { "未設定" } ?: "未設定"),
                    "startDate" to (legacyDoc.getString("startDate") ?: TravelDateUtils.todayIso()),
                    "endDate" to (legacyDoc.getString("endDate") ?: TravelDateUtils.todayIso()),
                    "themeColor" to (legacyDoc.getString("themeColor") ?: TripThemeColor.TEAL.name),
                    "timeZoneId" to tzId,
                    "currencyCode" to inferredCurrency.code,
                    "exchangeRateToJpy" to inferredCurrency.defaultRateToJpy,
                    "budgetJpy" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                legacyDoc.getString("notes")?.takeIf { it.isNotBlank() }?.let {
                    newTripPayload["notes"] = it.take(500)
                }

                // Create shared trip document (skip if already migrated)
                val existingShared = runCatching { targetRef.get().await().exists() }.getOrDefault(false)
                if (!existingShared) {
                    targetRef.set(newTripPayload).await()
                }

                // Copy subcollections
                val legacySubNames = listOf("packingItems", "scheduleEvents", "prepTasks")
                val batch = db.batch()
                var opCount = 0
                for (sub in legacySubNames) {
                    val subDocs = legacyDoc.reference.collection(sub).get().await().documents
                    for (subDoc in subDocs) {
                        val raw = subDoc.data?.toMutableMap() ?: continue
                        raw["tripId"] = tripId
                        raw["createdAt"] = FieldValue.serverTimestamp()
                        raw["updatedAt"] = FieldValue.serverTimestamp()
                        batch.set(targetRef.collection(sub).document(subDoc.id), raw)
                        batch.delete(subDoc.reference)
                        opCount += 2
                    }
                }
                batch.delete(legacyDoc.reference)
                opCount += 1
                if (opCount > 0) {
                    batch.commit().await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("TravelRepository", "Legacy migration skipped or partially failed", e)
        }
    }

    // --- Real-time Observation Flows ---

    fun observeTrips(userId: String): Flow<List<Trip>> = flow {
        val uid = requireUserId(userId)
        val path = "trips(memberUids contains $uid)"
        emitAll(
            tripsCollection()
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.startDate }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observePackingItems(userId: String, tripId: String): Flow<List<PackingItem>> = flow {
        val uid = requireUserId(userId)
        require(tripId.isNotBlank()) { "Trip ID must not be blank" }
        val path = "trips/$tripId/packingItems"
        emitAll(
            packingCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PackingItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<PackingItem> { it.isFullyDone }
                                .thenBy { it.packed }
                                .thenBy { it.resolvedCategory.ordinal }
                                .thenByDescending { it.essential }
                                .thenBy { it.name }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observeScheduleEvents(userId: String, tripId: String): Flow<List<ScheduleEvent>> = flow {
        val uid = requireUserId(userId)
        require(tripId.isNotBlank()) { "Trip ID must not be blank" }
        val path = "trips/$tripId/scheduleEvents"
        emitAll(
            scheduleCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ScheduleEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ScheduleEvent> { it.date }
                                .thenBy { it.startTime }
                                .thenBy { it.endTime }
                                .thenBy { it.title }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observePrepTasks(userId: String, tripId: String): Flow<List<PrepTask>> = flow {
        val uid = requireUserId(userId)
        require(tripId.isNotBlank()) { "Trip ID must not be blank" }
        val path = "trips/$tripId/prepTasks"
        emitAll(
            prepTasksCollection(tripId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PrepTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<PrepTask> { it.resolvedTiming.ordinal }
                                .thenBy { it.completed }
                                .thenBy { it.title }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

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

    // --- Trip Mutations ---

    suspend fun createTrip(
        userId: String,
        title: String,
        destination: String,
        startDate: String,
        endDate: String,
        themeColor: TripThemeColor,
        timeZoneId: String,
        currencyCode: String,
        budgetJpy: Long,
        notes: String,
        includeStarterPacking: Boolean,
        includeStarterTasks: Boolean
    ): Result<String> {
        val trimmedTitle = title.trim()
        val trimmedDestination = destination.trim()
        val trimmedNotes = notes.trim()
        val normalizedTz = TravelTimeZoneUtils.normalizeTimeZoneId(timeZoneId)
        val currencyOpt = TravelCurrencyUtils.optionFor(currencyCode)
        var docPath = "trips"
        return try {
            val uid = requireUserId(userId)
            require(trimmedTitle.length in 1..60) { "旅行タイトルは1〜60文字で入力してください。" }
            require(trimmedDestination.length in 1..60) { "目的地は1〜60文字で入力してください。" }
            require(TravelDateUtils.isValidDate(startDate) && TravelDateUtils.isValidDate(endDate)) {
                "日付の形式が正しくありません。"
            }
            require(startDate <= endDate) { "終了日は開始日以降に設定してください。" }
            require(TravelTimeZoneUtils.isValidTimeZoneId(normalizedTz)) { "タイムゾーンが正しくありません。" }
            require(trimmedNotes.length <= 500) { "メモは500文字以内で入力してください。" }

            val tripRef = tripsCollection().document()
            docPath = tripRef.path

            val payload = mutableMapOf<String, Any>(
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to currentDisplayName()),
                "title" to trimmedTitle,
                "destination" to trimmedDestination,
                "startDate" to startDate,
                "endDate" to endDate,
                "themeColor" to themeColor.name,
                "timeZoneId" to normalizedTz,
                "currencyCode" to currencyOpt.code,
                "exchangeRateToJpy" to currencyOpt.defaultRateToJpy,
                "budgetJpy" to budgetJpy.coerceIn(0L, 100_000_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedNotes.isNotEmpty()) {
                payload["notes"] = trimmedNotes
            }

            tripRef.set(payload).await()

            val tripId = tripRef.id
            if (includeStarterPacking || includeStarterTasks) {
                val batch = db.batch()
                if (includeStarterPacking) {
                    val starterPack = TravelPresets.packingPacks.first()
                    starterPack.items.forEach { preset ->
                        val itemRef = packingCollection(tripId).document()
                        val itemMap = mutableMapOf<String, Any>(
                            "tripId" to tripId,
                            "name" to preset.name,
                            "category" to preset.category.name,
                            "quantity" to preset.quantity.coerceIn(1, 99),
                            "packed" to false,
                            "essential" to preset.essential,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (preset.note.isNotBlank()) {
                            itemMap["note"] = preset.note.take(200)
                        }
                        batch.set(itemRef, itemMap)
                    }
                }
                if (includeStarterTasks) {
                    TravelPresets.starterPrepTasks.forEach { preset ->
                        val taskRef = prepTasksCollection(tripId).document()
                        val taskMap = mutableMapOf<String, Any>(
                            "tripId" to tripId,
                            "title" to preset.title,
                            "timing" to preset.timing.name,
                            "completed" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (preset.note.isNotBlank()) {
                            taskMap["note"] = preset.note.take(200)
                        }
                        batch.set(taskRef, taskMap)
                    }
                }
                batch.commit().await()
            }

            Result.success(tripId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTrip(
        userId: String,
        tripId: String,
        title: String,
        destination: String,
        startDate: String,
        endDate: String,
        themeColor: TripThemeColor,
        timeZoneId: String,
        currencyCode: String,
        budgetJpy: Long,
        notes: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedDestination = destination.trim()
        val trimmedNotes = notes.trim()
        val normalizedTz = TravelTimeZoneUtils.normalizeTimeZoneId(timeZoneId)
        val currencyOpt = TravelCurrencyUtils.optionFor(currencyCode)
        val docPath = "trips/$tripId"
        return try {
            requireUserId(userId)
            require(tripId.isNotBlank()) { "Trip ID is blank" }
            require(trimmedTitle.length in 1..60) { "旅行タイトルは1〜60文字で入力してください。" }
            require(trimmedDestination.length in 1..60) { "目的地は1〜60文字で入力してください。" }
            require(TravelDateUtils.isValidDate(startDate) && TravelDateUtils.isValidDate(endDate)) {
                "日付の形式が正しくありません。"
            }
            require(startDate <= endDate) { "終了日は開始日以降に設定してください。" }
            require(TravelTimeZoneUtils.isValidTimeZoneId(normalizedTz)) { "タイムゾーンが正しくありません。" }
            require(trimmedNotes.length <= 500) { "メモは500文字以内で入力してください。" }

            tripsCollection().document(tripId).update(
                mapOf(
                    "title" to trimmedTitle,
                    "destination" to trimmedDestination,
                    "startDate" to startDate,
                    "endDate" to endDate,
                    "themeColor" to themeColor.name,
                    "timeZoneId" to normalizedTz,
                    "currencyCode" to currencyOpt.code,
                    "budgetJpy" to budgetJpy.coerceIn(0L, 100_000_000L),
                    "notes" to trimmedNotes,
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

    suspend fun updateTripTimeZone(userId: String, tripId: String, timeZoneId: String): Result<Unit> {
        val normalizedTz = TravelTimeZoneUtils.normalizeTimeZoneId(timeZoneId)
        val docPath = "trips/$tripId"
        return try {
            requireUserId(userId)
            require(TravelTimeZoneUtils.isValidTimeZoneId(normalizedTz)) { "タイムゾーンが正しくありません。" }
            tripsCollection().document(tripId).update(
                mapOf(
                    "timeZoneId" to normalizedTz,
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

    suspend fun updateTripBudgetSettings(
        userId: String,
        tripId: String,
        currencyCode: String,
        exchangeRateToJpy: Double,
        budgetJpy: Long
    ): Result<Unit> {
        val currencyOpt = TravelCurrencyUtils.optionFor(currencyCode)
        val safeRate = if (currencyOpt.code == "JPY") 1.0 else exchangeRateToJpy.coerceIn(0.0001, 1_000_000.0)
        val docPath = "trips/$tripId"
        return try {
            requireUserId(userId)
            tripsCollection().document(tripId).update(
                mapOf(
                    "currencyCode" to currencyOpt.code,
                    "exchangeRateToJpy" to safeRate,
                    "budgetJpy" to budgetJpy.coerceIn(0L, 100_000_000L),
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

    suspend fun updateTripNotes(userId: String, tripId: String, notes: String): Result<Unit> {
        val trimmedNotes = notes.trim()
        val docPath = "trips/$tripId"
        return try {
            requireUserId(userId)
            require(trimmedNotes.length <= 500) { "メモは500文字以内で入力してください。" }
            tripsCollection().document(tripId).update(
                mapOf(
                    "notes" to trimmedNotes,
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

    // --- Real-Time Companion Sharing ---

    suspend fun generateOrRefreshInviteCode(userId: String, trip: Trip): Result<String> {
        var docPath = "trips/${trip.id}"
        return try {
            val uid = requireUserId(userId)
            require(trip.ownerUid == uid) { "招待コードの発行は旅行プランの作成者のみ行えます。" }

            val newCode = randomInviteCode()
            val oldCode = trip.inviteCode

            docPath = "tripInvites/$newCode"
            invitesCollection().document(newCode).set(
                mapOf(
                    "tripId" to trip.id,
                    "ownerUid" to uid,
                    "tripTitle" to trip.title.take(60),
                    "destination" to trip.destination.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            docPath = "trips/${trip.id}"
            tripsCollection().document(trip.id).update(
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (oldCode.isNotBlank() && oldCode != newCode) {
                runCatching { invitesCollection().document(oldCode).delete().await() }
            }

            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinTripByInviteCode(userId: String, rawCode: String): Result<Pair<String, String>> {
        val code = rawCode.trim().uppercase().replace("-", "").replace(" ", "")
        var docPath = "tripInvites/$code"
        return try {
            val uid = requireUserId(userId)
            require(code.length in 6..10 && code.all { it in 'A'..'Z' || it in '0'..'9' }) {
                "招待コードは6〜10文字の英数字で入力してください。"
            }

            val inviteSnap = invitesCollection().document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("招待コードが見つかりませんでした。コードをもう一度ご確認ください。"))
            }
            val tripId = inviteSnap.getString("tripId").orEmpty()
            val tripTitle = inviteSnap.getString("tripTitle").orEmpty().ifBlank { "共有旅行プラン" }
            if (tripId.isBlank()) {
                return Result.failure(IllegalStateException("招待コードのデータが正しくありません。"))
            }

            docPath = "trips/$tripId"
            // Check if already a member first (readable if member)
            val alreadyMember = runCatching {
                val snap = tripsCollection().document(tripId).get().await()
                val members = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                uid in members
            }.getOrDefault(false)

            if (!alreadyMember) {
                tripsCollection().document(tripId).update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "memberNames.$uid" to currentDisplayName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(tripId to tripTitle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveSharedTrip(userId: String, trip: Trip): Result<Unit> {
        val docPath = "trips/${trip.id}"
        return try {
            val uid = requireUserId(userId)
            require(trip.ownerUid != uid) { "作成者は退出できません。旅行を削除してください。" }
            val updatedMembers = trip.memberUids.filter { it != uid }
            val updatedNames = trip.memberNames.filterKeys { it != uid }
            tripsCollection().document(trip.id).update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "memberNames" to updatedNames,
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

    suspend fun deleteTrip(userId: String, trip: Trip): Result<Unit> {
        val docPath = "trips/${trip.id}"
        return try {
            val uid = requireUserId(userId)
            require(trip.ownerUid == uid) { "旅行の削除は作成者のみ行えます。" }

            val subCollections = listOf(
                "packingItems",
                "scheduleEvents",
                "prepTasks",
                "expenses",
                "bookings",
                "guideItems"
            )
            val tripRef = tripsCollection().document(trip.id)
            val allRefs = subCollections.flatMap { sub ->
                tripRef.collection(sub).get().await().documents.map { it.reference }
            }
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            if (trip.inviteCode.isNotBlank()) {
                runCatching { invitesCollection().document(trip.inviteCode).delete().await() }
            }

            tripRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Packing Item Mutations ---

    suspend fun addPackingItem(
        userId: String,
        tripId: String,
        name: String,
        category: PackingCategory,
        quantity: Int,
        essential: Boolean,
        assigneeName: String,
        note: String
    ): Result<Unit> {
        val trimmedName = name.trim()
        val trimmedAssignee = assigneeName.trim()
        val trimmedNote = note.trim()
        var docPath = "trips/$tripId/packingItems"
        return try {
            requireUserId(userId)
            require(trimmedName.length in 1..80) { "持ち物名は1〜80文字で入力してください。" }
            require(quantity in 1..99) { "数量は1〜99の範囲で指定してください。" }
            require(trimmedAssignee.length <= 40) { "担当者名は40文字以内で入力してください。" }
            require(trimmedNote.length <= 200) { "メモは200文字以内で入力してください。" }

            val docRef = packingCollection(tripId).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "name" to trimmedName,
                "category" to category.name,
                "quantity" to quantity,
                "packed" to false,
                "essential" to essential,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedAssignee.isNotEmpty()) payload["assigneeName"] = trimmedAssignee
            if (trimmedNote.isNotEmpty()) payload["note"] = trimmedNote
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addPackingPresetPack(
        userId: String,
        tripId: String,
        pack: PackingPresetPack,
        existingNames: Set<String>
    ): Result<Int> {
        val docPath = "trips/$tripId/packingItems"
        return try {
            requireUserId(userId)
            val itemsToAdd = pack.items.filter { it.name !in existingNames }
            if (itemsToAdd.isEmpty()) return Result.success(0)

            val batch = db.batch()
            itemsToAdd.forEach { preset ->
                val ref = packingCollection(tripId).document()
                val map = mutableMapOf<String, Any>(
                    "tripId" to tripId,
                    "name" to preset.name.take(80),
                    "category" to preset.category.name,
                    "quantity" to preset.quantity.coerceIn(1, 99),
                    "packed" to false,
                    "essential" to preset.essential,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (preset.note.isNotBlank()) map["note"] = preset.note.take(200)
                batch.set(ref, map)
            }
            batch.commit().await()
            Result.success(itemsToAdd.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addAiPackingSuggestions(
        userId: String,
        tripId: String,
        suggestions: List<AiPackingSuggestion>
    ): Result<Int> {
        val docPath = "trips/$tripId/packingItems"
        return try {
            requireUserId(userId)
            if (suggestions.isEmpty()) return Result.success(0)
            val batch = db.batch()
            suggestions.forEach { item ->
                val ref = packingCollection(tripId).document()
                val map = mutableMapOf<String, Any>(
                    "tripId" to tripId,
                    "name" to item.name.trim().take(80),
                    "category" to item.category.name,
                    "quantity" to item.quantity.coerceIn(1, 99),
                    "packed" to false,
                    "essential" to item.essential,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (item.note.isNotBlank()) map["note"] = item.note.trim().take(200)
                batch.set(ref, map)
            }
            batch.commit().await()
            Result.success(suggestions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePackingPrepared(userId: String, tripId: String, itemId: String, prepared: Boolean): Result<Unit> {
        val docPath = "trips/$tripId/packingItems/$itemId"
        return try {
            requireUserId(userId)
            packingCollection(tripId).document(itemId).update(
                mapOf("prepared" to prepared, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePackingItem(
        userId: String,
        tripId: String,
        itemId: String,
        packed: Boolean,
        alsoMarkPrepared: Boolean = false
    ): Result<Unit> {
        val docPath = "trips/$tripId/packingItems/$itemId"
        return try {
            requireUserId(userId)
            val updates = mutableMapOf<String, Any>(
                "packed" to packed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (alsoMarkPrepared) {
                updates["prepared"] = true
            }
            packingCollection(tripId).document(itemId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePackingQuantity(userId: String, tripId: String, itemId: String, quantity: Int): Result<Unit> {
        val docPath = "trips/$tripId/packingItems/$itemId"
        return try {
            requireUserId(userId)
            packingCollection(tripId).document(itemId).update(
                mapOf("quantity" to quantity.coerceIn(1, 99), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePackingItem(
        userId: String,
        tripId: String,
        itemId: String,
        name: String,
        category: PackingCategory,
        quantity: Int,
        essential: Boolean,
        assigneeName: String,
        note: String
    ): Result<Unit> {
        val trimmedName = name.trim()
        val trimmedAssignee = assigneeName.trim()
        val trimmedNote = note.trim()
        val docPath = "trips/$tripId/packingItems/$itemId"
        return try {
            requireUserId(userId)
            require(trimmedName.length in 1..80) { "持ち物名は1〜80文字で入力してください。" }
            require(quantity in 1..99) { "数量は1〜99の範囲で指定してください。" }
            require(trimmedAssignee.length <= 40) { "担当者名は40文字以内で入力してください。" }
            require(trimmedNote.length <= 200) { "メモは200文字以内で入力してください。" }
            packingCollection(tripId).document(itemId).update(
                mapOf(
                    "name" to trimmedName,
                    "category" to category.name,
                    "quantity" to quantity,
                    "essential" to essential,
                    "assigneeName" to trimmedAssignee,
                    "note" to trimmedNote,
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

    suspend fun deletePackingItem(userId: String, tripId: String, itemId: String): Result<Unit> {
        val docPath = "trips/$tripId/packingItems/$itemId"
        return try {
            requireUserId(userId)
            packingCollection(tripId).document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Schedule Timeline Event Mutations ---

    suspend fun addScheduleEvent(
        userId: String,
        tripId: String,
        date: String,
        startTime: String,
        endTime: String?,
        timeZoneMode: ScheduleTimeZoneMode,
        title: String,
        location: String,
        category: ScheduleCategory,
        memo: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedLocation = location.trim()
        val trimmedMemo = memo.trim()
        val cleanEndTime = endTime?.trim()?.takeIf { it.isNotEmpty() }
        var docPath = "trips/$tripId/scheduleEvents"
        return try {
            requireUserId(userId)
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }
            require(TravelDateUtils.isValidTime(startTime)) { "開始時刻の形式が正しくありません。" }
            if (cleanEndTime != null) {
                require(TravelDateUtils.isValidTime(cleanEndTime)) { "終了時刻の形式が正しくありません。" }
                require(cleanEndTime >= startTime) { "終了時刻は開始時刻以降にしてください。" }
            }
            require(trimmedTitle.length in 1..80) { "予定タイトルは1〜80文字で入力してください。" }
            require(trimmedLocation.length <= 120) { "場所は120文字以内で入力してください。" }
            require(trimmedMemo.length <= 300) { "メモは300文字以内で入力してください。" }

            val docRef = scheduleCollection(tripId).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "date" to date,
                "startTime" to startTime,
                "timeZoneMode" to timeZoneMode.name,
                "title" to trimmedTitle,
                "category" to category.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanEndTime != null) payload["endTime"] = cleanEndTime
            if (trimmedLocation.isNotEmpty()) payload["location"] = trimmedLocation
            if (trimmedMemo.isNotEmpty()) payload["memo"] = trimmedMemo

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addAiScheduleSuggestions(
        userId: String,
        tripId: String,
        suggestions: List<AiScheduleSuggestion>
    ): Result<Int> {
        val docPath = "trips/$tripId/scheduleEvents"
        return try {
            requireUserId(userId)
            if (suggestions.isEmpty()) return Result.success(0)
            val batch = db.batch()
            suggestions.forEach { ev ->
                val ref = scheduleCollection(tripId).document()
                val map = mutableMapOf<String, Any>(
                    "tripId" to tripId,
                    "date" to ev.date,
                    "startTime" to ev.startTime,
                    "timeZoneMode" to ScheduleTimeZoneMode.LOCAL.name,
                    "title" to ev.title.trim().take(80),
                    "category" to ev.category.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ev.endTime?.takeIf { TravelDateUtils.isValidTime(it) && it >= ev.startTime }?.let {
                    map["endTime"] = it
                }
                if (ev.location.isNotBlank()) map["location"] = ev.location.trim().take(120)
                if (ev.memo.isNotBlank()) map["memo"] = ev.memo.trim().take(300)
                batch.set(ref, map)
            }
            batch.commit().await()
            Result.success(suggestions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateScheduleEvent(
        userId: String,
        tripId: String,
        eventId: String,
        date: String,
        startTime: String,
        endTime: String?,
        timeZoneMode: ScheduleTimeZoneMode,
        title: String,
        location: String,
        category: ScheduleCategory,
        memo: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedLocation = location.trim()
        val trimmedMemo = memo.trim()
        val cleanEndTime = endTime?.trim()?.takeIf { it.isNotEmpty() }
        val docPath = "trips/$tripId/scheduleEvents/$eventId"
        return try {
            requireUserId(userId)
            require(TravelDateUtils.isValidDate(date)) { "日付の形式が正しくありません。" }
            require(TravelDateUtils.isValidTime(startTime)) { "開始時刻の形式が正しくありません。" }
            if (cleanEndTime != null) {
                require(TravelDateUtils.isValidTime(cleanEndTime)) { "終了時刻の形式が正しくありません。" }
                require(cleanEndTime >= startTime) { "終了時刻は開始時刻以降にしてください。" }
            }
            require(trimmedTitle.length in 1..80) { "予定タイトルは1〜80文字で入力してください。" }
            require(trimmedLocation.length <= 120) { "場所は120文字以内で入力してください。" }
            require(trimmedMemo.length <= 300) { "メモは300文字以内で入力してください。" }

            scheduleCollection(tripId).document(eventId).update(
                mapOf(
                    "date" to date,
                    "startTime" to startTime,
                    "endTime" to (cleanEndTime ?: FieldValue.delete()),
                    "timeZoneMode" to timeZoneMode.name,
                    "title" to trimmedTitle,
                    "location" to trimmedLocation,
                    "category" to category.name,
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

    suspend fun deleteScheduleEvent(userId: String, tripId: String, eventId: String): Result<Unit> {
        val docPath = "trips/$tripId/scheduleEvents/$eventId"
        return try {
            requireUserId(userId)
            scheduleCollection(tripId).document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Pre-Trip Preparation Task Mutations ---

    suspend fun addPrepTask(
        userId: String,
        tripId: String,
        title: String,
        timing: PrepTiming,
        assigneeName: String,
        note: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedAssignee = assigneeName.trim()
        val trimmedNote = note.trim()
        var docPath = "trips/$tripId/prepTasks"
        return try {
            requireUserId(userId)
            require(trimmedTitle.length in 1..100) { "タスク名は1〜100文字で入力してください。" }
            require(trimmedAssignee.length <= 40) { "担当者名は40文字以内で入力してください。" }
            require(trimmedNote.length <= 200) { "メモは200文字以内で入力してください。" }

            val docRef = prepTasksCollection(tripId).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "tripId" to tripId,
                "title" to trimmedTitle,
                "timing" to timing.name,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedAssignee.isNotEmpty()) payload["assigneeName"] = trimmedAssignee
            if (trimmedNote.isNotEmpty()) payload["note"] = trimmedNote
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addStarterPrepTasks(userId: String, tripId: String, existingTitles: Set<String>): Result<Int> {
        val docPath = "trips/$tripId/prepTasks"
        return try {
            requireUserId(userId)
            val toAdd = TravelPresets.starterPrepTasks.filter { it.title !in existingTitles }
            if (toAdd.isEmpty()) return Result.success(0)

            val batch = db.batch()
            toAdd.forEach { preset ->
                val ref = prepTasksCollection(tripId).document()
                val map = mutableMapOf<String, Any>(
                    "tripId" to tripId,
                    "title" to preset.title.take(100),
                    "timing" to preset.timing.name,
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (preset.note.isNotBlank()) map["note"] = preset.note.take(200)
                batch.set(ref, map)
            }
            batch.commit().await()
            Result.success(toAdd.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePrepTask(userId: String, tripId: String, taskId: String, completed: Boolean): Result<Unit> {
        val docPath = "trips/$tripId/prepTasks/$taskId"
        return try {
            requireUserId(userId)
            prepTasksCollection(tripId).document(taskId).update(
                mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePrepTask(
        userId: String,
        tripId: String,
        taskId: String,
        title: String,
        timing: PrepTiming,
        assigneeName: String,
        note: String
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedAssignee = assigneeName.trim()
        val trimmedNote = note.trim()
        val docPath = "trips/$tripId/prepTasks/$taskId"
        return try {
            requireUserId(userId)
            require(trimmedTitle.length in 1..100) { "タスク名は1〜100文字で入力してください。" }
            require(trimmedAssignee.length <= 40) { "担当者名は40文字以内で入力してください。" }
            require(trimmedNote.length <= 200) { "メモは200文字以内で入力してください。" }
            prepTasksCollection(tripId).document(taskId).update(
                mapOf(
                    "title" to trimmedTitle,
                    "timing" to timing.name,
                    "assigneeName" to trimmedAssignee,
                    "note" to trimmedNote,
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

    suspend fun deletePrepTask(userId: String, tripId: String, taskId: String): Result<Unit> {
        val docPath = "trips/$tripId/prepTasks/$taskId"
        return try {
            requireUserId(userId)
            prepTasksCollection(tripId).document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun randomInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString(6) {
            repeat(6) { append(chars[random.nextInt(chars.length)]) }
        }
    }
}
