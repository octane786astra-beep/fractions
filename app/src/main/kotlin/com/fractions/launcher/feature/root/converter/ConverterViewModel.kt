package com.fractions.launcher.feature.root.converter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.feature.root.RootMemory
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class ConverterViewModel @Inject constructor(private val memory: RootMemory) : ViewModel() {
    var choice by mutableStateOf(ConverterChoice())
        private set

    private var touched = false

    init {
        viewModelScope.launch {
            val last = memory.load(KEY, ConverterChoice.serializer())
            if (last != null && !touched) choice = last
        }
    }

    fun chooseType(type: UnitType) = change(choice.copy(type = type))
    fun enter(text: String) = change(choice.copy(value = ConverterLogic.cleaned(text)))
    fun chooseUnit(side: Side, id: String) = change(ConverterLogic.select(choice, side, id))

    private fun change(new: ConverterChoice) {
        touched = true
        choice = new
        memory.save(KEY, ConverterChoice.serializer(), new)
    }

    private companion object {
        const val KEY = "converter"
    }
}
