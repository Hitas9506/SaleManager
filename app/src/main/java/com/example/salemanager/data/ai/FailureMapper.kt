package com.example.salemanager.data.ai

import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.domain.assistant.ModelException
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.InvalidLocationException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import kotlinx.coroutines.TimeoutCancellationException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException

object FailureMapper {
    fun map(t: Throwable): AssistantFailure {
        var cursor: Throwable? = t
        val visited = hashSetOf<Throwable>()
        while (cursor != null && visited.add(cursor)) {
            when (cursor) {
                is ModelException -> return cursor.failure
                is TimeoutCancellationException,
                is SocketTimeoutException,
                is TimeoutException,
                is RequestTimeoutException,
                -> return AssistantFailure.Timeout
                is UnknownHostException,
                is ConnectException,
                -> return AssistantFailure.Offline
                is QuotaExceededException -> return AssistantFailure.RateLimited
                is ServerException -> return if (cursor.message?.contains("app check", ignoreCase = true) == true) {
                    AssistantFailure.Unauthorized
                } else {
                    AssistantFailure.Server(null)
                }
                is InvalidAPIKeyException,
                is ServiceDisabledException,
                is UnsupportedUserLocationException,
                is InvalidLocationException,
                -> return AssistantFailure.Unauthorized
                is SerializationException,
                is ResponseStoppedException,
                is ContentBlockedException,
                is PromptBlockedException,
                -> return AssistantFailure.InvalidResponse
            }
            cursor = cursor.cause
        }
        return AssistantFailure.Unknown(t.message)
    }
}
