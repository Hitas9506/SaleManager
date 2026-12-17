package com.example.salemanager.domain.slip

class FakeExtractor(private val answers: List<Result<String>>) : SlipExtractor {
    constructor(a1: Result<String>) : this(listOf(a1))
    constructor(a1: Result<String>, a2: Result<String>) : this(listOf(a1, a2))
    constructor(a1: Result<String>, a2: Result<String>, a3: Result<String>) : this(listOf(a1, a2, a3))

    var calls = 0
        private set

    var lastMode: SlipMode? = null
        private set

    override suspend fun extract(jpeg: ByteArray, mode: SlipMode): Result<String> {
        lastMode = mode
        val index = calls.coerceAtMost((answers.size - 1).coerceAtLeast(0))
        calls++
        return answers[index]
    }
}
