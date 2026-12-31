package com.polauti.app

import android.app.Application
import com.polauti.app.data.PolaUtiDatabase
import com.polauti.app.data.ProjectFileStore
import com.polauti.app.data.RulerCalibrationStore
import com.polauti.app.engine.ModelAssetExtractor
import com.polauti.app.engine.OnnxKomboPatternConverter
import com.polauti.app.engine.PatternConverter

class PolaUtiApp : Application() {
    val database: PolaUtiDatabase by lazy { PolaUtiDatabase.getInstance(this) }
    val fileStore: ProjectFileStore by lazy { ProjectFileStore(this) }
    val rulerStore: RulerCalibrationStore by lazy { RulerCalibrationStore(this) }
    private val modelExtractor: ModelAssetExtractor by lazy { ModelAssetExtractor(this) }
    val patternConverter: PatternConverter by lazy {
        OnnxKomboPatternConverter(
            modelFileProvider = { modelName -> modelExtractor.getModelFile(modelName) },
            maxWorkSide = 384,
        )
    }
}
