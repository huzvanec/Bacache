package cz.jeme.bacache.model.answer

import kotlin.uuid.Uuid

interface BacacheKeyed {
    val uuid: Uuid
}