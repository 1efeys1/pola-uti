package com.polauti.app

import android.app.Application
import com.polauti.app.data.PolaUtiDatabase

class PolaUtiApp : Application() {
    val database: PolaUtiDatabase by lazy { PolaUtiDatabase.getInstance(this) }
}
