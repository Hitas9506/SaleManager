package com.example.salemanager.domain.assistant

class FakeGateway(private val replies: List<Result<ModelReply>>) : ModelGateway {
    constructor(r1: Result<ModelReply>) : this(listOf(r1))
    constructor(r1: Result<ModelReply>, r2: Result<ModelReply>) : this(listOf(r1, r2))
    constructor(r1: Result<ModelReply>, r2: Result<ModelReply>, r3: Result<ModelReply>) : this(listOf(r1, r2, r3))

    var calls: Int = 0
        private set
    val systems = mutableListOf<String>()
    val histories = mutableListOf<List<ModelMessage>>()
    var before: suspend () -> Unit = {}

    override suspend fun generate(
        system: String,
        history: List<ModelMessage>,
        tools: List<ToolSpec>,
    ): Result<ModelReply> {
        before()
        val idx = calls.coerceAtMost((replies.size - 1).coerceAtLeast(0))
        calls++
        systems += system
        histories += history
        return replies[idx]
    }
}
