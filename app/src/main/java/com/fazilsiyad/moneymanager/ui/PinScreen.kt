@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fazilsiyad.moneymanager.util.PinStore
import kotlinx.coroutines.delay

/**
 * Number-pad PIN screen. Asks to create a PIN (twice) when none is set, or when
 * [forceSetup] is true (changing the PIN); otherwise asks for the existing PIN.
 */
@Composable
fun PinGate(
    onUnlocked: () -> Unit,
    onForgot: () -> Unit = {},
    forceSetup: Boolean = false,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isSetup = remember { forceSetup || !PinStore.isSet(context) }
    var first by remember { mutableStateOf<String?>(null) }
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var lockout by remember { mutableStateOf(PinStore.lockedOutSeconds(context)) }

    LaunchedEffect(lockout) {
        if (lockout > 0) {
            delay(1000)
            lockout = PinStore.lockedOutSeconds(context)
        }
    }

    fun press(digit: Char) {
        if (lockout > 0 || entry.length >= PinStore.PIN_LENGTH) return
        entry += digit
        message = null
        if (entry.length < PinStore.PIN_LENGTH) return
        val pin = entry
        entry = ""
        if (isSetup) {
            when (first) {
                null -> first = pin
                pin -> {
                    PinStore.set(context, pin)
                    onUnlocked()
                }
                else -> {
                    first = null
                    message = "The PINs didn't match. Start again."
                }
            }
        } else if (PinStore.check(context, pin)) {
            onUnlocked()
        } else {
            lockout = PinStore.lockedOutSeconds(context)
            message = "Wrong PIN"
        }
    }

    val title = when {
        isSetup && first == null -> if (forceSetup) "Choose a new 4-digit PIN" else "Create a 4-digit PIN for Rolling"
        isSetup -> "Enter the same PIN again"
        else -> "Enter your PIN"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text("Rolling", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (isSetup && first == null && !forceSetup) {
            Text(
                "You'll need it every time you open this tab.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(PinStore.PIN_LENGTH) { i ->
                val filled = i < entry.length
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (filled) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            when {
                lockout > 0 -> "Too many wrong tries. Try again in $lockout s"
                else -> message ?: " "
            },
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(16.dp))

        val rows = listOf("123", "456", "789")
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { c -> PinKey(c.toString()) { press(c) } }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(Modifier.size(64.dp))
            PinKey("0") { press('0') }
            PinKey("⌫") { if (entry.isNotEmpty()) entry = entry.dropLast(1) }
        }
        Spacer(Modifier.height(12.dp))
        if (!isSetup) TextButton(onClick = onForgot) { Text("Forgot PIN?") }
        if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
private fun PinKey(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.headlineSmall)
    }
}

/** While shown, blocks screenshots and hides the screen in the recent-apps view. */
@Composable
fun SecureWindow() {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
