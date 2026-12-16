package com.niranjan.ninety.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import com.niranjan.ninety.ui.designsystem.*
import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import com.niranjan.ninety.ui.designsystem.GhostButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.niranjan.ninety.R
import com.niranjan.ninety.ui.calendar.CalendarScreen
import com.niranjan.ninety.ui.courses.CourseDetailScreen
import com.niranjan.ninety.ui.courses.CoursesScreen
import com.niranjan.ninety.ui.day.DayScreen
import com.niranjan.ninety.ui.designsystem.ActionIcon
import com.niranjan.ninety.ui.designsystem.EmptyState
import com.niranjan.ninety.ui.designsystem.NinetySnackbarHost
import com.niranjan.ninety.ui.settings.SemesterScreen
import com.niranjan.ninety.ui.settings.SettingsScreen
import com.niranjan.ninety.ui.setup.SetupScreen
import com.niranjan.ninety.ui.setup.SetupViewModel
import com.niranjan.ninety.ui.timetable.TimetableExitHandler
import com.niranjan.ninety.ui.timetable.TimetableScreen
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private const val ROUTE_TODAY = "today"
private const val ROUTE_DAY = "day/{date}?origin={origin}"
private const val ROUTE_COURSES = "courses"
private const val ROUTE_CALENDAR = "calendar"
private const val ROUTE_COURSE = "courses/detail/{courseId}"
private const val ROUTE_SEMESTER = "settings/semester/{semesterId}"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_TIMETABLE = "timetable?origin={origin}"

internal val LocalCollegeZone = compositionLocalOf { ZoneId.systemDefault() }
private fun <T> slideTiming() = tween<T>(durationMillis = Motion.page, easing = Motion.standard)

private fun dayRoute(date: LocalDate, origin: String) =
    "day/$date?origin=$origin"

private val NavBackStackEntry.isDatedDay: Boolean
    get() = destination.route == ROUTE_DAY

private data class Tab(val route: String, @StringRes val label: Int, val tag: String)
private val TABS = listOf(
    Tab(ROUTE_TODAY, R.string.today, "tab_today"),
    Tab(ROUTE_COURSES, R.string.courses, "tab_courses"),
    Tab(ROUTE_CALENDAR, R.string.calendar, "tab_calendar"),
    Tab(ROUTE_SETTINGS, R.string.settings, "tab_settings"),
)

@Composable
fun NinetyApp(appModel: AppViewModel) {
    val state by appModel.appState.collectAsStateWithLifecycle()
    val showSetup by appModel.showSetup.collectAsStateWithLifecycle()
    val setupNonce by appModel.setupNonce.collectAsStateWithLifecycle()
    when {
        !state.loaded -> LoadingScaffold()
        state.needsSetup || showSetup -> {
            val setupModel = ninetyViewModel<SetupViewModel>(key = "setup-$setupNonce") {
                SetupViewModel(it.repository, it.database, it.clock, it.reminders::reconcile) { message ->
                    appModel.messages.value = message
                }
            }
            SetupScreen(setupModel, currentSemester = state.activeSemester, settings = state.settings, onSaved = appModel::closeSetup,
                onCancel = if (showSetup && !state.needsSetup) appModel::closeSetup else null)
        }
        // Saved back stacks from the five-tab graph contain routes that no longer exist.
        else -> key("four-tab-navigation") { MainScaffold(appModel) }
    }
}

