package com.points.velurebackend.core.api.errors

class MissingCurrentUserException : IllegalArgumentException("Authentication required")
