package app.tuloka.data.mapper

import app.tuloka.data.local.entity.ExclusionEntity
import app.tuloka.domain.model.Exclusion

fun ExclusionEntity.toDomain(): Exclusion = Exclusion(
    id = id,
    type = type,
    value = value,
    enabled = enabled,
    createdAt = createdAt
)
