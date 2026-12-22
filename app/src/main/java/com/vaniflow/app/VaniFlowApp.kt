package com.vaniflow.app

import android.app.Application
import android.content.Context
import com.vaniflow.app.data.AppRepository
import com.vaniflow.app.engine.DictationController

class VaniFlowApp : Application() {

    lateinit var repository: AppRepository
        private set

    lateinit var controller: DictationController
        private set

    override fun onCreate() {
        super.onCreate()
        repository = AppRepository(this)
        controller = DictationController(this, repository)
    }

    companion object {
        fun from(context: Context): VaniFlowApp =
            context.applicationContext as VaniFlowApp
    }
}
