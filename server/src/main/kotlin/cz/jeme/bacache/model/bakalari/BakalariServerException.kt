package cz.jeme.bacache.model.bakalari

class BakalariServerException : RuntimeException {
    constructor(message: String) : super(message)
    constructor(t: Throwable) : super(t)
}