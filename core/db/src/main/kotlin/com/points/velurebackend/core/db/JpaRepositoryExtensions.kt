package com.points.velurebackend.core.db

import org.springframework.data.jpa.repository.JpaRepository

const val DEFAULT_DB_BATCH_SIZE = 500

inline fun <Entity : Any, Id : Any, Result> JpaRepository<Entity, Id>.withEntity(
    id: Id,
    block: (Entity) -> Result
): Result = block(findById(id).orElseThrow {
    NoSuchElementException("Entity with id=$id was not found")
})

inline fun <Entity : Any, Id : Any, Result> JpaRepository<Entity, Id>.withEntities(
    ids: Collection<Id>,
    block: (List<Entity>) -> Result
): Result = block(findAllByIdInBatches(ids))

fun <Entity : Any, Id : Any> JpaRepository<Entity, Id>.findAllByIdInBatches(
    ids: Collection<Id>,
    batchSize: Int = DEFAULT_DB_BATCH_SIZE,
): List<Entity> {
    require(batchSize > 0) {
        "Batch size must be greater than zero"
    }
    return ids
        .distinct()
        .chunked(batchSize)
        .flatMap(::findAllById)
}
