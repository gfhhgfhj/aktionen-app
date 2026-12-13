package at.aktionen.app.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import at.aktionen.app.AktionenApp
import at.aktionen.app.AppContainer

/** Access to the app's singletons inside a `viewModelFactory { initializer { … } }`. */
val CreationExtras.container: AppContainer
    get() = (checkNotNull(this[APPLICATION_KEY]) as AktionenApp).container
