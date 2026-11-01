package com.points.velurebackend.core.logging

import io.github.oshai.kotlinlogging.KLogger
import io.github.oshai.kotlinlogging.KotlinLogging

abstract class Loggable {

    val logger: KLogger by lazy {
        KotlinLogging.logger(javaClass.name)
    }
}
