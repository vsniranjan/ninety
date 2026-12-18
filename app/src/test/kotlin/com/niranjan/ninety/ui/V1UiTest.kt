package com.niranjan.ninety.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.niranjan.ninety.ui.designsystem.NinetyTheme
import com.niranjan.ninety.ui.designsystem.LocalReducedMotion
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.niranjan.ninety.AppContainer
import com.niranjan.ninety.MainActivity
import com.niranjan.ninety.NinetyApplication
import com.niranjan.ninety.data.*
import com.niranjan.ninety.domain.AttendanceOutcome
import com.niranjan.ninety.domain.CourseType
import com.niranjan.ninety.domain.WeekTemplate
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** No production database is opened by these UI regressions. */
class V1UiApplication : NinetyApplication() {
    override val container by lazy {
        AppContainer(this, Room.inMemoryDatabaseBuilder(this, NinetyDatabase::class.java)
            .addCallback(NinetyDatabase.integrityCallback).allowMainThreadQueries().build())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = V1UiApplication::class, qualifiers = "w393dp-h873dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class V1UiTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private val testName = TestName()
    private val app get() = ApplicationProvider.getApplicationContext<V1UiApplication>()
    private val repo get() = app.container.repository
    private lateinit var semesterId: UUID
    private lateinit var labId: UUID
    private lateinit var openingCourseId: UUID
    private val today = LocalDate.now()
    private val oldest = today.minusDays(28).let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }

    private val fixture = object : ExternalResource() {
        override fun before() = runBlocking {
            if (testName.methodName == "firstLaunchCreatesSemester") return@runBlocking
            if (testName.methodName in listOf("homeScheduleInBothThemes", "floatingNavigationClearsLastCard")) {
                val courses = listOf("FLAT", "Operating Systems", "Graph Theory", "ML", "DBMS", "ESMS")
                    .map { CourseSetup(input = CourseInput(it, CourseType.THEORY)) }
                semesterId = repo.createSemester(SemesterSetup("Sem 4", today, ZoneId.systemDefault().id,
                    courses, WeekTemplate(mapOf(today.dayOfWeek to courses.mapIndexed { index, course ->
                        index + 1 to course.courseId
                    }.toMap()))))
                repo.ensureMaterialized(semesterId)
                return@runBlocking
            }
            val theory = CourseSetup(input = CourseInput("Operating Systems", CourseType.THEORY))
            val lab = CourseSetup(input = CourseInput("Networks Lab", CourseType.LAB))
            labId = lab.courseId
            val start = when (testName.methodName) {
                "backlogOpensOldestDayAndListsAllDates" -> oldest
                "openingDutyLeaveIsIncludedInCourseTotals", "yesterdayCanBeMarkedPresentInTwoActions",
                "calendarAttendanceStaysInSheetAndKeepsExistingMarks", "redesignScreensAndRepeatTap" -> today.minusDays(1)
                else -> today
            }
            semesterId = repo.createSemester(SemesterSetup("V1 UI fixture", start, ZoneId.systemDefault().id,
                listOf(theory, lab), WeekTemplate(DayOfWeek.entries.take(5).associateWith {
                    mapOf(1 to theory.courseId, 3 to labId, 4 to labId, 5 to labId)
                })))
            repo.ensureMaterialized(semesterId)
            // Use a copied weekday when a developer runs the tests on a weekend.
            if (today.dayOfWeek.value > 5) repo.copyWeekday(semesterId, today, DayOfWeek.MONDAY)
            if (testName.methodName in listOf("yesterdayCanBeMarkedPresentInTwoActions",
                    "calendarAttendanceStaysInSheetAndKeepsExistingMarks")) {
                val yesterday = today.minusDays(1)
                if (yesterday.dayOfWeek.value > 5) repo.copyWeekday(semesterId, yesterday, DayOfWeek.MONDAY)
            }
            val ids = repo.observeDay(semesterId, today).first().groups.flatMap { it.cells }
                .mapNotNull { it.session }.filter { it.courseId == labId }.map { it.id }
            if (testName.methodName !in listOf("todayKeepsPeriodsVisibleAndEditableAfterBulkLogging",
                    "twoOfThreeLabPeriodsCanBeMarkedInThreeActionsWithoutADialog",
                    "bulkDutyLeaveFromDayConfirmsReplacement")) {
                repo.markDutyLeave(semesterId, ids)
            }
            if (testName.methodName == "openingDutyLeaveIsIncludedInCourseTotals") {
                openingCourseId = UUID.randomUUID()
                repo.addCourse(semesterId, CourseSetup(openingCourseId, CourseInput("Databases", CourseType.THEORY)))
                app.container.database.setupDao().updateBalance(openingCourseId.toString(), today.toEpochDay(), 10, 8, 1)
            }
            if (testName.methodName == "browsedSemesterBannerPersistsAcrossTabsAndExitsInOneTap") {
                repo.setSemesterCompleted(semesterId, true)
                repo.createSemester(SemesterSetup("Current semester", today, ZoneId.systemDefault().id,
                    listOf(CourseSetup(input = CourseInput("Databases", CourseType.THEORY))), WeekTemplate()))
            }
        }
        override fun after() { app.container.database.close() }
    }
    @get:Rule val rules: RuleChain = RuleChain.outerRule(testName).around(fixture).around(compose)

    @Test fun todayKeepsPeriodsVisibleAndEditableAfterBulkLogging(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("mark_all") }
        compose.onNodeWithContentDescription("Mark all present").assertIsDisplayed()
        for (label in listOf("Today", "Courses", "Calendar", "Settings")) {
            compose.onNode(hasTestTag("tab_${label.lowercase()}") and hasText(label)).assertIsDisplayed()
        }
        compose.onNodeWithTag("group_leave").assertDoesNotExist()
        capture("today-ready")

