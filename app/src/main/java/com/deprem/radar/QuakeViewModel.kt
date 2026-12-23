package com.deprem.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class QuakeViewModel : ViewModel() {
    private val _world = MutableStateFlow<List<Quake>>(emptyList())
    private val _turkey = MutableStateFlow<List<Quake>>(emptyList())
    private val _selected = MutableStateFlow<Quake?>(null)
    private val _loading = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)

    val world: StateFlow<List<Quake>> = _world
    val turkey: StateFlow<List<Quake>> = _turkey
    val selected: StateFlow<Quake?> = _selected
    val loading: StateFlow<Boolean> = _loading
    val error: StateFlow<String?> = _error

    init {
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(30_000)
            }
        }
    }

    fun select(q: Quake) { _selected.value = q }

    private suspend fun refresh() {
        _loading.value = true
        val errors = ArrayList<String>()

        runCatching { withContext(Dispatchers.IO) { QuakeApi.world() } }
            .onSuccess { list ->
                _world.value = list
                if (_selected.value == null) _selected.value = list.maxByOrNull { it.mag }
            }
            .onFailure { errors.add("Dünya verisi alınamadı") }

        runCatching { withContext(Dispatchers.IO) { QuakeApi.turkey() } }
            .onSuccess { _turkey.value = it }
            .onFailure { errors.add("AFAD verisi alınamadı") }

        _error.value = errors.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        _loading.value = false
    }
}
