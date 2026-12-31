package com.readingtracker.app

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp class App : Application()

@HiltViewModel
class MainViewModel @Inject constructor(private val dao: ReadingDao) : ViewModel() {
    val books = dao.books()
    val sessions = dao.sessions()
    private fun now() = System.currentTimeMillis()

    fun save(s: Session) = viewModelScope.launch { dao.save(s) }
    fun delete(s: Session) = viewModelScope.launch { dao.remove(s) }
    fun add(book: Book) = viewModelScope.launch { dao.addBook(book) }
    fun start(book: Book) = viewModelScope.launch { dao.start(book, now()) }
    fun togglePause(s: Session) = viewModelScope.launch {
        dao.update(if (s.pausedAt == null) s.pause(now()) else s.resume(now()))
    }
    fun finish(s: Session, page: Int) = viewModelScope.launch { dao.finish(s, page, now()) }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface { Root(vm) }
            }
        }
    }
}
