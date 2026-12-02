package com.jmercadal.rumbo

import android.app.Application
import com.jmercadal.rumbo.ride.RideService
import com.jmercadal.rumbo.ride.RideSession
import org.maplibre.android.MapLibre

class RumboApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        RideService.createChannel(this)
        RideSession.init(this)
    }
}
