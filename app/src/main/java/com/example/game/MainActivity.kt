package com.example.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.ui.TicTacToeScreen
import com.example.game.ui.theme.TicTacToeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TicTacToeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Default factory of ComponentActivity constructs the ViewModel with
                    // (SavedStateHandle) backed by the Activity's SavedStateRegistry,
                    // so the board/score survive process death (AC-17/AC-18).
                    val viewModel: TicTacToeViewModel = viewModel()
                    val state by viewModel.uiState.collectAsState()
                    TicTacToeScreen(
                        uiState = state,
                        onIntent = viewModel::onIntent
                    )
                }
            }
        }
    }
}
