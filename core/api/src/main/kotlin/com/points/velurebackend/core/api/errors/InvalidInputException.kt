package com.points.velurebackend.core.api.errors

class InvalidInputException(message: String) : IllegalArgumentException(message)

inline fun requireValidInput(condition: Boolean, message: () -> String) {
    if (!condition) throw InvalidInputException(message())
}
