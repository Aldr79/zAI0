package com.example.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateRegistryOwner
import androidx.lifecycle.SavedStateViewModelFactory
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
                    val viewModel: TicTacToeViewModel = viewModel(
                        factory = SavedStateViewModelFactory(
                            LocalLifecycleOwner.current as SavedStateRegistryOwner
                        )
                    )
                    TicTacToeScreen(
                        uiState = viewModel.uiState,
                        onIntent = viewModel::onIntent
                    )
                }
            }
        }
    }
}
