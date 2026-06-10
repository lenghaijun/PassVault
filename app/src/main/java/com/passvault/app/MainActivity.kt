package com.passvault.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.passvault.app.data.local.prefs.EncryptedPrefs
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.ui.navigation.PassVaultNavGraph
import com.passvault.app.ui.theme.PassVaultTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    companion object {
        val lockEvent = MutableStateFlow(false)
    }

    @Inject
    lateinit var passwordRepository: PasswordRepository

    @Inject
    lateinit var encryptedPrefs: EncryptedPrefs

    private var backgroundTimestamp: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                if (passwordRepository.isUnlocked()) {
                    backgroundTimestamp = System.currentTimeMillis()
                }
            }

            override fun onStart(owner: LifecycleOwner) {
                if (backgroundTimestamp > 0 && passwordRepository.isUnlocked()) {
                    val timeoutMinutes = encryptedPrefs.lockTimeout
                    val shouldLock = if (timeoutMinutes == 0) {
                        true
                    } else {
                        val elapsed = (System.currentTimeMillis() - backgroundTimestamp) / 60_000
                        elapsed >= timeoutMinutes
                    }
                    if (shouldLock) {
                        passwordRepository.lock()
                        lockEvent.value = true
                    }
                }
                backgroundTimestamp = 0
            }
        })

        setContent {
            PassVaultTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PassVaultNavGraph()
                }
            }
        }
    }
}
