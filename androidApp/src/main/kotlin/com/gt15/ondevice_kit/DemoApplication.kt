package com.gt15.ondevice_kit

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.onClose

val appModule = module {
    single { OndeviceKit(androidContext()) } onClose { it?.close() }
    single { androidContext().contentResolver }
    viewModelOf(::MainViewModel)
}

class DemoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@DemoApplication)
            modules(appModule)
        }
    }
}
