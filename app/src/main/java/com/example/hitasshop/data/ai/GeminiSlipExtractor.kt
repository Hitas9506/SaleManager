package com.example.hitasshop.data.ai

import com.example.hitasshop.domain.assistant.ModelException
import com.example.hitasshop.domain.slip.SlipExtractor
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

class GeminiSlipExtractor(
    private val modelName: String = AssistantConfig.MODEL,
) : SlipExtractor {
    override suspend fun extract(jpeg: ByteArray): Result<String> = try {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            systemInstruction = content { text(SLIP_SYSTEM_PROMPT) },
        )
        val prompt = content {
            inlineData(jpeg, "image/jpeg")
            text("Đọc phiếu hàng viết tay trong ảnh và trả JSON đúng cấu trúc.")
        }
        val response = withTimeout(AssistantConfig.REQUEST_TIMEOUT_MS) {
            model.generateContent(prompt)
        }
        val body = response.text?.trim().orEmpty()
        if (body.isEmpty()) {
            Result.failure(IllegalStateException("AI không trả về dữ liệu phiếu"))
        } else {
            Result.success(body)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(ModelException(FailureMapper.map(e), e))
    }

    private companion object {
        val SLIP_SYSTEM_PROMPT = """
            Bạn là bộ trích xuất phiếu bán hàng viết tay cho cửa hàng điện nước.
            CHỈ trả về MỘT đối tượng JSON hợp lệ, không giải thích thêm.
            Định dạng JSON:
            {
              "isSlip": true,
              "customerName": "",
              "lines": [
                {
                  "text": "nguyên văn dòng viết tay",
                  "name": "tên mặt hàng chuẩn hóa ngắn gọn",
                  "qty": "số lượng dạng số hoặc thập phân",
                  "unit": "đơn vị (m, cuộn, cái, ống, hộp, bộ, hoặc rỗng nếu không rõ)",
                  "confidence": 0.9
                }
              ]
            }
            Nếu ảnh không phải phiếu mua/bán hàng hoặc đơn hàng viết tay, trả:
            {"isSlip": false, "customerName": "", "lines": []}
        """.trimIndent()
    }
}
