package com.pocketagent.ui.terminal

import androidx.lifecycle.ViewModel
import com.pocketagent.terminal.TerminalManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class TerminalViewModel @Inject constructor(
    val manager: TerminalManager
) : ViewModel()