@Composable
private fun LoadingScaffold() {
    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(Metrics.gap24).testTag("overview_loading"), strokeWidth = Metrics.focusWidth)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(appModel: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val pager = rememberPagerState { TABS.size }
    val selectedTab = pager.currentPage
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current
    val viewed by appModel.viewedSemester.collectAsStateWithLifecycle()
    val appState by appModel.appState.collectAsStateWithLifecycle()
    val activeSemester = appState.activeSemester
    val browsingOtherSemester = viewed != null && viewed?.entity?.id != activeSemester?.entity?.id
    val archived = viewed?.entity?.archived == true
    val undoable by appModel.undoable.collectAsStateWithLifecycle()
    val appMessage by appModel.messages.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val semesterId = viewed?.let { UUID.fromString(it.entity.id) }
    val semesterStart = viewed?.entity?.startDay?.let(LocalDate::ofEpochDay)
    val collegeZone = viewed?.let { ZoneId.of(it.entity.collegeZone) } ?: ZoneId.systemDefault()
    var today by remember(collegeZone) { mutableStateOf(LocalDate.now(collegeZone)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now(collegeZone) }
    LaunchedEffect(collegeZone) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            today = LocalDate.now(collegeZone)
        }
    }
    LaunchedEffect(semesterId, today) { appModel.refreshDays() }

    LaunchedEffect(appMessage) { appMessage?.let { snackbar.showSnackbar(it); appModel.dismissMessage() } }
    val undoLabel = stringResource(R.string.undo)
    val undoMessage = undoable?.let { displayMessage(it.label) }
    LaunchedEffect(undoable?.batchId) {
        val action = undoable ?: return@LaunchedEffect
        if (action.createdAt < appModel.sessionStartedAt) return@LaunchedEffect
        val result = snackbar.showSnackbar(undoMessage ?: action.label, actionLabel = undoLabel,
            duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) appModel.undo(action.batchId)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expanded = maxWidth >= Metrics.expandedWidth
        val editorMotion = remember { com.niranjan.ninety.ui.designsystem.BackMotion() }
        var timetableExit by remember { mutableStateOf<TimetableExitHandler?>(null) }
        fun leaveCurrentScreen(navigate: () -> Unit) {
            val confirmExit = timetableExit
            if (currentRoute == ROUTE_TIMETABLE && confirmExit != null) confirmExit(navigate)
            else navigate()
        }
        var todayReset by rememberSaveable { mutableIntStateOf(0) }
        val reselect = remember {
            TABS.map { kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        }
        val selectTab: (Tab) -> Unit = { tab ->
            val target = TABS.indexOf(tab)
            leaveCurrentScreen {
                val atRoot = nav.currentDestination?.route == ROUTE_TODAY
                if (!atRoot) nav.popBackStack(ROUTE_TODAY, inclusive = false)
                if (target == pager.currentPage && !pager.isScrollInProgress) {
                    if (atRoot) reselect[target].tryEmit(Unit)
                    if (target == 0) todayReset++
                } else {
                    scope.launch {
                        if (reduced) pager.scrollToPage(target)
                        else pager.animateScrollToPage(target,
                            animationSpec = tween(Motion.slow, easing = Motion.standard))
                    }
                }
            }
        }
        fun switchViewedSemester(id: UUID?, openSemesterSettings: Boolean = false) {
            appModel.viewSemester(id?.takeUnless { it == appState.activeSemesterId })
            pager.requestScrollToPage(if (openSemesterSettings) TABS.lastIndex else 0)
            nav.popBackStack(ROUTE_TODAY, inclusive = false)
        }
        val openSettings = { selectTab(TABS.last()) }
        fun openTimetable(origin: String) { nav.navigate("timetable?origin=$origin") }
        val title = when (currentRoute) {
            ROUTE_SEMESTER -> R.string.semester
            ROUTE_TIMETABLE -> R.string.timetable
            else -> if (backStack?.isDatedDay == true) R.string.day else R.string.today
        }
        val service = LocalHaptics.current
        CompositionLocalProvider(LocalCollegeZone provides collegeZone) {
        Scaffold(
            snackbarHost = { NinetySnackbarHost(snackbar) },
            topBar = {
                Column(Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets(top = SpaceTokens.screenTop))).padding(horizontal = SpaceTokens.screenX)) {
                    if (backStack?.isDatedDay == true || currentRoute in listOf(ROUTE_TIMETABLE, ROUTE_SEMESTER)) {
                        Row(Modifier.fillMaxWidth().padding(vertical = Metrics.gap12), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                            ActionIcon(R.drawable.ic_back, stringResource(R.string.back), {
                                if (currentRoute == ROUTE_TIMETABLE && timetableExit != null) timetableExit?.invoke {}
                                else nav.popBackStack()
                            })
                            Text(stringResource(title), style = TypeTokens.title, modifier = Modifier.semantics { heading() })
                        }
                    }
                    if (browsingOtherSemester) {
                        val name = viewed?.entity?.name.orEmpty()
                        val activeName = activeSemester?.entity?.name
                        val message = if (activeName != null) {
                            stringResource(R.string.viewing_semester_back_to_active, name, activeName)
                        } else stringResource(R.string.viewing_semester_back_to_settings, name)
                        GhostButton(
                            onClick = { leaveCurrentScreen { switchViewedSemester(null, activeName == null) } },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Metrics.target).testTag("exit_browsed_semester"),
                        ) {
                            Text(message, textAlign = TextAlign.Center)
                        }
                    }
                }
            },
            bottomBar = { if (!expanded) SlidingTabBar(pager, selectTab) },
        ) { padding ->
            // Let each scroll container put the measured bar clearance after its last item.
            val direction = LocalLayoutDirection.current
            val inset = padding.calculateBottomPadding()
            CompositionLocalProvider(LocalIslandInset provides if (expanded) Metrics.zero else inset) {
            Row(Modifier.fillMaxSize().padding(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(direction),
                bottom = if (expanded) inset else Metrics.zero,
            )) {
                if (expanded) NavigationRail(containerColor = MaterialTheme.colorScheme.background) {
                    TABS.forEachIndexed { index, tab ->
                        val label = stringResource(tab.label)
                        NavigationRailItem(selected = selectedTab == index, onClick = { if (selectedTab != index) service.play(Haptic.NavSelect); selectTab(tab) },
                            modifier = Modifier.testTag(tab.tag).semantics { contentDescription = label },
                            icon = { Icon(painterResource(tabIcon(tab.tag)), null, Modifier.size(Metrics.gap22)) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                            ))
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    val distance = with(LocalDensity.current) { Metrics.travel.roundToPx() }
                    NavHost(nav, startDestination = ROUTE_TODAY, modifier = Modifier.fillMaxSize().widthIn(max = Metrics.pageMax).clipToBounds(),
                        enterTransition = {
                            val fade = androidx.compose.animation.fadeIn(tween(Motion.page, easing = Motion.decelerate))
                            if (reduced) fade else fade + androidx.compose.animation.slideInHorizontally(slideTiming()) { distance }
                        },
                        exitTransition = { androidx.compose.animation.fadeOut(tween(Motion.instant)) },
                        predictivePopEnterTransition = { _ ->
                            if (reduced) androidx.compose.animation.EnterTransition.None
                            else androidx.compose.animation.fadeIn(
                                tween(Motion.page, easing = androidx.compose.animation.core.LinearEasing),
                                initialAlpha = .45f)
                        },
                        predictivePopExitTransition = { edge ->
                            if (reduced) androidx.compose.animation.ExitTransition.None
                            else androidx.compose.animation.slideOutHorizontally(
                                tween(Motion.page, easing = androidx.compose.animation.core.LinearEasing)
                            ) { width -> if (edge == androidx.activity.BackEventCompat.EDGE_RIGHT) -width else width }
                        },
                        popEnterTransition = { androidx.compose.animation.fadeIn(tween(Motion.page)) },
                        popExitTransition = {
                            val fade = androidx.compose.animation.fadeOut(tween(Motion.fast))
                            if (reduced) fade else fade + androidx.compose.animation.slideOutHorizontally(slideTiming()) { distance }
                        },
                    ) {
                        composable(ROUTE_TODAY) {
                            HorizontalPager(
                                state = pager,
                                modifier = Modifier.fillMaxSize().background(LocalPalette.current.bg).testTag("main_pager"),
                                key = { TABS[it].route },
                                overscrollEffect = null,
                            ) { page ->
                                CompositionLocalProvider(LocalTabReselect provides reselect[page]) {
                                    when (TABS[page].route) {
                                        ROUTE_TODAY -> SemesterContent(semesterId, openSettings) { id ->
                                            DayScreen(id, null, today, snackbar = snackbar, onEditTimetable = { openTimetable(ROUTE_TODAY) },
                                                archived = archived, semesterStart = requireNotNull(semesterStart), resetToToday = todayReset)
                                        }
                                        ROUTE_COURSES -> SemesterContent(semesterId, openSettings) { id ->
                                            CoursesScreen(id, today, snackbar,
                                                onEditTimetable = { openTimetable(ROUTE_COURSES) },
                                                onOpenCourse = { nav.navigate("courses/detail/$it") })
                                        }
                                        ROUTE_CALENDAR -> SemesterContent(semesterId, openSettings) { id ->
                                            CalendarScreen(id, requireNotNull(semesterStart), today,
                                                onTimetable = { openTimetable(ROUTE_CALENDAR) },
                                                onOpenDay = { nav.navigate(dayRoute(it, ROUTE_CALENDAR)) })
                                        }
                                        ROUTE_SETTINGS -> Column(Modifier.fillMaxSize().background(LocalPalette.current.bg)) {
                                            Text(stringResource(R.string.settings), style = TypeTokens.title,
                                                modifier = Modifier.padding(horizontal = SpaceTokens.screenX, vertical = Metrics.gap12)
                                                    .semantics { heading() })
                                            SettingsScreen(snackbar, appModel.updates,
                                                onNewSemester = { appModel.viewSemester(null); appModel.openSetup() },
                                                onOpenSemester = { nav.navigate("settings/semester/$it") })
                                        }
                                    }
                                }
                            }
                        }
                        composable(ROUTE_DAY, arguments = listOf(
                            navArgument("date") { type = NavType.StringType },
                            navArgument("origin") { type = NavType.StringType; nullable = true; defaultValue = null },
                        )) { entry ->
                            val initialDate = LocalDate.parse(requireNotNull(entry.arguments?.getString("date")))
                            val origin = entry.arguments?.getString("origin") ?: ROUTE_TODAY
                            SemesterContent(semesterId, openSettings) { id ->
                                DayScreen(id, initialDate, today, snackbar = snackbar, onEditTimetable = { openTimetable(origin) },
                                    archived = archived,
                                    semesterStart = requireNotNull(semesterStart))
                            }
                        }
                        composable(ROUTE_COURSE) { entry ->
                            val courseId = requireNotNull(entry.arguments?.getString("courseId"))
                            SemesterContent(semesterId, openSettings) { id ->
                                CourseDetailScreen(id, courseId, today, snackbar, onBack = { nav.popBackStack() },
                                    onOpenDay = { nav.navigate(dayRoute(it, ROUTE_COURSES)) })
                            }
                        }
                        composable(ROUTE_SEMESTER) { entry ->
                            val id = UUID.fromString(requireNotNull(entry.arguments?.getString("semesterId")))
                            Box(Modifier.fillMaxSize().background(LocalPalette.current.bg)) {
                                SemesterScreen(id, snackbar, onViewSemester = { switchViewedSemester(id) },
                                    onActiveChanged = { appModel.viewSemester(null) },
                                    onDeleted = { nav.popBackStack(ROUTE_TODAY, inclusive = false) })
                            }
                        }
                        composable(ROUTE_TIMETABLE, arguments = listOf(
                            navArgument("origin") { type = NavType.StringType; defaultValue = ROUTE_COURSES },
                        )) {
                            SemesterContent(semesterId, openSettings) { id ->
                                TimetableScreen(id, requireNotNull(semesterStart), today, snackbar, modifier = Modifier.backLayer(editorMotion),
                                    registerExitHandler = { timetableExit = it })
                            }
                        }
                    }
                }
            }
        }
        }
        if (currentRoute == ROUTE_TODAY) PagerBack(pager, reduced)
        // Register after the host has opened the timetable so the editor handles Back first.
        if (currentRoute == ROUTE_TIMETABLE && timetableExit != null) {
            editorMotion.Handle { timetableExit?.invoke {} }
        }
    }
}

}

