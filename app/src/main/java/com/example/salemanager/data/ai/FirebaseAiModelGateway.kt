package com.example.salemanager.data.ai

import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.domain.assistant.ModelException
import com.example.salemanager.domain.assistant.ModelGateway
import com.example.salemanager.domain.assistant.ModelMessage
import com.example.salemanager.domain.assistant.ModelPart
import com.example.salemanager.domain.assistant.ModelReply
import com.example.salemanager.domain.assistant.ParamType
import com.example.salemanager.domain.assistant.Role
import com.example.salemanager.domain.assistant.ToolCall
import com.example.salemanager.domain.assistant.ToolParam
import com.example.salemanager.domain.assistant.ToolSpec
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject

class FirebaseAiModelGateway(
    private val modelName: String = AssistantConfig.MODEL,
) : ModelGateway {
    override suspend fun generate(
        system: String,
        history: List<ModelMessage>,
        tools: List<ToolSpec>,
    ): Result<ModelReply> {
        return try {
        val modelTools = if (tools.isEmpty()) {
            null
        } else {
            listOf(Tool.functionDeclarations(tools.map { it.toDeclaration() }))
        }
        val contents: List<Content> = history.map { it.toContent() }
        val candidates = (listOf(modelName) + AssistantConfig.FALLBACK_MODELS).distinct()
        var lastError: Exception? = null
        for (targetModel in candidates) {
            try {
                return Result.success(generateWithModel(targetModel, system, contents, modelTools))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                val mapped = FailureMapper.map(e)
                if (mapped == AssistantFailure.Offline || mapped == AssistantFailure.Unauthorized) {
                    throw e
                }
                if (com.example.salemanager.BuildConfig.DEBUG) {
                    android.util.Log.w("SaleManagerAI", "Model $targetModel failed ($mapped), trying next fallback")
                }
            }
        }
        throw lastError ?: IllegalStateException("No AI model available")
    } catch (tce: TimeoutCancellationException) {
        if (com.example.salemanager.BuildConfig.DEBUG) {
            android.util.Log.e("SaleManagerAI", "FirebaseAiModelGateway.generate timeout (model=$modelName)", tce)
        }
        Result.failure(ModelException(AssistantFailure.Timeout, tce))
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        if (com.example.salemanager.BuildConfig.DEBUG) {
            android.util.Log.e("SaleManagerAI", "FirebaseAiModelGateway.generate failed (model=$modelName)", e)
        }
        Result.failure(ModelException(FailureMapper.map(e), e))
    }
    }

    private suspend fun generateWithModel(
        targetModel: String,
        system: String,
        contents: List<Content>,
        modelTools: List<Tool>?,
    ): ModelReply {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = targetModel,
            systemInstruction = content { text(system) },
            tools = modelTools,
        )
        val response = withTimeout(AssistantConfig.REQUEST_TIMEOUT_MS) {
            model.generateContent(contents)
        }
        val calls = response.functionCalls
        if (com.example.salemanager.BuildConfig.DEBUG) {
            android.util.Log.d("SaleManagerAI", "FirebaseAiModelGateway.generate ok (model=$targetModel, calls=${calls.size}, textLen=${response.text?.length ?: 0})")
        }
        return if (calls.isNotEmpty()) {
            val modelContent = response.candidates.firstOrNull()?.content
            ModelReply.Calls(
                calls.mapIndexed { idx, call ->
                    ToolCall(
                        name = call.name,
                        args = JsonObject(call.args),
                        rawModelContent = if (idx == 0) modelContent else null,
                    )
                },
            )
        } else {
            ModelReply.Text(response.text.orEmpty())
        }
    }

    private fun ToolSpec.toDeclaration(): FunctionDeclaration {
        val schemaMap = params.associate { it.name to it.toSchema() }
        val optional = params.filter { !it.required }.map { it.name }
        return FunctionDeclaration(
            name = name,
            description = description,
            parameters = schemaMap,
            optionalParameters = optional,
        )
    }

    private fun ToolParam.toSchema(): Schema = when {
        enumValues.isNotEmpty() -> Schema.enumeration(enumValues, description)
        type == ParamType.INTEGER -> Schema.integer(description)
        else -> Schema.string(description)
    }

    private fun ModelMessage.toContent(): Content {
        val preserved = parts.firstNotNullOfOrNull { (it as? ModelPart.FunctionCall)?.rawModelContent as? Content }
        if (preserved != null) return preserved
        val modelParts = this.parts
        return content(
            role = if (role == Role.USER) "user" else "model",
        ) {
            for (p in modelParts) {
                when (p) {
                    is ModelPart.Text -> text(p.text)
                    is ModelPart.Image -> inlineData(p.jpeg, "image/jpeg")
                    is ModelPart.FunctionCall -> part(FunctionCallPart(p.name, p.args))
                    is ModelPart.FunctionResponse -> part(FunctionResponsePart(p.name, p.response))
                }
            }
        }
    }
}
