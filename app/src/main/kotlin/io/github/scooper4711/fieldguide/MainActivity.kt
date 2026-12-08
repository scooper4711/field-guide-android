package io.github.scooper4711.fieldguide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.scooper4711.fieldguide.ui.FieldGuideScreen
import io.github.scooper4711.fieldguide.ui.FieldGuideTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FieldGuideTheme { FieldGuideScreen() } }
    }
}
