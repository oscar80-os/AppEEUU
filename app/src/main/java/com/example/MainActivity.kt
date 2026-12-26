package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ObraSeguraRoot
import com.example.ui.ObraSeguraViewModel
import com.example.ui.theme.ObraSeguraTheme
import com.example.util.LocaleHelper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as ObraSeguraApp).container

        setContent {
            val viewModel: ObraSeguraViewModel = viewModel(
                factory = ObraSeguraViewModel.Factory(application, appContainer.repository),
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val baseContext = LocalContext.current
            val localizedContext = remember(settings.languageCode, baseContext) {
                LocaleHelper.createLocalizedContext(baseContext, settings.languageCode)
            }
            val localizedConfig = remember(localizedContext) {
                localizedContext.resources.configuration
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
            ) {
                ObraSeguraTheme(fontScaleMultiplier = settings.fontSize.multiplier) {
                    ObraSeguraRoot(viewModel = viewModel)
                }
            }
        }
    }
}
