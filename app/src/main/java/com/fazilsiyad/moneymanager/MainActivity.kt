package com.fazilsiyad.moneymanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.notify.Reminders
import com.fazilsiyad.moneymanager.ui.MoneyApp
import com.fazilsiyad.moneymanager.ui.MoneyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = Repository.get(this)
        Reminders.createChannel(this)
        Reminders.schedule(this)
        setContent {
            MoneyTheme {
                MoneyApp(repo)
            }
        }
    }
}
