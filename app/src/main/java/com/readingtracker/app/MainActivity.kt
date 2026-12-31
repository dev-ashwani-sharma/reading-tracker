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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import androidx.compose.ui.graphics.Color
import javax.inject.Inject

@HiltAndroidApp class App : Application()

@HiltViewModel
class MainViewModel @Inject constructor(private val dao: ReadingDao) : ViewModel() {
    val profile = MutableStateFlow<Long?>(null)
    val profiles = dao.profiles()
    @OptIn(ExperimentalCoroutinesApi::class)
    val books = profile.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.books(id) }
    @OptIn(ExperimentalCoroutinesApi::class)
    val sessions = profile.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.sessions(id) }
    fun select(id: Long?) { profile.value = id }
    fun addProfile(name: String) = viewModelScope.launch { select(dao.addProfile(Profile(name = name))) }
    private fun now() = System.currentTimeMillis()

    fun save(s: Session) = viewModelScope.launch { dao.save(s) }
    fun delete(s: Session) = viewModelScope.launch { dao.remove(s) }
    fun add(book: Book) = viewModelScope.launch { dao.addBook(book.copy(profileId = profile.value ?: return@launch)) }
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
            MaterialTheme(if (isSystemInDarkTheme())
                darkColorScheme(primary = Color(0xFF86D4B8), secondary = Color(0xFFFFC266))
                else lightColorScheme(primary = Color(0xFF1F5C4A), secondary = Color(0xFFB8741A), secondaryContainer = Color(0xFFFFE2B5))) {
                Surface { Root(vm) }
            }
        }
    }
}
