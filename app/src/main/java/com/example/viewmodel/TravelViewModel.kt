package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiGuideSuggestion
import com.example.ai.AiPackingSuggestion
import com.example.ai.AiScheduleSuggestion
import com.example.ai.TravelAiService
import com.example.ai.TravelChatMessage
import com.example.ai.TravelStylePreset
import com.example.data.BookingItem
import com.example.data.BookingType
import com.example.data.CaliforniaParkSpot
import com.example.data.ExpenseCategory
import com.example.data.ExpenseItem
import com.example.data.GuideItem
import com.example.data.GuideItemKind
import com.example.data.JournalEntry
import com.example.data.JournalMood
import com.example.data.MemberPresence
import com.example.data.PackingCategory
import com.example.data.PackingItem
import com.example.data.PackingPresetPack
import com.example.data.ParkPlanItem
import com.example.data.ParkPlanStatus
import com.example.data.PrepTask
import com.example.data.PrepTiming
import com.example.data.ScheduleCategory
import com.example.data.ScheduleEvent
import com.example.data.ScheduleTimeZoneMode
import com.example.data.TimelineClockView
import com.example.data.TravelDateUtils
import com.example.data.TravelExtendedRepository
import com.example.data.TravelRepository
import com.example.data.TravelTimeZoneUtils
import com.example.data.Trip
import com.example.data.TripThemeColor
import java.util.UUID
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiGeneratorUiState {
    data object Idle : AiGeneratorUiState
    data class Loading(val label: String) : AiGeneratorUiState
    data class PackingResult(val items: List<AiPackingSuggestion>) : AiGeneratorUiState
    data class ScheduleResult(val events: List<AiScheduleSuggestion>) : AiGeneratorUiState
    data class GuideResult(val items: List<AiGuideSuggestion>) : AiGeneratorUiState
    data class Error(val message: String) : AiGeneratorUiState
}

data class TravelChatUiState(
    val messages: List<TravelChatMessage> = emptyList(),
    val streamingText: String = "",
    val isStreaming: Boolean = false,
    val errorMessage: String? = null
)

enum class MainTab(val labelJa: String) {
    PACKING("持ち物"),
    TIMELINE("旅程"),
    MANAGE("管理"),
    TOOLS_LOG("現地・記録"),
    PARKS("3パーク")
}

enum class ManageSubTab(val labelJa: String) {
    BUDGET("予算・通貨"),
    BOOKINGS("予約"),
    PREP_GUIDE("準備・ガイド")
}

enum class ToolsLogSubTab(val labelJa: String) {
    LOCAL_TOOLS("現地ツール"),
    JOURNAL("旅ログ")
}

