package dev.finhorizons.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object UiBackState {
    var imeOpen by mutableStateOf(false)
    var dialogClose by mutableStateOf<(() -> Unit)?>(null)
    var subPageOpen by mutableStateOf(false)
    var closeSubPage by mutableStateOf<(() -> Unit)?>(null)
    var onExit: (() -> Unit)? = null
    var onResume: (() -> Unit)? = null
}
