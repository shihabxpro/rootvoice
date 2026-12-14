package io.github.shihabxpro.rootvoice

import android.app.Application

class RootVoiceApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
