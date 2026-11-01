package com.points.velurebackend.core.uuid

import org.springframework.stereotype.Component
import java.util.UUID

@Component
class UuidGenerator {

    fun generate(): UUID = UUID.randomUUID()
}
