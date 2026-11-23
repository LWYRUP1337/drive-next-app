package com.example.myapplication.ui.search

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.R
import com.example.myapplication.data.CarRepository
import com.example.myapplication.ui.cars.CarsState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

class SearchViewModel(private val saved: androidx.lifecycle.SavedStateHandle) : ViewModel() {

    private val repository = CarRepository()
    val query: String get() = saved["query"] ?: ""
    private var job: Job? = null

    private val _state = MutableLiveData<CarsState>()
    val state: LiveData<CarsState> = _state

    fun initialQuery(argument: String): String = saved["query"] ?: argument

    fun search(query: String) {
        if (this.query == query && _state.value != null) return
        saved["query"] = query
        request(debounce = true)
    }

    fun retry() = request(debounce = false)

    private fun request(debounce: Boolean) {
        job?.cancel()
        _state.value = CarsState.Loading
        job = viewModelScope.launch {
            if (debounce) delay(300)
            val result = repository.searchCars(query)
            ensureActive()
            _state.value = result.fold(
                onSuccess = { CarsState.Content(it) },
                onFailure = { CarsState.Error(R.string.error_search) }
            )
        }
    }
}