/** Back from a main tab returns to Today. The first tab leaves Back to Android. */
@Composable
private fun PagerBack(pager: PagerState, reduced: Boolean) {
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = pager.settledPage != 0) { events ->
        val start = pager.settledPage
        try {
            // A single scroll keeps settledPage stable until the gesture finishes.
            pager.scroll {
                events.collect { event ->
                    if (!reduced) {
                        val position = pager.currentPage + pager.currentPageOffsetFraction
                        val target = start * (1f - event.progress)
                        scrollBy((target - position) * pager.layoutInfo.pageSize)
                    }
                }
            }
            if (reduced) pager.scrollToPage(0)
            else pager.animateScrollToPage(0, animationSpec = tween(Motion.page, easing = Motion.standard))
        } catch (cancelled: CancellationException) {
            if (!reduced) scope.launch { pager.animateScrollToPage(start) }
            throw cancelled
        }
    }
}

@Composable
private fun SlidingTabBar(pager: PagerState, onSelect: (Tab) -> Unit) {
    val bg = LocalPalette.current.bg
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(
        0f to bg.copy(alpha = 0f), .65f to bg.copy(alpha = .55f), 1f to bg,
    )), contentAlignment = Alignment.Center) {
        Segments(TABS.map { stringResource(it.label) }, pager.currentPage,
            Modifier.navigationBarsPadding().widthIn(max = Metrics.pageMax)
                .padding(horizontal = SpaceTokens.screenX, vertical = SpaceTokens.screenBottom),
            TABS.map { tabIcon(it.tag) }, TABS.map { it.tag },
            pagePosition = { pager.currentPage + pager.currentPageOffsetFraction }) { onSelect(TABS[it]) }
    }
}

private fun tabIcon(tag: String): Int = when (tag) {
    "tab_today" -> R.drawable.ic_today
    "tab_courses" -> R.drawable.ic_courses
    "tab_calendar" -> R.drawable.ic_calendar
    else -> R.drawable.ic_settings
}

@Composable
private fun SemesterContent(semesterId: UUID?, onOpenSettings: () -> Unit,
    content: @Composable (UUID) -> Unit) {
    // Each destination paints its own background while two routes are on screen.
    Box(Modifier.fillMaxSize().background(LocalPalette.current.bg)) {
        if (semesterId == null) {
            Box(Modifier.fillMaxSize().padding(Metrics.gap24), contentAlignment = Alignment.Center) {
                EmptyState(stringResource(R.string.no_current_semester),
                    actionLabel = stringResource(R.string.open_settings), onAction = onOpenSettings)
            }
        } else content(semesterId)
    }
}
