package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.DiaryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DiarioTheme
import com.example.ui.viewmodel.DiaryViewModel
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DiarioTheme {
                DiarioAppNav()
            }
        }
    }
}

@Composable
fun DiarioAppNav() {
    val navController = rememberNavController()
    val mainViewModel: MainViewModel = viewModel()
    val homeState by mainViewModel.homeState.collectAsStateWithLifecycle()
    val importDrafts by mainViewModel.importDrafts.collectAsStateWithLifecycle()
    val importError by mainViewModel.importError.collectAsStateWithLifecycle()
    val isParsingExcel by mainViewModel.isParsingExcel.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = "home",
    ) {
        composable("home") {
            HomeScreen(
                state = homeState,
                importDrafts = importDrafts,
                importError = importError,
                isParsingExcel = isParsingExcel,
                onOpenSettings = { navController.navigate("settings") },
                onSelectSchool = mainViewModel::selectActiveSchool,
                onOpenClassroom = { classroomId ->
                    navController.navigate("diary/$classroomId")
                },
                onDeleteClassroom = mainViewModel::deleteClassroom,
                onPickExcelUri = mainViewModel::parseExcelFile,
                onUpdateDraftSubject = mainViewModel::updateDraftSubject,
                onToggleDraftWeekday = mainViewModel::toggleDraftWeekday,
                onConfirmCreateClasses = {
                    mainViewModel.confirmCreateClassrooms {}
                },
                onClearImportDrafts = mainViewModel::clearImportDrafts,
            )
        }

        composable("settings") {
            SettingsScreen(
                homeState = homeState,
                onSelectSchoolProfile = mainViewModel::selectActiveSchool,
                onAddNewSchool = mainViewModel::addNewSchool,
                onDeleteSchool = mainViewModel::deleteSchool,
                onSave = { teacherName, schoolId, schoolName, subjects, periodType, passingGrade, calcMethod, periodInputs ->
                    mainViewModel.saveTeacherAndSchool(
                        teacherName = teacherName,
                        schoolId = schoolId,
                        schoolName = schoolName,
                        subjects = subjects,
                        periodType = periodType,
                        passingGrade = passingGrade,
                        gradeCalcMethod = calcMethod,
                        periodInputs = periodInputs,
                        onComplete = { navController.popBackStack() },
                    )
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(
            route = "diary/{classroomId}",
            arguments = listOf(navArgument("classroomId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val classroomId = backStackEntry.arguments?.getLong("classroomId") ?: 0L
            val app = LocalContext.current.applicationContext as Application
            val diaryViewModel: DiaryViewModel = viewModel(
                key = "diary_$classroomId",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return DiaryViewModel(app, classroomId) as T
                    }
                },
            )
            DiaryScreen(
                viewModel = diaryViewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
