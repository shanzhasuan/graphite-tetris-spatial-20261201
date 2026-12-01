package com.example.graphitetetris.p12d60101.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.example.graphitetetris.p12d60101.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
