package com.example.ioslauncher

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.example.ioslauncher.data.AppRepository
import com.example.ioslauncher.data.BadgeNotificationListener
import com.example.ioslauncher.data.LauncherPrefs
import com.example.ioslauncher.media.NowPlayingRepository
import com.example.ioslauncher.ui.screens.LauncherScreen

class MainActivity : FragmentActivity() {

    private lateinit var repository: AppRepository
    private lateinit var prefs: LauncherPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        repository = AppRepository(applicationContext)
        prefs = LauncherPrefs(applicationContext)

        setContent {
            LauncherScreen(repository = repository, prefs = prefs)
        }
    }

    override fun onResume() {
        super.onResume()
        NowPlayingRepository.attach(
            context = this,
            listenerComponent = ComponentName(this, BadgeNotificationListener::class.java)
        )
    }
}
