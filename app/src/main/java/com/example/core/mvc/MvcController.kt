package com.example.core.mvc

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Base MVC Controller retained across configuration changes without subclasses in `features/`
 * inheriting from `androidx.lifecycle.ViewModel` directly.
 */
abstract class MvcController {
    val controllerScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    open fun onCleared() {
        controllerScope.cancel()
    }
}

internal class MvcControllerHolder<T : MvcController>(
    val controller: T
) : ViewModel() {
    override fun onCleared() {
        controller.onCleared()
        super.onCleared()
    }
}

@Composable
fun <T : MvcController> rememberMvcController(
    key: String,
    factory: () -> T
): T {
    val holder: MvcControllerHolder<T> = viewModel(
        key = key,
        factory = viewModelFactory {
            initializer {
                MvcControllerHolder(factory())
            }
        }
    )
    return holder.controller
}
