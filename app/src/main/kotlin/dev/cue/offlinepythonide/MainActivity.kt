package dev.cue.offlinepythonide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import dev.cue.offlinepythonide.ui.IdeViewModel
import dev.cue.offlinepythonide.ui.PythonIdeApp

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: IdeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PythonIdeApp(viewModel) }
    }
}
