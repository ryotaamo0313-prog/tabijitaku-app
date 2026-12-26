package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Attractions
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Attractions
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.TravelAiService
import com.example.auth.signOutGoogle
import com.example.data.BookingItem
import com.example.data.BookingType
import com.example.data.ExpenseItem
import com.example.data.JournalEntry
import com.example.data.MemberPresence
import com.example.data.PackingItem
import com.example.data.ParkSpotCategory
import com.example.data.PrepTask
import com.example.data.PresencePlatform
import com.example.data.ScheduleCategory
import com.example.data.ScheduleEvent
import com.example.data.ScheduleTimeZoneMode
import com.example.data.TimelineClockView
import com.example.data.TravelDateUtils
import com.example.data.TravelExtendedRepository
import com.example.data.TravelRepository
import com.example.data.Trip
import com.example.data.TripExportSnapshot
import com.example.ui.theme.OutfitDisplayFamily
import com.example.viewmodel.MainTab
import com.example.viewmodel.ManageSubTab
import com.example.viewmodel.ToolsLogSubTab
import com.example.viewmodel.TravelViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedTravelApp(
                currentUserId = uid,
                userDisplayName = user.displayName,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedTravelApp(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TravelViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TravelViewModel(
                    repository = TravelRepository(db),
                    extendedRepository = TravelExtendedRepository(db),
                    aiService = TravelAiService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val tripsState by viewModel.tripsState.collectAsStateWithLifecycle()
    val activeTrip by viewModel.activeTrip.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedManageSubTab by viewModel.selectedManageSubTab.collectAsStateWithLifecycle()
    val selectedToolsLogSubTab by viewModel.selectedToolsLogSubTab.collectAsStateWithLifecycle()
    val packingState by viewModel.packingState.collectAsStateWithLifecycle()
    val selectedPackingCategory by viewModel.selectedPackingCategory.collectAsStateWithLifecycle()
    val showUnpackedOnly by viewModel.showUnpackedOnly.collectAsStateWithLifecycle()
    val scheduleState by viewModel.scheduleState.collectAsStateWithLifecycle()
    val selectedTimelineDate by viewModel.selectedTimelineDate.collectAsStateWithLifecycle()
    val timelineClockView by viewModel.timelineClockView.collectAsStateWithLifecycle()
    val prepTasksState by viewModel.prepTasksState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val bookingsState by viewModel.bookingsState.collectAsStateWithLifecycle()
    val guideItemsState by viewModel.guideItemsState.collectAsStateWithLifecycle()
    val parkPlansState by viewModel.parkPlansState.collectAsStateWithLifecycle()
    val journalEntriesState by viewModel.journalEntriesState.collectAsStateWithLifecycle()
    val memberPresence by viewModel.memberPresenceState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Real-time online presence heartbeat for the active trip
    LaunchedEffect(activeTrip?.id, userDisplayName, userEmail) {
        val tripId = activeTrip?.id ?: return@LaunchedEffect
        val name = userDisplayName?.takeIf { it.isNotBlank() }
            ?: activeTrip?.memberNames?.get(currentUserId)?.takeIf { it.isNotBlank() }
            ?: "メンバー"
        val email = userEmail.orEmpty()
        while (true) {
            viewModel.updateMyPresence(
                tripId = tripId,
                displayName = name,
                email = email,
                online = true
            )
            delay(60_000L)
        }
    }

    DisposableEffect(activeTrip?.id, userDisplayName, userEmail) {
        val tripId = activeTrip?.id
        val name = userDisplayName?.takeIf { it.isNotBlank() }
            ?: activeTrip?.memberNames?.get(currentUserId)?.takeIf { it.isNotBlank() }
            ?: "メンバー"
        val email = userEmail.orEmpty()
        onDispose {
            if (!tripId.isNullOrBlank()) {
                viewModel.updateMyPresence(
                    tripId = tripId,
                    displayName = name,
                    email = email,
                    online = false
                )
            }
        }
    }

    // Full-screen Travel AI Chat overlay
    var showAiChat by remember { mutableStateOf(false) }
    var pendingAiChatPrompt by remember { mutableStateOf<String?>(null) }

    // Sheet & dialog states
    var showTripSwitcher by remember { mutableStateOf(false) }
    var showTripEditor by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<Trip?>(null) }
    var showTimeZonePicker by remember { mutableStateOf(false) }
    var showTripSharing by remember { mutableStateOf(false) }
    var showJoinByCodeDialog by remember { mutableStateOf(false) }

    var showAiAssistant by remember { mutableStateOf(false) }
    var aiInitialMode by remember { mutableStateOf(AiAssistantMode.PACKING) }

    var showPackingEditor by remember { mutableStateOf(false) }
    var editingPackingItem by remember { mutableStateOf<PackingItem?>(null) }
    var showPackingPresets by remember { mutableStateOf(false) }

    var showScheduleEditor by remember { mutableStateOf(false) }
    var editingScheduleEvent by remember { mutableStateOf<ScheduleEvent?>(null) }
    var scheduleDefaultDate by remember { mutableStateOf("") }

    var showBudgetSettings by remember { mutableStateOf(false) }
    var showExpenseEditor by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseItem?>(null) }

    var showBookingEditor by remember { mutableStateOf(false) }
    var editingBooking by remember { mutableStateOf<BookingItem?>(null) }
    var bookingDefaultType by remember { mutableStateOf(BookingType.FLIGHT) }
    var bookingDefaultDate by remember { mutableStateOf<String?>(null) }
    var bookingDefaultEndDate by remember { mutableStateOf<String?>(null) }

    var showTaskEditor by remember { mutableStateOf(false) }
    var editingPrepTask by remember { mutableStateOf<PrepTask?>(null) }
    var showGuideItemEditor by remember { mutableStateOf(false) }

    var showJournalEditor by remember { mutableStateOf(false) }
    var editingJournalEntry by remember { mutableStateOf<JournalEntry?>(null) }

    fun openAiGenerator(mode: AiAssistantMode) {
        aiInitialMode = mode
        viewModel.resetAiState()
        showAiAssistant = true
    }

    fun openAiChat(prompt: String? = null) {
        pendingAiChatPrompt = prompt
        showAiChat = true
    }

    if (showAiChat) {
        TravelAiChatScreen(
            trip = activeTrip,
            chatState = chatState,
            initialPrompt = pendingAiChatPrompt,
            onConsumeInitialPrompt = { pendingAiChatPrompt = null },
            onSendMessage = { viewModel.sendTravelChatMessage(it) },
            onClearChat = { viewModel.clearTravelChat() },
            onOpenStructuredGenerator = {
                showAiChat = false
                if (activeTrip != null) {
                    openAiGenerator(AiAssistantMode.PACKING)
                }
            },
            onCopiedMessage = { viewModel.showMessage(it) },
            onBack = { showAiChat = false }
        )
        return
    }

    BackHandler(enabled = selectedTab != MainTab.PACKING) {
        viewModel.selectTab(MainTab.PACKING)
    }

    val tripsList = (tripsState as? UiState.Success)?.data.orEmpty()
    val unpackedCount = remember(packingState) {
        (packingState as? UiState.Success)?.data?.count { !it.isFullyDone } ?: 0
    }
    val memberSuggestions = remember(activeTrip, userDisplayName) {
        val names = activeTrip?.memberNames?.values?.filter { it.isNotBlank() }.orEmpty()
        if (names.isNotEmpty()) {
            names.distinct()
        } else {
            listOfNotNull(userDisplayName?.takeIf { it.isNotBlank() })
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && activeTrip != null) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon(selected),
                                        contentDescription = tab.labelJa
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.labelJa,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                val trip = activeTrip
                val showFab = trip != null && !(selectedTab == MainTab.TOOLS_LOG && selectedToolsLogSubTab == ToolsLogSubTab.LOCAL_TOOLS)
                if (showFab && trip != null) {
                    val isAiFab = selectedTab == MainTab.PARKS
                    ExtendedFloatingActionButton(
                        onClick = {
                            when (selectedTab) {
                                MainTab.PACKING -> {
                                    editingPackingItem = null
                                    showPackingEditor = true
                                }
                                MainTab.TIMELINE -> {
                                    editingScheduleEvent = null
                                    scheduleDefaultDate = selectedTimelineDate ?: trip.startDate
                                    showScheduleEditor = true
                                }
                                MainTab.MANAGE -> {
                                    when (selectedManageSubTab) {
                                        ManageSubTab.BUDGET -> {
                                            editingExpense = null
                                            showExpenseEditor = true
                                        }
                                        ManageSubTab.BOOKINGS -> {
                                            editingBooking = null
                                            bookingDefaultType = BookingType.FLIGHT
                                            bookingDefaultDate = null
                                            bookingDefaultEndDate = null
                                            showBookingEditor = true
                                        }
                                        ManageSubTab.PREP_GUIDE -> {
                                            editingPrepTask = null
                                            showTaskEditor = true
                                        }
                                    }
                                }
                                MainTab.TOOLS_LOG -> {
                                    editingJournalEntry = null
                                    showJournalEditor = true
                                }
                                MainTab.PARKS -> openAiChat()
                            }
                        },
                        containerColor = if (isAiFab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        contentColor = if (isAiFab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary,
                        icon = {
                            Icon(
                                imageVector = if (isAiFab) Icons.Rounded.AutoAwesome else Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_item)
                            )
                        },
                        text = {
                            Text(
                                when (selectedTab) {
                                    MainTab.PACKING -> "持ち物を追加"
                                    MainTab.TIMELINE -> "予定を追加"
                                    MainTab.MANAGE -> when (selectedManageSubTab) {
                                        ManageSubTab.BUDGET -> "支出を追加"
                                        ManageSubTab.BOOKINGS -> "予約を追加"
                                        ManageSubTab.PREP_GUIDE -> "タスクを追加"
                                    }
                                    MainTab.TOOLS_LOG -> "思い出を記録"
                                    MainTab.PARKS -> "AIに相談"
                                }
                            )
                        },
                        modifier = Modifier.testTag("primary_fab")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && activeTrip != null) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon(selected),
                                        contentDescription = tab.labelJa
                                    )
                                },
                                label = { Text(tab.labelJa) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                    ) {
                        when (val tState = tripsState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = tState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                }
                            }
                            is UiState.Success -> {
                                val trip = activeTrip
                                if (trip == null) {
                                    NoTripsWelcomeView(
                                        onCreateTrip = {
                                            editingTrip = null
                                            showTripEditor = true
                                        },
                                        onJoinByCode = { showJoinByCodeDialog = true },
                                        onOpenAiChat = { openAiChat() },
                                        onOpenAccount = { showTripSwitcher = true }
                                    )
                                } else {
                                    TripBoardingHeader(
                                        trip = trip,
                                        tripCount = tripsList.size,
                                        currentUserId = currentUserId,
                                        userDisplayName = userDisplayName,
                                        userEmail = userEmail,
                                        memberPresence = memberPresence,
                                        onOpenSwitcher = { showTripSwitcher = true },
                                        onOpenAiChat = { openAiChat() },
                                        onOpenSharing = { showTripSharing = true },
                                        onEditTrip = {
                                            editingTrip = trip
                                            showTripEditor = true
                                        },
                                        onOpenTimeZonePicker = { showTimeZonePicker = true }
                                    )

                                    when (selectedTab) {
                                        MainTab.PACKING -> {
                                            PackingScreen(
                                                packingState = packingState,
                                                selectedCategory = selectedPackingCategory,
                                                showUnpackedOnly = showUnpackedOnly,
                                                onSelectCategory = viewModel::selectPackingCategory,
                                                onToggleUnpackedOnly = viewModel::toggleUnpackedOnly,
                                                onTogglePrepared = { item -> viewModel.togglePackingPrepared(trip.id, item) },
                                                onToggleItem = { item -> viewModel.togglePackingItem(trip.id, item) },
                                                onAdjustQuantity = { item, delta ->
                                                    viewModel.adjustPackingQuantity(trip.id, item, delta)
                                                },
                                                onEditItem = { item ->
                                                    editingPackingItem = item
                                                    showPackingEditor = true
                                                },
                                                onDeleteItem = { item -> viewModel.deletePackingItem(trip.id, item.id) },
                                                onOpenAddItem = {
                                                    editingPackingItem = null
                                                    showPackingEditor = true
                                                },
                                                onOpenPresets = { showPackingPresets = true },
                                                onOpenAiPacking = { openAiGenerator(AiAssistantMode.PACKING) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        MainTab.TIMELINE -> {
                                            TimelineScreen(
                                                trip = trip,
                                                scheduleState = scheduleState,
                                                selectedDate = selectedTimelineDate,
                                                clockView = timelineClockView,
                                                onSelectDate = viewModel::selectTimelineDate,
                                                onSelectClockView = viewModel::selectTimelineClockView,
                                                onOpenTimeZonePicker = { showTimeZonePicker = true },
                                                onAddEventForDate = { date ->
                                                    editingScheduleEvent = null
                                                    scheduleDefaultDate = date
                                                    showScheduleEditor = true
                                                },
                                                onEditEvent = { event ->
                                                    editingScheduleEvent = event
                                                    scheduleDefaultDate = event.date
                                                    showScheduleEditor = true
                                                },
                                                onDeleteEvent = { event ->
                                                    viewModel.deleteScheduleEvent(trip.id, event.id)
                                                },
                                                bookingsState = bookingsState,
                                                onAddHotelForDate = { date ->
                                                    editingBooking = null
                                                    bookingDefaultType = BookingType.HOTEL
                                                    bookingDefaultDate = date
                                                    bookingDefaultEndDate = TravelDateUtils.addDays(date, 1)
                                                    showBookingEditor = true
                                                },
                                                onEditHotelBooking = { booking ->
                                                    editingBooking = booking
                                                    bookingDefaultType = booking.resolvedType
                                                    bookingDefaultDate = booking.date
                                                    bookingDefaultEndDate = booking.endDate
                                                    showBookingEditor = true
                                                },
                                                onDeleteHotelBooking = { booking ->
                                                    viewModel.deleteBooking(trip.id, booking.id)
                                                },
                                                onOpenAiItinerary = { openAiGenerator(AiAssistantMode.ITINERARY) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        MainTab.TOOLS_LOG -> {
                                            Column(modifier = Modifier.weight(1f)) {
                                                SingleChoiceSegmentedButtonRow(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                                ) {
                                                    ToolsLogSubTab.entries.forEachIndexed { idx, sub ->
                                                        SegmentedButton(
                                                            selected = selectedToolsLogSubTab == sub,
                                                            onClick = { viewModel.selectToolsLogSubTab(sub) },
                                                            shape = SegmentedButtonDefaults.itemShape(idx, ToolsLogSubTab.entries.size),
                                                            modifier = Modifier.testTag("tools_log_sub_${sub.name.lowercase()}")
                                                        ) {
                                                            Text(sub.labelJa, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }

                                                when (selectedToolsLogSubTab) {
                                                    ToolsLogSubTab.LOCAL_TOOLS -> {
                                                        LocalToolsScreen(
                                                            trip = trip,
                                                            onFeedback = { viewModel.showMessage(it) },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    ToolsLogSubTab.JOURNAL -> {
                                                        TravelJournalScreen(
                                                            trip = trip,
                                                            journalState = journalEntriesState,
                                                            onAddEntry = {
                                                                editingJournalEntry = null
                                                                showJournalEditor = true
                                                            },
                                                            onEditEntry = { entry ->
                                                                editingJournalEntry = entry
                                                                showJournalEditor = true
                                                            },
                                                            onDeleteEntry = { entry ->
                                                                viewModel.deleteJournalEntry(trip.id, entry.id)
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        MainTab.PARKS -> {
                                            CaliforniaParksScreen(
                                                trip = trip,
                                                parkPlansState = parkPlansState,
                                                onCycleSpotStatus = { spot, next ->
                                                    viewModel.setParkPlanStatus(trip.id, spot, next)
                                                },
                                                onAddSpotToTimeline = { spot ->
                                                    val targetDate = selectedTimelineDate ?: trip.startDate
                                                    val cat = when (spot.category) {
                                                        ParkSpotCategory.FOOD -> ScheduleCategory.FOOD
                                                        else -> ScheduleCategory.SIGHTSEEING
                                                    }
                                                    viewModel.addScheduleEvent(
                                                        tripId = trip.id,
                                                        date = targetDate,
                                                        startTime = "10:00",
                                                        endTime = null,
                                                        timeZoneMode = ScheduleTimeZoneMode.LOCAL,
                                                        title = spot.titleJa,
                                                        location = "${spot.parkId.englishName} (${spot.landJa})",
                                                        category = cat,
                                                        memo = "${spot.passTag} / ${spot.tipJa}".take(280)
                                                    )
                                                },
                                                onShowSpotOnMap = { spot ->
                                                    openCoordinatesInExternalMaps(
                                                        context = context,
                                                        lat = spot.lat,
                                                        lon = spot.lon,
                                                        label = "${spot.titleEn} (${spot.parkId.englishName})"
                                                    )
                                                },
                                                onShowParkOnMap = { park ->
                                                    openCoordinatesInExternalMaps(
                                                        context = context,
                                                        lat = park.lat,
                                                        lon = park.lon,
                                                        label = park.englishName
                                                    )
                                                },
                                                onAskAi = { prompt -> openAiChat(prompt) },
                                                onAddCaliforniaStarterBundle = {
                                                    viewModel.addCaliforniaStarterBundle(trip.id)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        MainTab.MANAGE -> {
                                            Column(modifier = Modifier.weight(1f)) {
                                                SingleChoiceSegmentedButtonRow(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                                ) {
                                                    ManageSubTab.entries.forEachIndexed { idx, sub ->
                                                        SegmentedButton(
                                                            selected = selectedManageSubTab == sub,
                                                            onClick = { viewModel.selectManageSubTab(sub) },
                                                            shape = SegmentedButtonDefaults.itemShape(idx, ManageSubTab.entries.size),
                                                            modifier = Modifier.testTag("manage_sub_${sub.name.lowercase()}")
                                                        ) {
                                                            Text(sub.labelJa, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }

                                                when (selectedManageSubTab) {
                                                    ManageSubTab.BUDGET -> {
                                                        BudgetScreen(
                                                            trip = trip,
                                                            expensesState = expensesState,
                                                            onOpenSettings = { showBudgetSettings = true },
                                                            onAddExpense = {
                                                                editingExpense = null
                                                                showExpenseEditor = true
                                                            },
                                                            onEditExpense = { expense ->
                                                                editingExpense = expense
                                                                showExpenseEditor = true
                                                            },
                                                            onDeleteExpense = { expense ->
                                                                viewModel.deleteExpense(trip.id, expense.id)
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    ManageSubTab.BOOKINGS -> {
                                                        BookingsScreen(
                                                            trip = trip,
                                                            bookingsState = bookingsState,
                                                            onAddBooking = {
                                                                editingBooking = null
                                                                bookingDefaultType = BookingType.FLIGHT
                                                                bookingDefaultDate = null
                                                                bookingDefaultEndDate = null
                                                                showBookingEditor = true
                                                            },
                                                            onEditBooking = { booking ->
                                                                editingBooking = booking
                                                                bookingDefaultType = booking.resolvedType
                                                                bookingDefaultDate = booking.date
                                                                bookingDefaultEndDate = booking.endDate
                                                                showBookingEditor = true
                                                            },
                                                            onDeleteBooking = { booking ->
                                                                viewModel.deleteBooking(trip.id, booking.id)
                                                            },
                                                            onCopiedCode = { msg -> viewModel.showMessage(msg) },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    ManageSubTab.PREP_GUIDE -> {
                                                        PrepTasksScreen(
                                                            trip = trip,
                                                            tasksState = prepTasksState,
                                                            guideItemsState = guideItemsState,
                                                            unpackedCount = unpackedCount,
                                                            onToggleTask = { task -> viewModel.togglePrepTask(trip.id, task) },
                                                            onEditTask = { task ->
                                                                editingPrepTask = task
                                                                showTaskEditor = true
                                                            },
                                                            onDeleteTask = { task -> viewModel.deletePrepTask(trip.id, task.id) },
                                                            onAddTask = {
                                                                editingPrepTask = null
                                                                showTaskEditor = true
                                                            },
                                                            onAddStarterTasks = { viewModel.addStarterPrepTasks(trip.id) },
                                                            onSaveTripNotes = { notes -> viewModel.updateTripNotes(trip.id, notes) },
                                                            onOpenAiGuide = { openAiGenerator(AiAssistantMode.GUIDE) },
                                                            onAddStarterCarryOnRules = { viewModel.addStarterCarryOnRules(trip.id) },
                                                            onAddGuideItem = { showGuideItemEditor = true },
                                                            onDeleteGuideItem = { item -> viewModel.deleteGuideItem(trip.id, item.id) },
                                                            onFeedback = { msg -> viewModel.showMessage(msg) },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Modal Bottom Sheets & Dialogs ---

    if (showTripSwitcher) {
        TripSwitcherSheet(
            trips = tripsList,
            activeTripId = activeTrip?.id,
            currentUserId = currentUserId,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            onSelectTrip = { viewModel.selectTrip(it.id) },
            onCreateTrip = {
                editingTrip = null
                showTripEditor = true
            },
            onEditTrip = { trip ->
                editingTrip = trip
                showTripEditor = true
            },
            onDeleteTrip = { trip -> viewModel.deleteTrip(trip) },
            onJoinByInviteCode = { code -> viewModel.joinTripByCode(code) },
            onSignOut = { signOutGoogle(credentialManager, scope) },
            onDismiss = { showTripSwitcher = false }
        )
    }

    if (showJoinByCodeDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinByCodeDialog = false },
            title = { Text("招待コードで旅行に参加") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "同行者から受け取った招待コードを入力すると、同じ旅行プランをリアルタイムで共有できます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { if (it.length <= 12) codeInput = it.uppercase() },
                        label = { Text("招待コード") },
                        placeholder = { Text("例：A2B4C6D8") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("welcome_join_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = codeInput.trim()
                        if (cleaned.isNotEmpty()) {
                            viewModel.joinTripByCode(cleaned) {
                                showJoinByCodeDialog = false
                            }
                        }
                    },
                    enabled = codeInput.trim().length >= 4,
                    modifier = Modifier.testTag("welcome_join_code_confirm")
                ) {
                    Text("参加する")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinByCodeDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showTripEditor) {
        TripEditorSheet(
            initialTrip = editingTrip,
            onDismiss = { showTripEditor = false },
            onSave = { title, dest, start, end, theme, tzId, currency, budgetJpy, notes, incPacking, incTasks ->
                val target = editingTrip
                if (target == null) {
                    viewModel.createTrip(
                        title = title,
                        destination = dest,
                        startDate = start,
                        endDate = end,
                        themeColor = theme,
                        timeZoneId = tzId,
                        currencyCode = currency,
                        budgetJpy = budgetJpy,
                        notes = notes,
                        includeStarterPacking = incPacking,
                        includeStarterTasks = incTasks,
                        onComplete = { showTripEditor = false }
                    )
                } else {
                    viewModel.updateTrip(
                        tripId = target.id,
                        title = title,
                        destination = dest,
                        startDate = start,
                        endDate = end,
                        themeColor = theme,
                        timeZoneId = tzId,
                        currencyCode = currency,
                        budgetJpy = budgetJpy,
                        notes = notes,
                        onComplete = { showTripEditor = false }
                    )
                }
            }
        )
    }

    val currentTrip = activeTrip
    if (showAiAssistant && currentTrip != null) {
        AiAssistantSheet(
            trip = currentTrip,
            initialMode = aiInitialMode,
            aiState = aiState,
            onGeneratePacking = { style, extra ->
                viewModel.generateAiPacking(currentTrip, style, extra)
            },
            onGenerateItinerary = { style, extra ->
                viewModel.generateAiItinerary(currentTrip, style, extra)
            },
            onGenerateGuide = {
                viewModel.generateAiLocalGuide(currentTrip)
            },
            onImportPacking = { selected ->
                viewModel.importAiPackingSuggestions(currentTrip.id, selected) {
                    showAiAssistant = false
                    viewModel.selectTab(MainTab.PACKING)
                }
            },
            onImportSchedule = { selected ->
                viewModel.importAiScheduleSuggestions(currentTrip.id, selected) {
                    showAiAssistant = false
                    viewModel.selectTab(MainTab.TIMELINE)
                }
            },
            onImportGuide = { selected ->
                viewModel.importAiGuideSuggestions(currentTrip.id, selected) {
                    showAiAssistant = false
                    viewModel.selectManageSubTab(ManageSubTab.PREP_GUIDE)
                    viewModel.selectTab(MainTab.MANAGE)
                }
            },
            onResetState = { viewModel.resetAiState() },
            onDismiss = { showAiAssistant = false }
        )
    }

    if (showTripSharing && currentTrip != null) {
        val exportSnapshot = remember(
            currentTrip,
            scheduleState,
            bookingsState,
            packingState,
            prepTasksState,
            parkPlansState,
            journalEntriesState,
            selectedTimelineDate
        ) {
            TripExportSnapshot(
                trip = currentTrip,
                scheduleEvents = (scheduleState as? UiState.Success)?.data.orEmpty(),
                bookings = (bookingsState as? UiState.Success)?.data.orEmpty(),
                packingItems = (packingState as? UiState.Success)?.data.orEmpty(),
                prepTasks = (prepTasksState as? UiState.Success)?.data.orEmpty(),
                parkPlans = (parkPlansState as? UiState.Success)?.data.orEmpty(),
                journalEntries = (journalEntriesState as? UiState.Success)?.data.orEmpty(),
                selectedDate = selectedTimelineDate
            )
        }
        TripSharingSheet(
            trip = currentTrip,
            currentUserId = currentUserId,
            currentUserDisplayName = userDisplayName,
            currentUserEmail = userEmail,
            memberPresence = memberPresence,
            exportSnapshot = exportSnapshot,
            onGenerateInviteCode = { viewModel.generateInviteCode(currentTrip) },
            onJoinByCode = { code ->
                viewModel.joinTripByCode(code) { showTripSharing = false }
            },
            onLeaveTrip = {
                viewModel.leaveSharedTrip(currentTrip) { showTripSharing = false }
            },
            onCopiedMessage = { msg -> viewModel.showMessage(msg) },
            onDismiss = { showTripSharing = false }
        )
    }

    if (showPackingEditor && currentTrip != null) {
        PackingItemEditorSheet(
            initialItem = editingPackingItem,
            memberSuggestions = memberSuggestions,
            onDismiss = { showPackingEditor = false },
            onSave = { name, category, quantity, essential, assigneeName, note ->
                val target = editingPackingItem
                if (target == null) {
                    viewModel.addPackingItem(
                        tripId = currentTrip.id,
                        name = name,
                        category = category,
                        quantity = quantity,
                        essential = essential,
                        assigneeName = assigneeName,
                        note = note,
                        onComplete = { showPackingEditor = false }
                    )
                } else {
                    viewModel.updatePackingItem(
                        tripId = currentTrip.id,
                        itemId = target.id,
                        name = name,
                        category = category,
                        quantity = quantity,
                        essential = essential,
                        assigneeName = assigneeName,
                        note = note,
                        onComplete = { showPackingEditor = false }
                    )
                }
            }
        )
    }

    if (showPackingPresets && currentTrip != null) {
        PackingPresetSheet(
            onDismiss = { showPackingPresets = false },
            onSelectPack = { pack ->
                showPackingPresets = false
                viewModel.addPackingPresetPack(currentTrip.id, pack)
            }
        )
    }

    if (showTimeZonePicker && currentTrip != null) {
        TimeZonePickerSheet(
            selectedTimeZoneId = currentTrip.resolvedTimeZoneId,
            referenceDateIso = currentTrip.startDate,
            onSelectTimeZone = { tzId -> viewModel.updateTripTimeZone(currentTrip.id, tzId) },
            onDismiss = { showTimeZonePicker = false }
        )
    }

    if (showScheduleEditor && currentTrip != null) {
        ScheduleEventEditorSheet(
            trip = currentTrip,
            initialEvent = editingScheduleEvent,
            defaultDate = scheduleDefaultDate.ifBlank { currentTrip.startDate },
            defaultTimeZoneMode = if (timelineClockView == TimelineClockView.JST) {
                ScheduleTimeZoneMode.JST
            } else {
                ScheduleTimeZoneMode.LOCAL
            },
            onDismiss = { showScheduleEditor = false },
            onSave = { date, startTime, endTime, timeZoneMode, title, location, category, memo ->
                val target = editingScheduleEvent
                if (target == null) {
                    viewModel.addScheduleEvent(
                        tripId = currentTrip.id,
                        date = date,
                        startTime = startTime,
                        endTime = endTime,
                        timeZoneMode = timeZoneMode,
                        title = title,
                        location = location,
                        category = category,
                        memo = memo,
                        onComplete = { showScheduleEditor = false }
                    )
                } else {
                    viewModel.updateScheduleEvent(
                        tripId = currentTrip.id,
                        eventId = target.id,
                        date = date,
                        startTime = startTime,
                        endTime = endTime,
                        timeZoneMode = timeZoneMode,
                        title = title,
                        location = location,
                        category = category,
                        memo = memo,
                        onComplete = { showScheduleEditor = false }
                    )
                }
            }
        )
    }

    if (showBudgetSettings && currentTrip != null) {
        BudgetSettingsSheet(
            trip = currentTrip,
            onSave = { currencyCode, rateToJpy, budgetJpy ->
                viewModel.updateTripBudgetSettings(currentTrip.id, currencyCode, rateToJpy, budgetJpy)
                showBudgetSettings = false
            },
            onDismiss = { showBudgetSettings = false }
        )
    }

    if (showExpenseEditor && currentTrip != null) {
        ExpenseEditorSheet(
            trip = currentTrip,
            initialExpense = editingExpense,
            memberSuggestions = memberSuggestions,
            onDismiss = { showExpenseEditor = false },
            onSave = { title, category, amount, currencyCode, amountJpy, paidBy, splitCount, date, memo ->
                val target = editingExpense
                if (target == null) {
                    viewModel.addExpense(
                        tripId = currentTrip.id,
                        title = title,
                        category = category,
                        amount = amount,
                        currencyCode = currencyCode,
                        amountJpy = amountJpy,
                        paidBy = paidBy,
                        splitCount = splitCount,
                        date = date,
                        memo = memo,
                        onComplete = { showExpenseEditor = false }
                    )
                } else {
                    viewModel.updateExpense(
                        tripId = currentTrip.id,
                        expenseId = target.id,
                        title = title,
                        category = category,
                        amount = amount,
                        currencyCode = currencyCode,
                        amountJpy = amountJpy,
                        paidBy = paidBy,
                        splitCount = splitCount,
                        date = date,
                        memo = memo,
                        onComplete = { showExpenseEditor = false }
                    )
                }
            }
        )
    }

    if (showBookingEditor && currentTrip != null) {
        BookingEditorSheet(
            trip = currentTrip,
            initialBooking = editingBooking,
            defaultType = bookingDefaultType,
            defaultDate = bookingDefaultDate,
            defaultEndDate = bookingDefaultEndDate,
            onDismiss = { showBookingEditor = false },
            onSave = { type, title, provider, code, date, time, endDate, location, seatOrRoom, memo, imagePath ->
                val target = editingBooking
                if (target == null) {
                    viewModel.addBooking(
                        tripId = currentTrip.id,
                        type = type,
                        title = title,
                        provider = provider,
                        confirmationCode = code,
                        date = date,
                        time = time,
                        endDate = endDate,
                        location = location,
                        seatOrRoom = seatOrRoom,
                        memo = memo,
                        localImagePath = imagePath,
                        onComplete = { showBookingEditor = false }
                    )
                } else {
                    viewModel.updateBooking(
                        tripId = currentTrip.id,
                        bookingId = target.id,
                        type = type,
                        title = title,
                        provider = provider,
                        confirmationCode = code,
                        date = date,
                        time = time,
                        endDate = endDate,
                        location = location,
                        seatOrRoom = seatOrRoom,
                        memo = memo,
                        localImagePath = imagePath,
                        onComplete = { showBookingEditor = false }
                    )
                }
            }
        )
    }

    if (showTaskEditor && currentTrip != null) {
        PrepTaskEditorSheet(
            initialTask = editingPrepTask,
            memberSuggestions = memberSuggestions,
            onDismiss = { showTaskEditor = false },
            onSave = { title, timing, assigneeName, note ->
                val target = editingPrepTask
                if (target == null) {
                    viewModel.addPrepTask(
                        tripId = currentTrip.id,
                        title = title,
                        timing = timing,
                        assigneeName = assigneeName,
                        note = note,
                        onComplete = { showTaskEditor = false }
                    )
                } else {
                    viewModel.updatePrepTask(
                        tripId = currentTrip.id,
                        taskId = target.id,
                        title = title,
                        timing = timing,
                        assigneeName = assigneeName,
                        note = note,
                        onComplete = { showTaskEditor = false }
                    )
                }
            }
        )
    }

    if (showGuideItemEditor && currentTrip != null) {
        GuideItemEditorSheet(
            onDismiss = { showGuideItemEditor = false },
            onSave = { kind, title, content, pronunciation, phoneNumber ->
                viewModel.addGuideItem(
                    tripId = currentTrip.id,
                    kind = kind,
                    title = title,
                    content = content,
                    pronunciation = pronunciation,
                    phoneNumber = phoneNumber,
                    onComplete = { showGuideItemEditor = false }
                )
            }
        )
    }

    if (showJournalEditor && currentTrip != null) {
        JournalEntryEditorSheet(
            trip = currentTrip,
            initialEntry = editingJournalEntry,
            defaultAuthorName = userDisplayName?.takeIf { it.isNotBlank() } ?: "",
            onDismiss = { showJournalEditor = false },
            onSave = { date, title, location, rating, mood, content, localImagePath, authorName ->
                val target = editingJournalEntry
                if (target == null) {
                    viewModel.addJournalEntry(
                        tripId = currentTrip.id,
                        date = date,
                        title = title,
                        location = location,
                        rating = rating,
                        mood = mood,
                        content = content,
                        localImagePath = localImagePath,
                        authorName = authorName,
                        onComplete = { showJournalEditor = false }
                    )
                } else {
                    viewModel.updateJournalEntry(
                        tripId = currentTrip.id,
                        entryId = target.id,
                        date = date,
                        title = title,
                        location = location,
                        rating = rating,
                        mood = mood,
                        content = content,
                        localImagePath = localImagePath,
                        authorName = authorName,
                        onComplete = { showJournalEditor = false }
                    )
                }
            }
        )
    }
}

@Composable
private fun TripBoardingHeader(
    trip: Trip,
    tripCount: Int,
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    memberPresence: List<MemberPresence>,
    onOpenSwitcher: () -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenSharing: () -> Unit,
    onEditTrip: () -> Unit,
    onOpenTimeZonePicker: () -> Unit
) {
    val accent = trip.resolvedTheme.accent
    val countdown = remember(trip.startDate, trip.endDate) {
        TravelDateUtils.countdownBadgeText(trip.startDate, trip.endDate)
    }
    val periodText = remember(trip.startDate, trip.endDate) {
        TravelDateUtils.formatTripPeriod(trip.startDate, trip.endDate)
    }
    val presenceByUid = remember(memberPresence) {
        memberPresence.associateBy { it.uid.ifBlank { it.id } }
    }

    Surface(
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
        color = accent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent,
                            accent.copy(alpha = 0.82f)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Countdown pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.2f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FlightTakeoff,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = countdown,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = OutfitDisplayFamily,
                                    color = Color.White
                                )
                            }
                        }

                        // Prominent AI Consultation Pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onOpenAiChat)
                                .testTag("header_ai_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = stringResource(R.string.cd_ai_assistant),
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "AI相談",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenSharing,
                            modifier = Modifier.testTag("header_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = stringResource(R.string.cd_share_trip),
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = onEditTrip,
                            modifier = Modifier.testTag("header_edit_trip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit_trip),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSwitcher,
                            modifier = Modifier.testTag("header_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = stringResource(R.string.cd_account_menu),
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // Tappable Trip Title switcher
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSwitcher)
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                        .testTag("header_trip_switcher"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = trip.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_switch_trip),
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(22.dp)
                    )
                    if (tripCount > 1) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "$tripCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (trip.isShared) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "${trip.memberUids.size}人共有",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = trip.destination,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = periodText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(8.dp))
                // Shared members & live login/online status bar (tappable to open sharing/members sheet)
                val onlineCount = trip.memberUids.count { uid ->
                    uid == currentUserId || presenceByUid[uid]?.isActiveNow() == true
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSharing)
                        .testTag("header_shared_members_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = "共有メンバーとログイン状況",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (trip.isShared) {
                                "共有${trip.memberUids.size}名・接続中${onlineCount}名"
                            } else {
                                "ログイン中"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        trip.memberUids.forEach { uid ->
                            val presence = presenceByUid[uid]
                            val isMe = uid == currentUserId
                            val isOnline = isMe || presence?.isActiveNow() == true
                            val rawName = presence?.displayName?.takeIf { it.isNotBlank() }
                                ?: trip.memberNames[uid]?.takeIf { it.isNotBlank() }
                                ?: if (isMe) (userDisplayName?.takeIf { it.isNotBlank() } ?: userEmail?.substringBefore('@') ?: "あなた") else "メンバー"
                            val platformSuffix = when {
                                presence != null -> when (presence.resolvedPlatform) {
                                    PresencePlatform.ANDROID -> "Android"
                                    PresencePlatform.WEB_IOS -> "iPhone"
                                    PresencePlatform.WEB -> "Web"
                                }
                                isMe -> "Android"
                                else -> ""
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isOnline) Color.White.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.18f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isOnline) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.45f)
                                            )
                                    )
                                    Text(
                                        text = buildString {
                                            append(rawName)
                                            if (isMe) append("(自分)")
                                            if (platformSuffix.isNotBlank()) {
                                                append("・")
                                                append(platformSuffix)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                DualClockHeaderStrip(
                    timeZoneId = trip.resolvedTimeZoneId,
                    referenceDateIso = trip.startDate,
                    onClickChangeTimeZone = onOpenTimeZonePicker
                )
            }
        }
    }
}

@Composable
private fun NoTripsWelcomeView(
    onCreateTrip: () -> Unit,
    onJoinByCode: () -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenAccount: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(
                onClick = onOpenAccount,
                modifier = Modifier.testTag("empty_account_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(R.string.cd_account_menu)
                )
            }
        }

        Spacer(Modifier.weight(0.4f))

        Image(
            painter = painterResource(id = R.drawable.img_hero_travel_1797870970409),
            contentDescription = stringResource(R.string.cd_hero_travel),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(MaterialTheme.shapes.extraLarge)
        )

        Spacer(Modifier.height(22.dp))

        Text(
            text = stringResource(R.string.empty_trips_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_trips_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))

        Button(
            onClick = onCreateTrip,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("create_first_trip_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.empty_trips_cta),
                style = MaterialTheme.typography.titleSmall
            )
        }

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = onOpenAiChat,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("welcome_ai_chat_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "まずはAIに旅行を相談する",
                style = MaterialTheme.typography.titleSmall
            )
        }

        Spacer(Modifier.height(10.dp))

        TextButton(
            onClick = onJoinByCode,
            modifier = Modifier.testTag("welcome_join_trip_button")
        ) {
            Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("招待コードで共有旅行に参加")
        }

        Spacer(Modifier.weight(1f))
    }
}

private fun MainTab.icon(selected: Boolean) = when (this) {
    MainTab.PACKING -> if (selected) Icons.Rounded.Checklist else Icons.Outlined.Checklist
    MainTab.TIMELINE -> if (selected) Icons.Rounded.Schedule else Icons.Outlined.Schedule
    MainTab.MANAGE -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    MainTab.TOOLS_LOG -> if (selected) Icons.Rounded.AutoStories else Icons.Outlined.AutoStories
    MainTab.PARKS -> if (selected) Icons.Rounded.Attractions else Icons.Outlined.Attractions
}

private fun openCoordinatesInExternalMaps(
    context: Context,
    lat: Double,
    lon: Double,
    label: String
) {
    val coords = String.format(Locale.US, "%.6f,%.6f", lat, lon)
    val geoUri = Uri.parse("geo:$coords?q=$coords(${Uri.encode(label)})")
    val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
    try {
        context.startActivity(geoIntent)
    } catch (_: ActivityNotFoundException) {
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$coords")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "地図アプリを開けませんでした", Toast.LENGTH_SHORT).show()
        }
    }
}
