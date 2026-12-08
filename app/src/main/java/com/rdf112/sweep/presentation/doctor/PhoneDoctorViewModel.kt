package com.rdf112.sweep.presentation.doctor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rdf112.sweep.data.doctor.PhoneDoctorRepository
import com.rdf112.sweep.domain.doctor.PhoneHealthReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PhoneDoctorUiState(
    val report: PhoneHealthReport? = null,
    val isLoading: Boolean = false,
    val failed: Boolean = false,
)

class PhoneDoctorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PhoneDoctorRepository(application.applicationContext)
    private val mutableState = MutableStateFlow(PhoneDoctorUiState())
    val state: StateFlow<PhoneDoctorUiState> = mutableState.asStateFlow()

    fun refresh() {
        if (mutableState.value.isLoading) return
        mutableState.value = mutableState.value.copy(isLoading = true, failed = false)
        viewModelScope.launch(Dispatchers.IO) {
            val report = runCatching { repository.diagnose() }.getOrNull()
            mutableState.value = PhoneDoctorUiState(report = report, isLoading = false, failed = report == null)
        }
    }
}
