package com.example.diyprogresslog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.diyprogresslog.data.ProjectEntity
import com.example.diyprogresslog.ui.theme.DIYProgressLogTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FollowUpsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dueProjectShowsLabelAndCompletePassesItsIdAndDate() {
        val dueProject = ProjectEntity(
            id = 42L,
            title = "Paint the shelf",
            currentStage = "Sanded",
            nextAction = "Apply primer",
            followUpDate = "2026-12-20",
            isFollowUpDue = true
        )
        val unscheduledProject = dueProject.copy(
            id = 43L,
            title = "Unscheduled project",
            followUpDate = null,
            isFollowUpDue = false
        )
        var completed: Pair<Long, String>? = null

        showFollowUps(listOf(dueProject, unscheduledProject)) { id, date ->
            completed = id to date
        }

        composeRule.onNodeWithText("Paint the shelf").assertIsDisplayed()
        composeRule.onNodeWithText("Due").assertIsDisplayed()
        composeRule.onNodeWithText("Unscheduled project").assertDoesNotExist()
        composeRule.onNodeWithText("Complete").performClick()

        composeRule.runOnIdle {
            assertEquals(42L to "2026-12-20", completed)
        }
    }

    @Test
    fun scheduledProjectWithoutDueFlagShowsItsDate() {
        val project = ProjectEntity(
            id = 7L,
            title = "Hang the door",
            currentStage = "Measured",
            nextAction = "Fit the hinges",
            followUpDate = "2026-12-22",
            isFollowUpDue = false
        )

        showFollowUps(listOf(project))

        composeRule.onNodeWithText("Hang the door").assertIsDisplayed()
        composeRule.onNodeWithText("Follow up on 2026-12-22").assertIsDisplayed()
        composeRule.onNodeWithText("Due").assertDoesNotExist()
    }

    private fun showFollowUps(
        projects: List<ProjectEntity>,
        onComplete: (Long, String) -> Unit = { _, _ -> }
    ) {
        composeRule.setContent {
            DIYProgressLogTheme {
                FollowUpsScreen(
                    state = ProjectListState(projects = projects, isLoading = false),
                    action = ProjectActionState(),
                    onBack = {},
                    onReschedule = {},
                    onComplete = onComplete
                )
            }
        }
    }
}