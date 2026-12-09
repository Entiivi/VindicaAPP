package com.example.vindicaapp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.example.vindicaapp.app.VindicaApp
import com.example.vindicaapp.app.VindicaModel
import com.example.vindicaapp.data.LedgerRepository
import com.example.vindicaapp.data.VindicaDatabase
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val context = applicationContext
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val database = Room.databaseBuilder(context, VindicaDatabase::class.java, "vindica.db").build()
                val repository = LedgerRepository(database, context.contentResolver, File(context.noBackupFilesDir, "statements"))
                return VindicaModel(context, repository) as T
            }
        }
        val model = ViewModelProvider(this, factory)[VindicaModel::class.java]
        setContent { VindicaApp(model, ::updateSystemBars) }
    }

    private fun updateSystemBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