@OptIn(ExperimentalCoroutinesApi::class)
class TravelViewModel(
    private val repository: TravelRepository,
    private val extendedRepository: TravelExtendedRepository,
    private val aiService: TravelAiService,
    val currentUserId: String
) : ViewModel() {

    private val _selectedTripId = MutableStateFlow<String?>(null)
    private val _selectedTab = MutableStateFlow(MainTab.PACKING)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedManageSubTab = MutableStateFlow(ManageSubTab.BUDGET)
    val selectedManageSubTab: StateFlow<ManageSubTab> = _selectedManageSubTab.asStateFlow()

    private val _selectedToolsLogSubTab = MutableStateFlow(ToolsLogSubTab.LOCAL_TOOLS)
    val selectedToolsLogSubTab: StateFlow<ToolsLogSubTab> = _selectedToolsLogSubTab.asStateFlow()

    private val _selectedPackingCategory = MutableStateFlow<PackingCategory?>(null)
    val selectedPackingCategory: StateFlow<PackingCategory?> = _selectedPackingCategory.asStateFlow()

    private val _showUnpackedOnly = MutableStateFlow(false)
    val showUnpackedOnly: StateFlow<Boolean> = _showUnpackedOnly.asStateFlow()

    private val _selectedTimelineDate = MutableStateFlow<String?>(null)
    val selectedTimelineDate: StateFlow<String?> = _selectedTimelineDate.asStateFlow()

    private val _timelineClockView = MutableStateFlow(TimelineClockView.DUAL)
    val timelineClockView: StateFlow<TimelineClockView> = _timelineClockView.asStateFlow()

    private val _aiState = MutableStateFlow<AiGeneratorUiState>(AiGeneratorUiState.Idle)
    val aiState: StateFlow<AiGeneratorUiState> = _aiState.asStateFlow()

    private val _chatState = MutableStateFlow(TravelChatUiState())
    val chatState: StateFlow<TravelChatUiState> = _chatState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.migrateLegacyTripsIfNeeded(currentUserId)
        }
    }

    val tripsState: StateFlow<UiState<List<Trip>>> = repository.observeTrips(currentUserId)
        .map<List<Trip>, UiState<List<Trip>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing trips", root)
            emit(UiState.Error(root.message ?: "旅行リストの読み込みに失敗しました"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val activeTrip: StateFlow<Trip?> = combine(tripsState, _selectedTripId) { state, selectedId ->
        val trips = (state as? UiState.Success)?.data.orEmpty()
        trips.firstOrNull { it.id == selectedId } ?: trips.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val packingState: StateFlow<UiState<List<PackingItem>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observePackingItems(currentUserId, tripId)
                .map<List<PackingItem>, UiState<List<PackingItem>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "持ち物の読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val scheduleState: StateFlow<UiState<List<ScheduleEvent>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeScheduleEvents(currentUserId, tripId)
                .map<List<ScheduleEvent>, UiState<List<ScheduleEvent>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "旅程の読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val prepTasksState: StateFlow<UiState<List<PrepTask>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observePrepTasks(currentUserId, tripId)
                .map<List<PrepTask>, UiState<List<PrepTask>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "準備タスクの読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val expensesState: StateFlow<UiState<List<ExpenseItem>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else extendedRepository.observeExpenses(currentUserId, tripId)
                .map<List<ExpenseItem>, UiState<List<ExpenseItem>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "支出データの読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val bookingsState: StateFlow<UiState<List<BookingItem>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else extendedRepository.observeBookings(currentUserId, tripId)
                .map<List<BookingItem>, UiState<List<BookingItem>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "予約情報の読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val guideItemsState: StateFlow<UiState<List<GuideItem>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else extendedRepository.observeGuideItems(currentUserId, tripId)
                .map<List<GuideItem>, UiState<List<GuideItem>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "現地ガイドの読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val parkPlansState: StateFlow<UiState<List<ParkPlanItem>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else extendedRepository.observeParkPlans(currentUserId, tripId)
                .map<List<ParkPlanItem>, UiState<List<ParkPlanItem>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "パーク計画の読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val journalEntriesState: StateFlow<UiState<List<JournalEntry>>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else extendedRepository.observeJournalEntries(currentUserId, tripId)
                .map<List<JournalEntry>, UiState<List<JournalEntry>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it).message ?: "旅ログの読み込みに失敗しました")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val memberPresenceState: StateFlow<List<MemberPresence>> = activeTrip
        .map { it?.id }
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) flowOf(emptyList())
            else extendedRepository.observeMemberPresence(currentUserId, tripId)
                .catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    fun updateMyPresence(tripId: String, displayName: String, email: String, online: Boolean) {
        if (tripId.isBlank()) return
        viewModelScope.launch {
            extendedRepository.upsertMemberPresence(
                userId = currentUserId,
                tripId = tripId,
                displayName = displayName,
                email = email,
                online = online
            )
        }
    }

    fun selectTab(tab: MainTab) { _selectedTab.value = tab }
    fun selectManageSubTab(subTab: ManageSubTab) { _selectedManageSubTab.value = subTab }
    fun selectToolsLogSubTab(subTab: ToolsLogSubTab) { _selectedToolsLogSubTab.value = subTab }
    fun selectTrip(tripId: String) {
        _selectedTripId.value = tripId
        _selectedTimelineDate.value = null
        _selectedPackingCategory.value = null
    }
    fun selectPackingCategory(category: PackingCategory?) { _selectedPackingCategory.value = category }
    fun toggleUnpackedOnly() { _showUnpackedOnly.value = !_showUnpackedOnly.value }
    fun selectTimelineDate(isoDate: String) { _selectedTimelineDate.value = isoDate }
    fun selectTimelineClockView(view: TimelineClockView) { _timelineClockView.value = view }
    fun showMessage(message: String) { _snackbarMessages.tryEmit(message) }
    fun resetAiState() { _aiState.value = AiGeneratorUiState.Idle }
    fun clearTravelChat() { _chatState.value = TravelChatUiState() }

    // --- Trip Actions ---

    fun createTrip(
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
        includeStarterTasks: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createTrip(
                currentUserId, title, destination, startDate, endDate, themeColor,
                timeZoneId, currencyCode, budgetJpy, notes, includeStarterPacking, includeStarterTasks
            ).onSuccess { newId ->
                _selectedTripId.value = newId
                _selectedTimelineDate.value = startDate
                _snackbarMessages.tryEmit("「${title.trim()}」を作成しました")
                onComplete()
            }.onFailure { _snackbarMessages.tryEmit(it.message ?: "旅行の作成に失敗しました") }
        }
    }

    fun updateTrip(
        tripId: String,
        title: String,
        destination: String,
        startDate: String,
        endDate: String,
        themeColor: TripThemeColor,
        timeZoneId: String,
        currencyCode: String,
        budgetJpy: Long,
        notes: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateTrip(
                currentUserId, tripId, title, destination, startDate, endDate,
                themeColor, timeZoneId, currencyCode, budgetJpy, notes
            ).onSuccess {
                _snackbarMessages.tryEmit("旅行情報を更新しました")
                onComplete()
            }.onFailure { _snackbarMessages.tryEmit(it.message ?: "旅行情報の更新に失敗しました") }
        }
    }

    fun updateTripTimeZone(tripId: String, timeZoneId: String) {
        viewModelScope.launch {
            repository.updateTripTimeZone(currentUserId, tripId, timeZoneId)
                .onSuccess {
                    val label = TravelTimeZoneUtils.shortCityLabel(timeZoneId)
                    _snackbarMessages.tryEmit("現地タイムゾーンを「$label」に設定しました")
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "タイムゾーンの更新に失敗しました") }
        }
    }

    fun updateTripBudgetSettings(tripId: String, currencyCode: String, exchangeRateToJpy: Double, budgetJpy: Long) {
        viewModelScope.launch {
            repository.updateTripBudgetSettings(currentUserId, tripId, currencyCode, exchangeRateToJpy, budgetJpy)
                .onSuccess { _snackbarMessages.tryEmit("通貨・予算設定を保存しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "通貨・予算設定の更新に失敗しました") }
        }
    }

    fun updateTripNotes(tripId: String, notes: String) {
        viewModelScope.launch {
            repository.updateTripNotes(currentUserId, tripId, notes)
                .onSuccess { _snackbarMessages.tryEmit("旅行メモを保存しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "メモの保存に失敗しました") }
        }
    }

    fun deleteTrip(trip: Trip, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTrip(currentUserId, trip)
                .onSuccess {
                    if (_selectedTripId.value == trip.id) _selectedTripId.value = null
                    _snackbarMessages.tryEmit("旅行を削除しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "旅行の削除に失敗しました") }
        }
    }

    // --- Real-Time Companion Sharing ---

    fun generateInviteCode(trip: Trip) {
        viewModelScope.launch {
            repository.generateOrRefreshInviteCode(currentUserId, trip)
                .onSuccess { code -> _snackbarMessages.tryEmit("招待コード「$code」を発行しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "招待コードの発行に失敗しました") }
        }
    }

    fun joinTripByCode(code: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.joinTripByInviteCode(currentUserId, code)
                .onSuccess { (tripId, tripTitle) ->
                    _selectedTripId.value = tripId
                    _snackbarMessages.tryEmit("「$tripTitle」に参加しました！")
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "旅行への参加に失敗しました") }
        }
    }

    fun leaveSharedTrip(trip: Trip, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.leaveSharedTrip(currentUserId, trip)
                .onSuccess {
                    if (_selectedTripId.value == trip.id) _selectedTripId.value = null
                    _snackbarMessages.tryEmit("「${trip.title}」から退出しました")
                    onSuccess()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "退出に失敗しました") }
        }
    }

    // --- AI Suggestions (Firebase AI Logic) ---

    fun generateAiPacking(trip: Trip, style: TravelStylePreset, extraRequest: String) {
        val existingNames = (packingState.value as? UiState.Success)?.data?.map { it.name }?.toSet().orEmpty()
        viewModelScope.launch {
            _aiState.value = AiGeneratorUiState.Loading("行き先と日程に合わせて持ち物を提案中…")
            try {
                val items = aiService.suggestPackingItems(trip, style, extraRequest, existingNames)
                if (items.isEmpty()) {
                    _aiState.value = AiGeneratorUiState.Error("提案を作成できませんでした。もう一度お試しください。")
                } else {
                    _aiState.value = AiGeneratorUiState.PackingResult(items)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI packing generation timed out", e)
                _aiState.value = AiGeneratorUiState.Error("AI応答がタイムアウトしました。通信環境を確認して再試行してください。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI packing generation failed", e)
                _aiState.value = AiGeneratorUiState.Error(e.localizedMessage ?: "AI提案の生成に失敗しました。")
            }
        }
    }

    fun generateAiItinerary(trip: Trip, style: TravelStylePreset, extraRequest: String) {
        viewModelScope.launch {
            _aiState.value = AiGeneratorUiState.Loading("モデル旅程タイムラインを作成中…")
            try {
                val events = aiService.suggestItineraryEvents(trip, style, extraRequest)
                if (events.isEmpty()) {
                    _aiState.value = AiGeneratorUiState.Error("旅程の提案を作成できませんでした。もう一度お試しください。")
                } else {
                    _aiState.value = AiGeneratorUiState.ScheduleResult(events)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI itinerary generation timed out", e)
                _aiState.value = AiGeneratorUiState.Error("AI応答がタイムアウトしました。もう一度お試しください。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI itinerary generation failed", e)
                _aiState.value = AiGeneratorUiState.Error(e.localizedMessage ?: "旅程の生成に失敗しました。")
            }
        }
    }

    fun generateAiLocalGuide(trip: Trip) {
        viewModelScope.launch {
            _aiState.value = AiGeneratorUiState.Loading("${trip.destination}の緊急連絡先・定番フレーズ・ルールを作成中…")
            try {
                val items = aiService.suggestLocalGuide(trip)
                if (items.isEmpty()) {
                    _aiState.value = AiGeneratorUiState.Error("現地ガイドを作成できませんでした。もう一度お試しください。")
                } else {
                    _aiState.value = AiGeneratorUiState.GuideResult(items)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI guide generation timed out", e)
                _aiState.value = AiGeneratorUiState.Error("AI応答がタイムアウトしました。もう一度お試しください。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI guide generation failed", e)
                _aiState.value = AiGeneratorUiState.Error(e.localizedMessage ?: "現地ガイドの生成に失敗しました。")
            }
        }
    }

    fun importAiPackingSuggestions(tripId: String, items: List<AiPackingSuggestion>, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.addAiPackingSuggestions(currentUserId, tripId, items)
                .onSuccess { count ->
                    _snackbarMessages.tryEmit("AI提案の持ち物を${count}件追加しました")
                    _aiState.value = AiGeneratorUiState.Idle
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "持ち物の追加に失敗しました") }
        }
    }

    fun importAiScheduleSuggestions(tripId: String, events: List<AiScheduleSuggestion>, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.addAiScheduleSuggestions(currentUserId, tripId, events)
                .onSuccess { count ->
                    events.firstOrNull()?.date?.let { _selectedTimelineDate.value = it }
                    _snackbarMessages.tryEmit("AI提案の旅程を${count}件タイムラインに追加しました")
                    _aiState.value = AiGeneratorUiState.Idle
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "旅程の追加に失敗しました") }
        }
    }

    fun importAiGuideSuggestions(tripId: String, items: List<AiGuideSuggestion>, onComplete: () -> Unit) {
        viewModelScope.launch {
            extendedRepository.addGuideItemsBatch(currentUserId, tripId, items)
                .onSuccess { count ->
                    _snackbarMessages.tryEmit("現地ガイドを${count}件保存しました")
                    _aiState.value = AiGeneratorUiState.Idle
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "現地ガイドの保存に失敗しました") }
        }
    }

    // --- Packing Actions ---

    fun addPackingItem(
        tripId: String,
        name: String,
        category: PackingCategory,
        quantity: Int,
        essential: Boolean,
        assigneeName: String,
        note: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addPackingItem(currentUserId, tripId, name, category, quantity, essential, assigneeName, note)
                .onSuccess {
                    _snackbarMessages.tryEmit("「${name.trim()}」を追加しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "持ち物の追加に失敗しました") }
        }
    }

    fun addPackingPresetPack(tripId: String, pack: PackingPresetPack) {
        val existingNames = (packingState.value as? UiState.Success)?.data?.map { it.name }?.toSet().orEmpty()
        viewModelScope.launch {
            repository.addPackingPresetPack(currentUserId, tripId, pack, existingNames)
                .onSuccess { added ->
                    _snackbarMessages.tryEmit(
                        if (added > 0) "${pack.title}から${added}件追加しました" else "このセットの持ち物はすべて登録済みです"
                    )
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "プリセットの追加に失敗しました") }
        }
    }

    fun togglePackingPrepared(tripId: String, item: PackingItem) {
        viewModelScope.launch {
            repository.togglePackingPrepared(currentUserId, tripId, item.id, !item.prepared)
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "準備チェックの更新に失敗しました") }
        }
    }

    fun togglePackingItem(tripId: String, item: PackingItem) {
        val nextPacked = !item.packed
        viewModelScope.launch {
            repository.togglePackingItem(
                userId = currentUserId,
                tripId = tripId,
                itemId = item.id,
                packed = nextPacked,
                alsoMarkPrepared = nextPacked && !item.prepared
            ).onFailure { _snackbarMessages.tryEmit(it.message ?: "荷入れチェックの更新に失敗しました") }
        }
    }

    fun adjustPackingQuantity(tripId: String, item: PackingItem, delta: Int) {
        val nextQty = (item.quantityInt + delta).coerceIn(1, 99)
        if (nextQty == item.quantityInt) return
        viewModelScope.launch {
            repository.updatePackingQuantity(currentUserId, tripId, item.id, nextQty)
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "数量の変更に失敗しました") }
        }
    }

    fun updatePackingItem(
        tripId: String,
        itemId: String,
        name: String,
        category: PackingCategory,
        quantity: Int,
        essential: Boolean,
        assigneeName: String,
        note: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updatePackingItem(currentUserId, tripId, itemId, name, category, quantity, essential, assigneeName, note)
                .onSuccess {
                    _snackbarMessages.tryEmit("持ち物を更新しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "持ち物の更新に失敗しました") }
        }
    }

    fun deletePackingItem(tripId: String, itemId: String) {
        viewModelScope.launch {
            repository.deletePackingItem(currentUserId, tripId, itemId)
                .onSuccess { _snackbarMessages.tryEmit("持ち物を削除しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "削除に失敗しました") }
        }
    }

    // --- Schedule Timeline Actions ---

    fun addScheduleEvent(
        tripId: String,
        date: String,
        startTime: String,
        endTime: String?,
        timeZoneMode: ScheduleTimeZoneMode,
        title: String,
        location: String,
        category: ScheduleCategory,
        memo: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addScheduleEvent(currentUserId, tripId, date, startTime, endTime, timeZoneMode, title, location, category, memo)
                .onSuccess {
                    _selectedTimelineDate.value = date
                    _snackbarMessages.tryEmit("${TravelDateUtils.formatShortMonthDay(date)} の予定を追加しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "予定の追加に失敗しました") }
        }
    }

    fun updateScheduleEvent(
        tripId: String,
        eventId: String,
        date: String,
        startTime: String,
        endTime: String?,
        timeZoneMode: ScheduleTimeZoneMode,
        title: String,
        location: String,
        category: ScheduleCategory,
        memo: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateScheduleEvent(currentUserId, tripId, eventId, date, startTime, endTime, timeZoneMode, title, location, category, memo)
                .onSuccess {
                    _selectedTimelineDate.value = date
                    _snackbarMessages.tryEmit("予定を更新しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "予定の更新に失敗しました") }
        }
    }

    fun deleteScheduleEvent(tripId: String, eventId: String) {
        viewModelScope.launch {
            repository.deleteScheduleEvent(currentUserId, tripId, eventId)
                .onSuccess { _snackbarMessages.tryEmit("予定を削除しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "削除に失敗しました") }
        }
    }

    // --- Prep Task Actions ---

    fun addPrepTask(tripId: String, title: String, timing: PrepTiming, assigneeName: String, note: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addPrepTask(currentUserId, tripId, title, timing, assigneeName, note)
                .onSuccess {
                    _snackbarMessages.tryEmit("準備タスクを追加しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "タスクの追加に失敗しました") }
        }
    }

    fun addStarterPrepTasks(tripId: String) {
        val existingTitles = (prepTasksState.value as? UiState.Success)?.data?.map { it.title }?.toSet().orEmpty()
        viewModelScope.launch {
            repository.addStarterPrepTasks(currentUserId, tripId, existingTitles)
                .onSuccess { added ->
                    _snackbarMessages.tryEmit(
                        if (added > 0) "定番の準備タスクを${added}件追加しました" else "定番タスクはすべて登録済みです"
                    )
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "追加に失敗しました") }
        }
    }

    fun togglePrepTask(tripId: String, task: PrepTask) {
        viewModelScope.launch {
            repository.togglePrepTask(currentUserId, tripId, task.id, !task.completed)
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "更新に失敗しました") }
        }
    }

    fun updatePrepTask(tripId: String, taskId: String, title: String, timing: PrepTiming, assigneeName: String, note: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updatePrepTask(currentUserId, tripId, taskId, title, timing, assigneeName, note)
                .onSuccess {
                    _snackbarMessages.tryEmit("準備タスクを更新しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "更新に失敗しました") }
        }
    }

    fun deletePrepTask(tripId: String, taskId: String) {
        viewModelScope.launch {
            repository.deletePrepTask(currentUserId, tripId, taskId)
                .onSuccess { _snackbarMessages.tryEmit("準備タスクを削除しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "削除に失敗しました") }
        }
    }

    // --- Budget & Expense Actions ---

    fun addExpense(
        tripId: String,
        title: String,
        category: ExpenseCategory,
        amount: Double,
        currencyCode: String,
        amountJpy: Long,
        paidBy: String,
        splitCount: Int,
        date: String,
        memo: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            extendedRepository.addExpense(currentUserId, tripId, title, category, amount, currencyCode, amountJpy, paidBy, splitCount, date, memo)
                .onSuccess {
                    _snackbarMessages.tryEmit("支出を記録しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "支出の追加に失敗しました") }
        }
    }

    fun updateExpense(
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
        memo: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            extendedRepository.updateExpense(currentUserId, tripId, expenseId, title, category, amount, currencyCode, amountJpy, paidBy, splitCount, date, memo)
                .onSuccess {
                    _snackbarMessages.tryEmit("支出を更新しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "支出の更新に失敗しました") }
        }
    }

    fun deleteExpense(tripId: String, expenseId: String) {
        viewModelScope.launch {
            extendedRepository.deleteExpense(currentUserId, tripId, expenseId)
                .onSuccess { _snackbarMessages.tryEmit("支出を削除しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "削除に失敗しました") }
        }
    }

    // --- Booking & Ticket Actions ---

    fun addBooking(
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
        localImagePath: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            extendedRepository.addBooking(
                currentUserId, tripId, type, title, provider, confirmationCode,
                date, time, endDate, location, seatOrRoom, memo, localImagePath
            ).onSuccess {
                _snackbarMessages.tryEmit("予約情報を登録しました")
                onComplete()
            }.onFailure { _snackbarMessages.tryEmit(it.message ?: "予約情報の登録に失敗しました") }
        }
    }

    fun updateBooking(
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
        localImagePath: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            extendedRepository.updateBooking(
                currentUserId, tripId, bookingId, type, title, provider, confirmationCode,
                date, time, endDate, location, seatOrRoom, memo, localImagePath
            ).onSuccess {
                _snackbarMessages.tryEmit("予約情報を更新しました")
                onComplete()
            }.onFailure { _snackbarMessages.tryEmit(it.message ?: "予約情報の更新に失敗しました") }
        }
    }

    fun deleteBooking(tripId: String, bookingId: String) {
        viewModelScope.launch {
            extendedRepository.deleteBooking(currentUserId, tripId, bookingId)
                .onSuccess { _snackbarMessages.tryEmit("予約情報を削除しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "削除に失敗しました") }
        }
    }

    // --- Local Travel Guide Actions ---

    fun addGuideItem(
        tripId: String,
        kind: GuideItemKind,
        title: String,
        content: String,
        pronunciation: String,
        phoneNumber: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            extendedRepository.addGuideItem(currentUserId, tripId, kind, title, content, pronunciation, phoneNumber)
                .onSuccess {
                    _snackbarMessages.tryEmit("現地ガイドに追加しました")
                    onComplete()
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "追加に失敗しました") }
        }
    }

    fun addStarterCarryOnRules(tripId: String) {
        val existingTitles = (guideItemsState.value as? UiState.Success)?.data?.map { it.title }?.toSet().orEmpty()
        viewModelScope.launch {
            extendedRepository.addStarterCarryOnRules(currentUserId, tripId, existingTitles)
                .onSuccess { count ->
                    _snackbarMessages.tryEmit(
                        if (count > 0) "機内持ち込み・緊急連絡先の定番情報を${count}件追加しました"
                        else "定番ルールはすべて登録済みです"
                    )
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "追加に失敗しました") }
        }
    }

    fun deleteGuideItem(tripId: String, itemId: String) {
        viewModelScope.launch {
            extendedRepository.deleteGuideItem(currentUserId, tripId, itemId)
                .onSuccess { _snackbarMessages.tryEmit("ガイド項目を削除しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "削除に失敗しました") }
        }
    }

    // --- Open-Ended Travel AI Consultation Chat ---

    fun sendTravelChatMessage(rawPrompt: String) {
        val text = rawPrompt.trim()
        if (text.isEmpty() || _chatState.value.isStreaming) return

        val previousHistory = _chatState.value.messages
        val userMsg = TravelChatMessage(
            id = "u_${UUID.randomUUID()}",
            isUser = true,
            text = text
        )
        _chatState.value = _chatState.value.copy(
            messages = previousHistory + userMsg,
            streamingText = "",
            isStreaming = true,
            errorMessage = null
        )

        val trip = activeTrip.value
        val contextSummary = buildString {
            val events = (scheduleState.value as? UiState.Success)?.data.orEmpty()
            val bookings = (bookingsState.value as? UiState.Success)?.data.orEmpty()
            val parkPlans = (parkPlansState.value as? UiState.Success)?.data.orEmpty()
            if (events.isNotEmpty()) {
                appendLine("- 登録済みの旅程件数: ${events.size}件")
            }
            if (bookings.isNotEmpty()) {
                appendLine("- 登録済みの予約: ${bookings.take(5).joinToString("、") { it.title }}")
            }
            val mustIds = parkPlans.filter { it.resolvedStatus == ParkPlanStatus.MUST }.map { it.spotId }
            if (mustIds.isNotEmpty()) {
                appendLine("- 3パークで「絶対行く」にマーク済み: ${mustIds.size}件")
            }
        }

        viewModelScope.launch {
            try {
                val reply = aiService.sendTravelChatStream(
                    trip = trip,
                    tripContextSummary = contextSummary,
                    history = previousHistory,
                    userMessage = text,
                    onPartialReply = { partial ->
                        _chatState.value = _chatState.value.copy(streamingText = partial)
                    }
                )
                val assistantMsg = TravelChatMessage(
                    id = "a_${UUID.randomUUID()}",
                    isUser = false,
                    text = reply
                )
                _chatState.value = _chatState.value.copy(
                    messages = _chatState.value.messages + assistantMsg,
                    streamingText = "",
                    isStreaming = false,
                    errorMessage = null
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Travel chat timed out", e)
                _chatState.value = _chatState.value.copy(
                    streamingText = "",
                    isStreaming = false,
                    errorMessage = "AIの応答がタイムアウトしました。もう一度送信してください。"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Travel chat failed", e)
                _chatState.value = _chatState.value.copy(
                    streamingText = "",
                    isStreaming = false,
                    errorMessage = e.localizedMessage ?: "AI相談の送信に失敗しました。"
                )
            }
        }
    }

    // --- California 3-Park Actions ---

    fun setParkPlanStatus(tripId: String, spot: CaliforniaParkSpot, nextStatus: ParkPlanStatus) {
        viewModelScope.launch {
            extendedRepository.setParkPlanStatus(currentUserId, tripId, spot.parkId, spot.id, nextStatus)
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "パーク計画の更新に失敗しました") }
        }
    }

    fun addCaliforniaStarterBundle(tripId: String) {
        val existingPacking = (packingState.value as? UiState.Success)?.data?.map { it.name }?.toSet().orEmpty()
        val existingTasks = (prepTasksState.value as? UiState.Success)?.data?.map { it.title }?.toSet().orEmpty()
        viewModelScope.launch {
            extendedRepository.addCaliforniaStarterBundle(currentUserId, tripId, existingPacking, existingTasks)
                .onSuccess { (packingAdded, tasksAdded) ->
                    val msg = if (packingAdded == 0 && tasksAdded == 0) {
                        "カリフォルニア3パーク準備セットはすべて登録済みです"
                    } else {
                        "持ち物${packingAdded}件・出発前タスク${tasksAdded}件を追加しました！"
                    }
                    _snackbarMessages.tryEmit(msg)
                }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "セットの追加に失敗しました") }
        }
    }

    // --- Travel Journal Actions ---

    fun addJournalEntry(
        tripId: String,
        date: String,
        title: String,
        location: String,
        rating: Int,
        mood: JournalMood,
        content: String,
        localImagePath: String,
        authorName: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            extendedRepository.addJournalEntry(
                currentUserId, tripId, date, title, location, rating, mood, content, localImagePath, authorName
            ).onSuccess {
                _snackbarMessages.tryEmit("思い出を記録しました")
                onComplete()
            }.onFailure { _snackbarMessages.tryEmit(it.message ?: "旅ログの保存に失敗しました") }
        }
    }

    fun updateJournalEntry(
        tripId: String,
        entryId: String,
        date: String,
        title: String,
        location: String,
        rating: Int,
        mood: JournalMood,
        content: String,
        localImagePath: String,
        authorName: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            extendedRepository.updateJournalEntry(
                currentUserId, tripId, entryId, date, title, location, rating, mood, content, localImagePath, authorName
            ).onSuccess {
                _snackbarMessages.tryEmit("旅ログを更新しました")
                onComplete()
            }.onFailure { _snackbarMessages.tryEmit(it.message ?: "旅ログの更新に失敗しました") }
        }
    }

    fun deleteJournalEntry(tripId: String, entryId: String) {
        viewModelScope.launch {
            extendedRepository.deleteJournalEntry(currentUserId, tripId, entryId)
                .onSuccess { _snackbarMessages.tryEmit("旅ログを削除しました") }
                .onFailure { _snackbarMessages.tryEmit(it.message ?: "旅ログの削除に失敗しました") }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "TravelViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
