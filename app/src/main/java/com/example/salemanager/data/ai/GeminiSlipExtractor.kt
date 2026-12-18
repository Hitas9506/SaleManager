package com.example.salemanager.data.ai

import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.domain.slip.SlipExtractor
import com.example.salemanager.domain.slip.SlipMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

class GeminiSlipExtractor(
    private val modelName: String = AssistantConfig.MODEL,
) : SlipExtractor {
    override suspend fun extract(jpeg: ByteArray, mode: SlipMode): Result<String> = try {
        val sysPrompt = if (mode == SlipMode.PURCHASE) PURCHASE_SYSTEM_PROMPT else SLIP_SYSTEM_PROMPT
        val userText = if (mode == SlipMode.PURCHASE) {
            "Đọc hóa đơn nhập hàng trong ảnh và trả JSON đúng cấu trúc, gồm tên nhà cung cấp, đơn giá, phần trăm chiết khấu (%CK) và thành tiền từng dòng."
        } else {
            "Đọc phiếu hàng viết tay trong ảnh và trả JSON đúng cấu trúc."
        }
        val candidates = (listOf(modelName) + AssistantConfig.FALLBACK_MODELS).distinct()
        var body = ""
        var lastError: Exception? = null
        for (targetModel in candidates) {
            try {
                body = extractWithModel(targetModel, sysPrompt, userText, jpeg)
                lastError = null
                break
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                val mapped = FailureMapper.map(e)
                if (mapped == AssistantFailure.Offline || mapped == AssistantFailure.Unauthorized) {
                    throw e
                }
            }
        }
        if (lastError != null) throw lastError
        if (com.example.salemanager.BuildConfig.DEBUG) {
            android.util.Log.d("SaleManagerAI", "GeminiSlipExtractor raw (${body.length} chars): ${body.take(300)}")
        }
        if (body.isEmpty()) {
            Result.failure(IllegalStateException("AI không trả về dữ liệu phiếu"))
        } else {
            Result.success(body)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        if (com.example.salemanager.BuildConfig.DEBUG) {
            android.util.Log.e("SaleManagerAI", "GeminiSlipExtractor.extract failed (model=$modelName, mode=$mode)", e)
        }
        Result.failure(IllegalStateException(friendlyMessage(FailureMapper.map(e)), e))
    }

    private suspend fun extractWithModel(
        targetModel: String,
        sysPrompt: String,
        userText: String,
        jpeg: ByteArray,
    ): String {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = targetModel,
            systemInstruction = content { text(sysPrompt) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
            },
        )
        val prompt = content {
            inlineData(jpeg, "image/jpeg")
            text(userText)
        }
        val response = withTimeout(AssistantConfig.REQUEST_TIMEOUT_MS) {
            model.generateContent(prompt)
        }
        return response.text?.trim().orEmpty()
    }

    private fun friendlyMessage(failure: AssistantFailure): String = when (failure) {
        AssistantFailure.Offline -> "Không có mạng nên chưa đọc được phiếu. Kiểm tra kết nối rồi thử lại."
        AssistantFailure.Timeout -> "AI phản hồi quá lâu. Bạn thử chụp lại hoặc thử lại sau ít phút."
        AssistantFailure.RateLimited -> "AI đang quá tải. Vui lòng thử lại sau ít phút."
        AssistantFailure.Unauthorized -> "Dịch vụ AI chưa được cấp quyền. Hãy báo người quản trị."
        AssistantFailure.InvalidResponse -> "AI trả về dữ liệu không đọc được. Hãy chụp lại rõ hơn."
        is AssistantFailure.Server -> "Máy chủ AI đang gặp sự cố. Vui lòng thử lại sau."
        is AssistantFailure.Unknown -> "Không đọc được phiếu. Hãy chụp lại rõ hơn."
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
            Lưu ý viết tắt thường gặp trên phiếu viết tay điện nước: dd = dây điện, bk = băng keo, oc = ổ cắm, ct = công tắc, da = đế âm, cb/at = aptomat/CB, rg = ruột gà, bd = bóng đèn, td = tủ điện, bt = băng tan. Giữ nguyên văn chữ viết tay ở "text" và chuẩn hóa rõ tên hàng ở "name".
            Nếu ảnh không phải phiếu mua/bán hàng hoặc đơn hàng viết tay, trả:
            {"isSlip": false, "customerName": "", "lines": []}
        """.trimIndent()

        val PURCHASE_SYSTEM_PROMPT = """
            Bạn là bộ trích xuất hóa đơn nhập hàng (hóa đơn bán lẻ/phiếu giao hàng từ nhà cung cấp) cho cửa hàng điện nước.
            CHỈ trả về MỘT đối tượng JSON hợp lệ, không giải thích thêm.
            Định dạng JSON:
            {
              "isSlip": true,
              "supplierName": "tên nhà cung cấp hoặc rỗng nếu không rõ",
              "lines": [
                {
                  "text": "nguyên văn dòng hàng",
                  "name": "tên mặt hàng chuẩn hóa ngắn gọn",
                  "qty": "số lượng dạng số hoặc thập phân",
                  "unit": "đơn vị (cuộn, cái, hộp, thùng, m, ống, bộ, hoặc rỗng nếu không rõ)",
                  "unitCost": 128000,
                  "discountPercent": 52,
                  "lineTotal": 737280,
                  "confidence": 0.9
                }
              ]
            }
            Lưu ý từng cột số:
            - unitCost: đơn giá trên cột Đơn giá (số nguyên VND, chưa trừ chiết khấu nếu hóa đơn có cột %CK; để null nếu không có).
            - discountPercent: phần trăm chiết khấu trên cột %CK / CK / Chiết khấu (số từ 0 đến 100, ví dụ 52 hoặc 42.5, không ghi %; trả 0 nếu không có).
            - lineTotal: thành tiền trên cột Thành tiền (số nguyên VND, hoặc null nếu không có).
            Nếu ảnh không phải hóa đơn nhập hàng hoặc phiếu giao hàng, trả:
            {"isSlip": false, "supplierName": "", "lines": []}
        """.trimIndent()
    }
}
