package com.vaultspec.mail

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.vaultspec.mail.ui.AccountModel
import com.vaultspec.mail.ui.MailRoot
import com.vaultspec.mail.ui.MailTheme

/** A FragmentActivity so the biometric prompt can show. */
class MainActivity : FragmentActivity() {
    private val model: AccountModel by viewModels()
    private var leftAt = 0L

    /** Mail locks itself after this long out of sight; the keys leave memory until biometrics or the password. */
    private val lockAfterMs = 10 * 60_000L

    private val appVisibility = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) { leftAt = SystemClock.elapsedRealtime() }
        override fun onStart(owner: LifecycleOwner) {
            if (leftAt != 0L && SystemClock.elapsedRealtime() - leftAt >= lockAfterMs) model.lock()
            leftAt = 0L
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ProcessLifecycleOwner.get().lifecycle.addObserver(appVisibility)
        setContent { MailTheme { MailRoot(model) } }
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appVisibility)
        super.onDestroy()
    }
}
