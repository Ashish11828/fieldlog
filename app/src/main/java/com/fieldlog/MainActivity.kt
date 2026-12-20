package com.fieldlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fieldlog.ui.FieldLogScreen
import com.fieldlog.ui.FieldLogViewModel
import com.fieldlog.ui.screens.LogVisitScreen
import com.fieldlog.ui.screens.TodayVisitsScreen
import com.fieldlog.ui.theme.FieldLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as FieldLogApplication).container
        val viewModelFactory = FieldLogViewModel.factory(
            repository = container.visitRepository,
            photoStorage = container.photoStorage,
        )

        setContent {
            FieldLogTheme {
                val viewModel: FieldLogViewModel = viewModel(factory = viewModelFactory)
                FieldLogApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun FieldLogApp(viewModel: FieldLogViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = uiState.currentScreen,
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
        },
        label = "screenTransition",
    ) { screen ->
        when (screen) {
            FieldLogScreen.TODAY_VISITS -> {
                TodayVisitsScreen(
                    uiState = uiState,
                    onLogVisitClick = viewModel::openLogVisit,
                    onSelectFilter = viewModel::selectFilter,
                    onSelectSignalMode = viewModel::setSignalMode,
                    onSyncNow = viewModel::triggerSyncNow,
                    onRetryVisit = viewModel::retryVisit,
                    onVisitClick = viewModel::openVisitDetail,
                    onDismissDetail = viewModel::closeVisitDetail,
                    onDeleteVisit = viewModel::deleteVisit,
                    onSnackbarShown = viewModel::clearSnackbar,
                )
            }

            FieldLogScreen.LOG_VISIT -> {
                LogVisitScreen(
                    photoStorage = viewModel.photoStorage,
                    onBack = viewModel::closeLogVisit,
                    onSaveVisit = viewModel::logVisit,
                )
            }
        }
    }
}
