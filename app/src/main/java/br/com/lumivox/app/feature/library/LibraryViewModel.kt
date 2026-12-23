package br.com.lumivox.app.feature.library

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.io.File

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    // Fora do backup automático do Android: os textos não saem do aparelho.
    val library = Library(File(application.noBackupFilesDir, "biblioteca"))

    var isReading by mutableStateOf(false)
        private set

    fun onReadingChanged(value: Boolean) {
        isReading = value
    }
}