        val lab = repo.observeDay(semesterId, today).first().groups.single { it.grouped }
        val first = lab.cells.first().session!!
        compose.onNodeWithTag("group_periods_${first.id}").performScrollTo().performClick()
        compose.onNodeWithTag("period_${first.id}_absent").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("period_${first.id}_absent") and isSelected())
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("mark_all").assertTextEquals("Mark all present")
        compose.onNodeWithText("Undo").assertDoesNotExist()
        compose.onNodeWithTag("mark_all").performScrollTo().performClick()
        compose.waitUntil(10_000) { exists("day_complete") }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Marked 3 periods present").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("All 4 marked · 3 present · 1 absent").assertDoesNotExist()
        compose.onNodeWithTag("mark_all").assertDoesNotExist()
        compose.onNodeWithText("Networks Lab").assertExists()
        compose.onNodeWithTag("period_${first.id}_absent").assertIsSelected()
        val expandLab = compose.onNodeWithTag("group_periods_${first.id}")
        expandLab.performScrollTo().performClick()
        compose.onNodeWithContentDescription("P3, Absent").assertExists()
        compose.onNodeWithContentDescription("P4, Present").assertExists()
        val completed = repo.observeDay(semesterId, today).first()
        assertEquals(4, completed.recorded)
        assertEquals(AttendanceOutcome.ABSENT, completed.groups.single { it.grouped }.cells.first().session!!.outcome)
        capture("today-complete")

        expandLab.performScrollTo().performClick()
        compose.onNodeWithTag("period_${first.id}_present").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("period_${first.id}_present") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Marked 3 periods present").assertExists()
        compose.onNodeWithTag("period_${first.id}").performScrollTo().performClick()
        capture("period-actions-sheet", compose.onNode(isDialog()))
        compose.onNodeWithText("Clear mark").performClick()
        compose.waitUntil(10_000) { exists("mark_all") }
        compose.onNodeWithText("All 4 marked · 3 present · 1 absent").assertDoesNotExist()
    }

    @Test fun yesterdayCanBeMarkedPresentInTwoActions(): Unit = runBlocking {
        val yesterday = today.minusDays(1)
        compose.waitUntil(15_000) { exists("previous_day") }
        compose.onNodeWithTag("previous_day").performClick()
        waitForDay(yesterday)
        compose.onNode(hasTestTag("mark_all") and hasContentDescription("Mark all present"))
            .performScrollTo().performClick()
        compose.waitUntil(10_000) { exists("day_complete") }
        val completed = repo.observeDay(semesterId, yesterday).first()
        assertEquals(4, completed.recorded)
        assertTrue(completed.groups.flatMap { it.cells }.mapNotNull { it.session }
            .all { it.outcome == AttendanceOutcome.PRESENT })
    }

    @Test fun twoOfThreeLabPeriodsCanBeMarkedInThreeActionsWithoutADialog(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("group_present") }
        val first = repo.observeDay(semesterId, today).first().groups.single { it.grouped }
            .cells.first().session!!
        compose.onNodeWithTag("group_periods_${first.id}").performScrollTo().performClick()
        compose.onNodeWithTag("period_${first.id}_absent").performScrollTo().performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Remaining periods").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("group_present").performScrollTo().performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.waitUntil(10_000) { !exists("group_present") }
        val outcomes = repo.observeDay(semesterId, today).first().groups.single { it.grouped }
            .cells.map { it.session?.outcome }
        assertEquals(listOf(AttendanceOutcome.ABSENT, AttendanceOutcome.PRESENT, AttendanceOutcome.PRESENT), outcomes)
    }

    @Test fun dutyLeaveCanBeMarkedDirectlyAndCorrectedFromCalendar(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("day_title") }
        val theory = repo.observeDay(semesterId, today).first().groups.flatMap { it.cells }
            .mapNotNull { it.session }.single { it.courseId != labId }
        val periodActions = "period_${theory.id}"
        compose.onNodeWithTag(periodActions).performScrollTo().performClick()
        compose.onNodeWithTag("action_duty_leave").performClick()
        compose.waitUntil(10_000) { exists("day_complete") }
        assertEquals(1L, repo.observeCourseStats(semesterId, today).first()
            .single { it.course.id == theory.courseId.toString() }.summary.dutyLeave)

        compose.onNodeWithTag("tab_calendar").performClick()
        val cell = "day_cell_$today"
        compose.waitUntil(10_000) { exists(cell) }
        compose.onNodeWithTag(cell).performClick()
        compose.waitUntil(10_000) { exists("calendar_attendance_date") }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Duty leave").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("calendar_open_full_day").performClick()
        waitForDay(today)
        compose.onNodeWithTag(periodActions).performScrollTo().performClick()
        compose.onNodeWithTag("action_absent").performClick()
        val markedAbsent = hasTestTag("period_${theory.id}_absent") and isSelected()
        compose.waitUntil(10_000) { compose.onAllNodes(markedAbsent).fetchSemanticsNodes().isNotEmpty() }
        val corrected = repo.observeCourseStats(semesterId, today).first()
            .single { it.course.id == theory.courseId.toString() }.summary
        assertEquals(1L, corrected.conducted)
        assertEquals(0L, corrected.credited)
    }

    @Test fun extraClassUsesCourseAndTimePickersAndDefaultsToExcluded(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("day_menu") }
        compose.onNodeWithTag("day_menu").performClick()
        capture("day-actions-menu", compose.onNode(isPopup()))
        compose.onNodeWithText("Add an extra class…").performClick()
        val counting = compose.onNodeWithTag("extra_counting")
        counting.assertIsOff()
        capture("extra-class-form", compose.onNode(isDialog()))
        compose.onNodeWithTag("extra_course").performClick()
        compose.onNode(hasText("Networks Lab") and hasAnyAncestor(isPopup())).performClick()
        for (field in listOf("extra_start", "extra_end")) {
            compose.onNodeWithTag(field).performScrollTo().performClick()
            if (field == "extra_start") capture("extra-time-picker", compose.onNode(isDialog()))
            compose.onNodeWithTag("extra_set_time").performClick()
        }
        counting.performScrollTo().performClick().assertIsOn()
        counting.performClick().assertIsOff()
        compose.onNodeWithTag("extra_add").assertIsEnabled().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Doesn't count").fetchSemanticsNodes().isNotEmpty()
        }
        val extra = repo.observeDay(semesterId, today).first().extras.single()
        assertEquals(labId, extra.courseId)
        assertEquals(17 * 60, extra.startMinute)
        assertEquals(18 * 60, extra.endMinute)
        assertFalse(extra.counting)
    }

    @Test fun futureDayCanBeMarkedAsAHolidayWhileOtherDayActionsAreUnavailable() {
        compose.waitUntil(15_000) { exists("next_day") }
        val before = runBlocking { repo.observeCourseStats(semesterId, today).first() }
        val future = today.plusDays(1)
        compose.onNodeWithTag("next_day").performClick()
        waitForDay(future)
        compose.onNodeWithText("Attendance opens on this date.").assertIsDisplayed()
        compose.onNodeWithTag("day_menu").performClick()
        compose.onNodeWithText("Use another day's timetable…").assertIsNotEnabled()
        compose.onNodeWithText("Add an extra class…").assertIsNotEnabled()
        compose.onNodeWithText("Duty leave…").assertIsNotEnabled()
        compose.onNodeWithText("Mark holiday").performClick()
        compose.onNodeWithTag("confirm_action").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Holiday").fetchSemanticsNodes().isNotEmpty()
        }
        runBlocking {
            assertTrue(repo.observeDay(semesterId, future).first().holiday)
            assertEquals(before, repo.observeCourseStats(semesterId, today).first())
        }
    }

    @Test fun backlogOpensOldestDayAndListsAllDates(): Unit = runBlocking {
        val dates = repo.observeIncompleteDates(semesterId, today).first()
        assertEquals(oldest, dates.first())
        assertTrue(dates.size > 12)
        compose.waitUntil(15_000) { exists("catch_up") }
        compose.onNodeWithTag("catch_up").performScrollTo().performClick()
        waitForDay(oldest)
        compose.onNodeWithTag("mark_all").performScrollTo().performClick()
        compose.waitUntil(10_000) { exists("next_unmarked_day") }
        compose.onNodeWithTag("next_unmarked_day").performScrollTo().performClick()
        waitForDay(dates[1])
        compose.onNodeWithTag("return_today").assert(hasText("Back to today")).performClick()
        waitForDay(today)
        compose.onNodeWithTag("next_day").performClick()
        waitForDay(today.plusDays(1))
        compose.onNodeWithTag("day_title").performClick()
        compose.onNodeWithText("Cancel").performClick()

        compose.onNodeWithTag("tab_courses").performClick()
        val courseRow = "course_row_$labId"
        compose.waitUntil(10_000) { exists("courses_list") }
        compose.onNodeWithTag("courses_list").performScrollToNode(hasTestTag(courseRow))
        compose.onNodeWithTag(courseRow).assert(hasText("unmarked", substring = true)).performClick()
        val latestCourseDate = "course_unmarked_${dates.last()}"
        compose.waitUntil(10_000) { exists("course_detail") }
        compose.onNodeWithTag("course_detail").performScrollToNode(hasTestTag(latestCourseDate))
        compose.onNodeWithTag(latestCourseDate).performClick()
        waitForDay(dates.last())
        compose.onNodeWithTag("tab_courses").assertIsSelected()
        compose.onNodeWithTag("tab_courses").performClick()
        compose.waitUntil(10_000) { exists("courses_list") && !exists("day_title") }

        compose.onNodeWithTag("tab_calendar").performClick()
        val oldestRow = hasText(dates[1].weekdayAndDate()) and hasText("4 periods not marked")
        val latestRow = hasText(dates.last().weekdayAndDate()) and hasText("4 periods not marked")
        val history = compose.onNodeWithTag("calendar_list")
        compose.waitUntil(10_000) { exists("day_cell_$today") }
        history.performScrollToNode(latestRow)
        compose.onNode(latestRow).assertIsDisplayed()
        history.performScrollToNode(oldestRow)
        compose.onNode(oldestRow).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000) { exists("calendar_open_full_day") }
        compose.onNodeWithTag("calendar_open_full_day").performClick()
        waitForDay(dates[1])
        compose.onNodeWithTag("previous_day").performClick()
        waitForDay(oldest)
        compose.onNodeWithTag("next_day").performClick()
        waitForDay(dates[1])
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(10_000) { exists("calendar_list") && !exists("day_title") }
    }

    @Test fun calendarAttendanceStaysInSheetAndKeepsExistingMarks(): Unit = runBlocking {
        val yesterday = today.minusDays(1)
        val period = repo.observeDay(semesterId, yesterday).first().groups.single { it.grouped }
            .cells.first().session!!
        compose.waitUntil(15_000) { exists("tab_calendar") }
        compose.onNodeWithTag("tab_calendar").performClick()
        if (yesterday.month != today.month) compose.onNodeWithTag("month_prev").performClick()
        compose.onNodeWithTag("day_cell_$yesterday").performClick()
        compose.waitUntil(10_000) { exists("calendar_mark_all") }
        compose.onNodeWithTag("calendar_mark_all").assertTextEquals("Mark all present")
        val mark = compose.onNodeWithTag("calendar_mark_all").fetchSemanticsNode().boundsInRoot
        val open = compose.onNodeWithTag("calendar_open_full_day").fetchSemanticsNode().boundsInRoot
        assertTrue("Calendar actions need a gap", mark.bottom < open.top)
        capture("calendar-actions", compose.onNode(isDialog()))
        compose.onNodeWithTag("calendar_attendance_date").assertTextEquals(yesterday.long())
        compose.onNodeWithTag("day_title").assertDoesNotExist()
        compose.onNodeWithTag("calendar_period_${period.id}_absent").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("calendar_period_${period.id}_absent") and isSelected())
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("calendar_mark_all").assertTextEquals("Mark all present")
        compose.onNodeWithTag("calendar_mark_all").performClick()
        compose.waitUntil(10_000) { !exists("calendar_mark_all") }
        compose.onNodeWithTag("calendar_period_${period.id}_absent").assertIsSelected()
        assertEquals(4, repo.observeDay(semesterId, yesterday).first().recorded)
        compose.onNodeWithTag("calendar_period_${period.id}_present").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("calendar_period_${period.id}_present") and isSelected())
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("calendar_attendance_close").performClick()
        compose.waitUntil(10_000) { !exists("calendar_attendance_date") }
        compose.onNodeWithTag("day_cell_$yesterday").assertIsDisplayed()
        assertEquals(AttendanceOutcome.PRESENT, repo.observeDay(semesterId, yesterday).first()
            .groups.single { it.grouped }.cells.first().session!!.outcome)
    }

    @Test fun calendarStartsAtTheSemesterAndTodayResetsThePager() {
        compose.waitUntil(15_000) { exists("day_title") }
        compose.onNodeWithTag("previous_day").performClick()
        waitForDay(today.minusDays(1))
        compose.onNodeWithText("Before the semester started").assertIsDisplayed()
        compose.onNodeWithTag("tab_today").performClick()
        waitForDay(today)

        compose.onNodeWithTag("tab_calendar").performClick()
        compose.onNodeWithTag("month_prev").assertIsNotEnabled()
        if (today.dayOfMonth > 1) {
            compose.onNodeWithTag("day_cell_${today.minusDays(1)}").assertIsNotEnabled()
        }
        compose.onNodeWithTag("month_next").performClick()
        compose.onNodeWithTag("calendar_today").assertIsDisplayed().assert(hasText("Back to today")).performClick()
        compose.onNodeWithTag("day_cell_$today").assertIsDisplayed()
        compose.onNodeWithTag("month_prev").assertIsNotEnabled()
    }

    @Test fun completedSemesterCanBeBrowsedAndDeletedFromSettings(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("tab_settings") }
        compose.onNodeWithTag("tab_settings").performClick()
        openSemester()
        val lifecycle = "semester_lifecycle_$semesterId"
        compose.waitUntil(10_000) { exists(lifecycle) }
        compose.onNodeWithTag(lifecycle).performScrollTo().performClick()
        compose.onNodeWithTag("confirm_action").performClick()
        withTimeout(10_000) { repo.observeAppState().first { it.activeSemesterId == null } }
        compose.onNodeWithTag("tab_today").performClick()
        compose.onNodeWithText("No current semester.", substring = true).assertExists()
        compose.onNodeWithTag("tab_settings").performClick()
        openSemester()
        compose.waitUntil(10_000) { exists("browse_$semesterId") }
        compose.onNodeWithTag("browse_$semesterId").performScrollTo().performClick()
        compose.waitUntil(10_000) { exists("day_title") }
        compose.onNodeWithTag("exit_browsed_semester").assertExists()
        compose.onNodeWithTag("tab_settings").performClick()
        openSemester()
        compose.onNodeWithTag("delete_semester").assertExists()
        compose.onNodeWithTag(lifecycle).assertDoesNotExist()
        compose.onNodeWithText("Reopen").assertDoesNotExist()
        compose.onNodeWithTag("delete_semester").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(semesterId.toString(), repo.observeAppState().first { it.loaded }.semesters.single().entity.id)
        val keep = repo.createSemester(SemesterSetup("Keep semester", today, ZoneId.systemDefault().id,
            listOf(CourseSetup(input = CourseInput("Databases", CourseType.THEORY))), WeekTemplate()))
        compose.onNodeWithTag("delete_semester").performClick()
        compose.onNodeWithTag("confirm_action").performClick()
        compose.waitUntil(10_000) { exists("open_about") && !exists("delete_semester") }
        val state = withTimeout(10_000) {
            repo.observeAppState().first { it.loaded && it.semesters.none { sem -> sem.entity.id == semesterId.toString() } }
        }
        assertEquals(keep, state.activeSemesterId)
        assertEquals(listOf("Databases"), repo.observeCourseStats(keep, today).first().map { it.course.name })
        repo.validateBackup(repo.exportBackup())
    }

    @Test fun semesterEditorBackAndSettingsTabReturn() {
        compose.waitUntil(15_000) { exists("tab_settings") }
        compose.onNodeWithTag("tab_settings").performClick()
        openSemester()
        compose.onNodeWithText("Edit semester").performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
        val editor = compose.runOnIdle {
            org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.activity.ComponentDialog
        }
        val back = editor.onBackPressedDispatcher
        fun event(progress: Float) = androidx.activity.BackEventCompat(0f, 0f, progress,
            androidx.activity.BackEventCompat.EDGE_LEFT)
        fun position() = compose.onNodeWithText("Semester name").fetchSemanticsNode().positionInRoot.x
        val start = position()
        compose.runOnIdle { back.dispatchOnBackStarted(event(0f)) }
        compose.runOnIdle { back.dispatchOnBackProgressed(event(.35f)) }
        compose.waitForIdle()
        assertTrue(position() > start)
        compose.runOnIdle { back.dispatchOnBackCancelled() }
        compose.waitForIdle()
        assertEquals(start, position(), 1f)
        compose.runOnIdle { back.onBackPressed() }
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithTag("browse_$semesterId").assertIsDisplayed()
        compose.onNodeWithTag("tab_calendar").performClick()
        compose.waitUntil(10_000) { exists("calendar_list") }
        compose.onNodeWithTag("tab_settings").performClick()
        compose.waitUntil(10_000) { exists("open_about") }
        compose.onNodeWithTag("delete_semester").assertDoesNotExist()
    }

    @Test fun semesterSettingsRenamePreservesTimezone(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("tab_settings") }
        compose.onNodeWithTag("tab_settings").performClick()
        openSemester()
        compose.onNodeWithText("View records").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Edit semester").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithText("Start date").assertExists()
        compose.onNodeWithText("Semester name").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("Renamed semester")
        compose.onNodeWithText("College timezone").assertDoesNotExist()
        compose.onNodeWithText("Save", substring = false).performClick()
        val updated = withTimeout(10_000) {
            repo.observeAppState().first { it.activeSemester?.entity?.name == "Renamed semester" }
        }
        assertEquals(ZoneId.systemDefault().id, updated.activeSemester?.entity?.collegeZone)
        assertEquals(today, updated.activeSemester?.semester?.startDate)
    }

    @Test fun browsedSemesterBannerPersistsAcrossTabsAndExitsInOneTap() {
        compose.waitUntil(15_000) { exists("tab_settings") }
        val banner = "exit_browsed_semester"
        compose.onNodeWithTag(banner).assertDoesNotExist()
        compose.onNodeWithTag("semester_switcher").assertDoesNotExist()
        compose.onNodeWithTag("tab_settings").performClick()
        openSemester()
        compose.onNodeWithTag("browse_$semesterId").performScrollTo().performClick()
        compose.waitUntil(10_000) { exists(banner) }
        for (tab in listOf("today", "courses", "calendar", "settings")) {
            compose.onNodeWithTag("tab_$tab").performClick()
            compose.onNodeWithTag(banner).assertIsDisplayed()
            compose.onNodeWithText("Viewing V1 UI fixture · Back to Current semester").assertIsDisplayed()
        }
        compose.onNodeWithTag(banner).performClick()
        compose.waitUntil(10_000) { !exists(banner) && exists("day_title") }
        compose.onNodeWithTag("tab_calendar").performClick()
        compose.waitUntil(10_000) { exists("calendar_list") }
        compose.onNodeWithTag("semester_switcher").assertDoesNotExist()
    }

    @Test fun bulkDutyLeaveFromDayConfirmsReplacement(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("mark_all") }
        compose.onNodeWithTag("mark_all").performScrollTo().performClick()
        compose.waitUntil(10_000) { exists("day_complete") }
        compose.onNodeWithTag("day_menu").performClick()
        compose.onNodeWithText("Duty leave…").performClick()
        compose.onNodeWithTag("dl_confirm").assertIsNotEnabled()
        compose.onNodeWithText("Select all periods").performClick()
        compose.onNodeWithTag("dl_confirm").performClick()
        compose.waitUntil(10_000) { exists("confirm_action") }
        compose.onNodeWithText("Replace recorded attendance?").assertExists()
        assertTrue(repo.observeCourseStats(semesterId, today).first().all { it.summary.dutyLeave == 0L })
        compose.onNodeWithTag("confirm_action").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("P3, Duty leave").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(4L, repo.observeCourseStats(semesterId, today).first().sumOf { it.summary.dutyLeave })
    }

    @Test fun coursesShowDutyLeaveTotalsAndSettingsSharesTheExplainer() {
        compose.waitUntil(15_000) { exists("tab_courses") }
        compose.onNodeWithTag("tab_courses").performClick()
        val courseRow = "course_row_$labId"
        compose.waitUntil(10_000) { exists("courses_list") }
        compose.onNodeWithTag("courses_list").performScrollToNode(hasTestTag(courseRow))
        compose.onNodeWithTag(courseRow).assert(hasText(percentOf(3, 3)))
            .assert(hasContentDescription("Counted as attended: 3 of 3"))
        compose.onNodeWithContentDescription("Counted as attended: 3 of 3", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Counted as attended: 0 of 0", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag(courseRow).performClick()
        compose.waitUntil(10_000) { exists("course_detail") }
        compose.onNodeWithText("Duty leave").assertExists()
        compose.onNodeWithContentDescription("Counted as attended: 3 of 3").assertExists()
        compose.onNodeWithTag("tab_courses").performClick()
        compose.waitUntil(10_000) { exists("courses_list") }

        compose.onNodeWithTag("attendance_rules").assertDoesNotExist()
        compose.onNodeWithTag("add_course").assertDoesNotExist()
        compose.onNodeWithTag("open_timetable").assertDoesNotExist()
        val units = "“Can miss” is measured in periods."
        compose.onNodeWithTag("tab_settings").performClick()
        compose.onNodeWithTag("open_about").performScrollTo().performClick()
        compose.onNodeWithText("Recent changes").assertDoesNotExist()
        compose.onNodeWithText("Niranjan V S").assertIsDisplayed()
        compose.onNodeWithText(units, substring = true).assertDoesNotExist()
        compose.onNodeWithText("How attendance is calculated").performClick()
        compose.onNodeWithText(units, substring = true).assertIsDisplayed()
        compose.onNodeWithTag("about_rules").performClick()
        compose.onNodeWithText(units, substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun courseCardTotalsFitCompactScreen() {
        compose.waitUntil(15_000) { exists("tab_courses") }
        compose.onNodeWithTag("tab_courses").performClick()
        compose.waitUntil(10_000) { exists("course_row_$labId") }
        val badge = compose.onNodeWithContentDescription("Counted as attended: 3 of 3", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val name = compose.onNodeWithText("Networks Lab", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val card = compose.onNodeWithTag("course_row_$labId").fetchSemanticsNode().boundsInRoot
        assertTrue(badge.left >= name.right && badge.right <= card.right)
        compose.onNodeWithContentDescription("Counted as attended: 0 of 0", useUnmergedTree = true).assertIsDisplayed()
        capture("courses-attended-totals-compact")
    }

    @Test fun calendarTimetableReturnsToCalendar() {
        compose.waitUntil(15_000) { exists("tab_calendar") }
        compose.onNodeWithTag("tab_calendar").performClick()
        compose.waitUntil(10_000) { exists("calendar_list") }
        compose.onNodeWithTag("semester_switcher").assertDoesNotExist()
        compose.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_timetable"))
        compose.onNodeWithTag("calendar_timetable").performClick()
        compose.waitUntil(10_000) { exists("timetable_edit") }
        compose.onNodeWithTag("timetable_edit").performClick()
        compose.onNodeWithTag("timetable_cancel").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(10_000) { exists("calendar_list") }
        compose.onNodeWithTag("tab_calendar").assertIsSelected()
    }

    @Test fun openingDutyLeaveIsIncludedInCourseTotals() {
        compose.waitUntil(15_000) { exists("tab_courses") }
        compose.onNodeWithTag("tab_courses").performClick()
        val courseRow = "course_row_$openingCourseId"
        compose.waitUntil(10_000) { exists("courses_list") }
        compose.onNodeWithTag("courses_list").performScrollToNode(hasTestTag(courseRow))
        compose.onNodeWithTag(courseRow).assert(hasContentDescription("Counted as attended: 9 of 10")).performClick()
        compose.waitUntil(10_000) { exists("course_detail") }
        compose.onNodeWithContentDescription("Counted as attended: 9 of 10").assertExists()
        compose.onNodeWithText("Duty leave").assertExists()
    }

    @Test fun stoppedCoursesCanBeResumedFromTheCollapsedSection() {
        compose.waitUntil(15_000) { exists("tab_courses") }
        compose.onNodeWithTag("tab_courses").performClick()
        val courseRow = "course_row_$labId"
        compose.waitUntil(10_000) { exists(courseRow) }
        compose.onNodeWithTag(courseRow).performClick()
        compose.onNodeWithTag("course_detail").performScrollToNode(hasTestTag("course_stop"))
        compose.onNodeWithTag("course_stop").performClick()
        compose.onNodeWithText("You can resume tracking", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("confirm_action").performClick()

        compose.onNodeWithTag("tab_courses").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("No longer tracked").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(courseRow).assertDoesNotExist()
        compose.onNodeWithTag("courses_list").performScrollToNode(hasText("No longer tracked"))
        compose.onNodeWithText("No longer tracked").performClick()
        compose.onNodeWithTag("courses_list").performScrollToNode(hasTestTag(courseRow))
        compose.onNodeWithTag(courseRow).assertIsDisplayed()
        compose.onNodeWithTag(courseRow).performClick()
        compose.onNodeWithTag("course_detail").performScrollToNode(hasTestTag("course_resume"))
        compose.onNodeWithTag("course_resume").performClick()
        compose.waitUntil(10_000) {
            runBlocking { repo.observeCourses(semesterId).first().any { it.id == labId.toString() && !it.retired } }
        }
        compose.waitUntil(10_000) { exists("course_stop") }
        compose.onNodeWithTag("course_detail").performScrollToNode(hasTestTag("course_stop"))
        compose.onNodeWithTag("course_stop").assertIsDisplayed()
    }

    @Test fun timetablePromptsBeforeLeavingAnEditedDraft() {
        compose.waitUntil(15_000) { exists("tab_calendar") }
        compose.onNodeWithTag("tab_calendar").performClick()
        compose.waitUntil(10_000) { exists("calendar_list") }
        compose.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_timetable"))
        compose.onNodeWithTag("calendar_timetable").performClick()
        compose.waitUntil(10_000) { exists("timetable_edit") }
        compose.onNodeWithTag("timetable_edit").performClick()
        val weekday = today.dayOfWeek.takeIf { it.value <= 5 } ?: DayOfWeek.MONDAY
        compose.onNodeWithTag("weekday_${weekday.value}").assertIsSelected()
        capture("timetable-editor")
        compose.onNodeWithText("Starting date").assertIsDisplayed()
        compose.onNodeWithTag("timetable_course_chip").assertDoesNotExist()
        compose.onNodeWithContentDescription("Copy from…").assertDoesNotExist()
        val dispatcher = compose.activity.onBackPressedDispatcher
        fun swipeBack() {
            fun event(progress: Float) = androidx.activity.BackEventCompat(0f, 0f, progress,
                androidx.activity.BackEventCompat.EDGE_RIGHT)
            compose.runOnIdle { dispatcher.dispatchOnBackStarted(event(0f)) }
            compose.runOnIdle { dispatcher.dispatchOnBackProgressed(event(.5f)) }
            compose.runOnIdle { dispatcher.onBackPressed() }
        }
        swipeBack()
        compose.onNodeWithTag("timetable_edit").assertIsDisplayed()
        swipeBack()
        compose.waitUntil(10_000) { exists("calendar_list") && !exists("timetable_edit") }
        compose.onNodeWithTag("calendar_list").performScrollToNode(hasTestTag("calendar_timetable"))
        compose.onNodeWithTag("calendar_timetable").performClick()
        compose.waitUntil(10_000) { exists("timetable_edit") }
        val destination = if (weekday == DayOfWeek.FRIDAY) DayOfWeek.MONDAY else DayOfWeek.FRIDAY
        compose.onNodeWithTag("weekday_${destination.value}").performClick()
        compose.onNodeWithTag("timetable_edit").performClick()
        compose.onNodeWithTag("weekday_${destination.value}").assertIsSelected()
        val firstPeriod = compose.onAllNodesWithTag("slot_cell").onFirst()
        fun choose(label: String) {
            firstPeriod.performScrollTo().performClick()
            if (label == "Free") capture("period-course-picker", compose.onNode(isDialog()))
            compose.onNode(hasText(label) and hasAnyAncestor(isDialog())).performScrollTo().performClick()
            firstPeriod.assert(hasText(label))
        }
        choose("Networks Lab")
        choose("Free")
        choose("Networks Lab")
        swipeBack()
        compose.onNodeWithText("Keep editing").performClick()

        compose.onNodeWithTag("timetable_cancel").performClick()
        compose.onNodeWithText("Discard timetable changes?").assertIsDisplayed()
        capture("timetable-discard-dialog", compose.onNode(isDialog()))
        compose.onNodeWithText("Keep editing").performClick()
        compose.onNodeWithTag("timetable_save").assertIsDisplayed()

        compose.onNodeWithTag("tab_settings").performClick()
        compose.onNodeWithText("Discard").performClick()
        compose.onNodeWithText("System").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun redesignScreensAndRepeatTap(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("mark_all") }
        val first = repo.observeDay(semesterId, today).first().groups.first().cells.first().session!!
        val tag = "period_${first.id}_present"
        repeat(2) { attempt ->
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodes(hasTestTag(tag) and if (attempt == 0) isSelected() else isNotSelected())
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
        assertFalse(repo.observeDay(semesterId, today).first().groups.first().cells.first().session!!.recorded)
        for ((name, attended) in listOf("Database Management Systems" to 19L,
            "Graph Theory" to 17L, "Formal Languages and Automata Theory" to 18L)) {
            val id = UUID.randomUUID()
            repo.addCourse(semesterId, CourseSetup(id, CourseInput(name, CourseType.THEORY)))
            app.container.database.setupDao().updateBalance(id.toString(), today.toEpochDay(), 20, attended, 0)
        }
        for (theme in listOf("LIGHT", "DARK")) {
            repo.updatePreferences(theme, true, false, 1140)
            for ((tab, marker) in listOf("today" to "day_title", "courses" to "courses_list",
                "calendar" to "calendar_list", "settings" to "open_about")) {
                compose.onNodeWithTag("tab_$tab").performClick()
                compose.waitUntil(10_000) { exists(marker) }
                compose.waitForIdle()
                if (tab == "courses") {
                    compose.onNodeWithText("Formal Languages and Automata Theory").assertIsDisplayed()
                    compose.onNodeWithText(percentOf(17, 20)).assertIsDisplayed()
                    compose.onNodeWithContentDescription("Counted as attended: 17 of 20", useUnmergedTree = true).assertIsDisplayed()
                }
                capture("redesign-$tab-${theme.lowercase()}")
            }
        }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun largeTextWithAnimationsDisabled() {
        val activity = compose.activity
        val resolver = activity.contentResolver
        val key = android.provider.Settings.Global.ANIMATOR_DURATION_SCALE
        val original = android.provider.Settings.Global.getFloat(resolver, key, 1f)
        try {
            android.provider.Settings.Global.putFloat(resolver, key, 0f)
            compose.runOnUiThread {
                val model = androidx.lifecycle.ViewModelProvider(activity)[AppViewModel::class.java]
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.3f)) {
                        NinetyTheme(dark = false) {
                            check(LocalReducedMotion.current && LocalDensity.current.fontScale == 1.3f)
                            NinetyApp(model)
                        }
                    }
                }
            }
            for ((tab, marker) in listOf("today" to "day_title", "courses" to "courses_list",
                "calendar" to "calendar_list", "settings" to "open_about")) {
                compose.waitUntil(15_000) { exists("tab_$tab") }
                compose.onNodeWithTag("tab_$tab").performClick()
                compose.waitUntil(10_000) { exists(marker) }
                compose.onNodeWithTag(marker).assertExists()
                if (tab == "courses") {
                    compose.onNodeWithContentDescription("Counted as attended: 3 of 3", useUnmergedTree = true).assertIsDisplayed()
                }
                capture("large-$tab")
            }
        } finally {
            android.provider.Settings.Global.putFloat(resolver, key, original)
        }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun secondaryScreensInBothThemes(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("mark_all") }
        for (mode in listOf("light", "dark")) {
            repo.updatePreferences(mode.uppercase(), true, false, 1140)
            compose.onNodeWithTag("tab_courses").performClick()
            compose.waitUntil(10_000) { exists("course_row_$labId") || exists("course_detail") }
            if (!exists("course_detail")) compose.onNodeWithTag("course_row_$labId").performClick()
            compose.waitUntil(10_000) { exists("course_detail") }
            capture("course-detail-$mode")
            compose.onNodeWithTag("course_rename").performClick()
            capture("course-form-$mode", compose.onNode(isDialog()))
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithTag("course_balance").assertDoesNotExist()
            compose.onNodeWithTag("tab_settings").performClick()
            compose.waitUntil(10_000) { exists("open_about") }
            compose.onNodeWithTag("open_about").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.onNodeWithTag("about_rules").performScrollTo().performClick()
            capture("about-$mode", compose.onNode(isDialog()))
            compose.onNodeWithContentDescription("Back").performClick()
            openSemester()
            compose.waitUntil(10_000) { exists("semester_lifecycle_$semesterId") }
            capture("semester-$mode")
            compose.onNodeWithText("Edit semester").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.onNodeWithText("Semester name").assertExists()
            capture("semester-edit-$mode", compose.onNode(isDialog()))
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithTag("tab_settings").performClick()
            compose.waitUntil(10_000) { exists("open_about") }
            compose.onNodeWithTag("tab_today").performClick()
            compose.waitUntil(10_000) { exists("day_title") }
            compose.onNodeWithTag("day_title").performClick()
            compose.onNodeWithContentDescription("Year").assertExists()
            capture("date-wheel-$mode", compose.onNode(isDialog()))
            compose.onNodeWithText("Cancel").performClick()
        }
    }

    @Test
    @Config(qualifiers = "w410dp-h908dp-xhdpi")
    fun homeScheduleInBothThemes(): Unit = runBlocking {
        compose.waitUntil(15_000) { exists("mark_all") }
        compose.onNodeWithTag("semester_switcher").assertDoesNotExist()
        compose.onNodeWithTag("day_progress").assertDoesNotExist()
        for (mode in listOf("LIGHT", "DARK")) {
            repo.updatePreferences(mode, true, false, 1140)
            compose.onNodeWithContentDescription("Mark all present").assertIsDisplayed()
            compose.onNodeWithText("Operating Systems").assertIsDisplayed()
            capture("home-${mode.lowercase()}")
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun floatingNavigationClearsLastCard() {
        compose.waitUntil(15_000) { exists("tab_courses") }
        val tab = compose.onNodeWithTag("tab_courses")
        tab.performClick()
        compose.waitUntil(10_000) { exists("courses_list") }
        compose.onNodeWithTag("semester_switcher").assertDoesNotExist()
        val list = compose.onNodeWithTag("courses_list")
        assertTrue(list.fetchSemanticsNode().boundsInRoot.bottom > tab.fetchSemanticsNode().boundsInRoot.bottom)
        capture("island-scrolling")
        list.performTouchInput { swipeUp() }
        compose.waitForIdle()
        capture("courses-top-fade")
        val last = compose.onAllNodes(hasAnyAncestor(hasTestTag("courses_list")) and hasClickAction()).onLast().assertIsDisplayed()
        assertTrue(last.fetchSemanticsNode().boundsInRoot.bottom < tab.fetchSemanticsNode().boundsInRoot.top)
    }

    @Test fun firstLaunchCreatesSemester() {
        compose.waitUntil(15_000) { exists("semester_name") }
        compose.onNodeWithTag("setup_restore").assertIsDisplayed()
        compose.onNodeWithTag("semester_name").performTextInput("Semester 4")
        compose.onNodeWithTag("setup_action").performClick()
        compose.onNodeWithTag("draft_name").performTextInput("Databases")
        compose.onNodeWithTag("draft_name").performImeAction()
        compose.onNodeWithTag("draft_name").performTextInput("databases")
        compose.onNodeWithTag("add_course").assertIsNotEnabled()
        compose.onNodeWithTag("draft_name").performTextReplacement("Networks Lab")
        compose.onNodeWithText("Lab").performClick()
        compose.onNodeWithTag("setup_action").performClick()
        compose.onAllNodesWithTag("setup_slot").onFirst().performClick()
        compose.onNodeWithText("Networks Lab").performClick()
        compose.onNodeWithTag("setup_action").performClick()
        compose.onNodeWithText("2 courses").assertIsDisplayed()
        compose.onNodeWithText("1 period a week").assertIsDisplayed()
        compose.onNodeWithTag("setup_action").performClick()
        compose.waitUntil(15_000) { exists("day_title") }
        compose.onNodeWithTag("tab_today").assertIsSelected()
        compose.onNodeWithTag("tab_courses").performClick()
        compose.waitUntil(10_000) { exists("courses_list") }
        compose.onNodeWithText("Databases").assertIsDisplayed()
        compose.onNodeWithText("Networks Lab").assertIsDisplayed()
    }

    @Test fun mainTabsSwipeInNavbarOrder() {
        compose.waitUntil(15_000) { exists("day_title") }
        val pager = compose.onNodeWithTag("main_pager")
        fun verify(tab: String, tag: String) {
            compose.waitForIdle()
            compose.onNodeWithTag("tab_$tab").assertIsSelected()
            compose.waitUntil(10_000) { exists(tag) }
            compose.onNodeWithTag(tag).assertIsDisplayed()
        }
        pager.performTouchInput {
            down(center.copy(x = width * .85f))
            moveTo(center.copy(x = width * .38f), 220)
        }
        compose.waitUntil(10_000) { exists("courses_list") }
        capture("tabs-mid-swipe")
        compose.onNodeWithTag("day_title").assertIsDisplayed()
        assertTrue(compose.onNodeWithTag("courses_list").fetchSemanticsNode().positionInRoot.x > 0f)
        pager.performTouchInput {
            moveTo(center.copy(x = width * .1f), 120)
            up()
        }
        verify("courses", "courses_list")
        pager.performTouchInput { swipeLeft() }
        verify("calendar", "calendar_list")
        pager.performTouchInput { swipeLeft() }
        verify("settings", "open_about")
        pager.performTouchInput { swipeRight() }
        verify("calendar", "calendar_list")
        compose.onNodeWithTag("tab_today").performClick()
        verify("today", "day_title")
        compose.onNodeWithTag("tab_settings").performClick()
        verify("settings", "open_about")
        val dispatcher = compose.activity.onBackPressedDispatcher
        fun swipe(progress: Float) = androidx.activity.BackEventCompat(0f, 0f, progress,
            androidx.activity.BackEventCompat.EDGE_LEFT)
        compose.runOnIdle { dispatcher.dispatchOnBackStarted(swipe(0f)) }
        compose.runOnIdle { dispatcher.dispatchOnBackProgressed(swipe(.95f)) }
        compose.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        verify("settings", "open_about")
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        verify("today", "day_title")
    }

    @Test fun courseBackGestureAndTabReturn() {
        compose.waitUntil(15_000) { exists("tab_courses") }
        compose.onNodeWithTag("tab_courses").performClick()
        val row = "course_row_$labId"
        compose.waitUntil(10_000) { exists(row) }
        compose.onNodeWithTag(row).performClick()
        compose.waitUntil(10_000) { exists("course_detail") }
        val dispatcher = compose.activity.onBackPressedDispatcher
        fun swipe(progress: Float) = androidx.activity.BackEventCompat(0f, 0f, progress,
            androidx.activity.BackEventCompat.EDGE_LEFT)
        compose.runOnIdle { dispatcher.dispatchOnBackStarted(swipe(0f)) }
        compose.runOnIdle { dispatcher.dispatchOnBackProgressed(swipe(.5f)) }
        compose.waitForIdle()
        compose.onNodeWithTag("course_detail").assertExists()
        compose.onNodeWithTag("courses_list").assertExists()
        capture("course-back-midpoint")
        compose.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        compose.waitUntil(10_000) { exists("course_detail") && !exists("courses_list") }
        compose.onNodeWithTag("tab_calendar").performClick()
        compose.waitUntil(10_000) { exists("calendar_list") }
        compose.onNodeWithTag("tab_courses").performClick()
        compose.waitUntil(10_000) { exists(row) }
        compose.onNodeWithTag("course_detail").assertDoesNotExist()
        compose.onNodeWithTag(row).performClick()
        compose.waitUntil(10_000) { exists("course_detail") }
        fun rightSwipe(progress: Float) = androidx.activity.BackEventCompat(0f, 0f, progress,
            androidx.activity.BackEventCompat.EDGE_RIGHT)
        compose.runOnIdle { dispatcher.dispatchOnBackStarted(rightSwipe(0f)) }
        compose.runOnIdle { dispatcher.dispatchOnBackProgressed(rightSwipe(.5f)) }
        compose.waitForIdle()
        capture("course-back-right")
        compose.runOnIdle { dispatcher.onBackPressed() }
        compose.waitUntil(10_000) { exists(row) && !exists("course_detail") }
    }

    private fun openSemester() {
        val tag = "open_semester_$semesterId"
        val alreadyOpen = "browse_$semesterId"
        compose.waitUntil(10_000) { exists(tag) || exists(alreadyOpen) }
        if (exists(tag)) compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun waitForDay(date: LocalDate) {
        val heading = hasTestTag("day_title") and hasContentDescription(date.long())
        compose.waitUntil(10_000) { compose.onAllNodes(heading).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun capture(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val folder = File(System.getProperty("ninety.screenshots"), "v1").apply { mkdirs() }
        node.captureToImage().asAndroidBitmap().let { bitmap ->
            File(folder, "$name.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
    private fun exists(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
}
