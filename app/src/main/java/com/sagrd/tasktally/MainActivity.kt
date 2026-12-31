package com.sagrd.tasktally

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import com.sagrd.tasktally.presentation.TaskTallyApp
import com.sagrd.tasktally.ui.theme.TaskTallyTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            TaskTallyTheme {
                TaskTallyApp()
            }
        }
    }
}
