package nl.vanrooijen.nieuws

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class UiState(
    val laden: Boolean = false,
    val resultaat: Resultaat? = null
)

class NieuwsViewModel : ViewModel() {
    private val repository = NieuwsRepository()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        vernieuw()
    }

    fun vernieuw() {
        if (_state.value.laden) return
        _state.value = _state.value.copy(laden = true)
        viewModelScope.launch {
            val r = repository.laad()
            _state.value = UiState(laden = false, resultaat = r)
        }
    }
}
