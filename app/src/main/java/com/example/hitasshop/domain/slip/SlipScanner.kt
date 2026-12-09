package com.example.hitasshop.domain.slip

import com.example.hitasshop.domain.assistant.DailyQuota
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.repo.ProductRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

interface SlipExtractor {
    suspend fun extract(jpeg: ByteArray): Result<String>
}

sealed interface ScanOutcome {
    data class Ready(val lines: List<ReviewLine>, val customerName: String) : ScanOutcome
    data class BadImage(val issue: QualityIssue) : ScanOutcome
    data object NotASlip : ScanOutcome
    data object QuotaExceeded : ScanOutcome
    data class Failed(val reason: String) : ScanOutcome
}

class SlipScanner(
    private val extractor: SlipExtractor,
    private val products: ProductRepository,
    private val quota: DailyQuota,
    private val quality: (ByteArray) -> QualityReport,
) {
    suspend fun scan(jpeg: ByteArray, tier: PriceTier = PriceTier.RETAIL): ScanOutcome {
        val report = quality(jpeg)
        if (!report.ok) {
            return ScanOutcome.BadImage(report.issue ?: QualityIssue.TOO_SMALL)
        }
        if (!quota.tryAcquire()) {
            return ScanOutcome.QuotaExceeded
        }

        return try {
            val firstExtract = extractor.extract(jpeg)
            val err1 = firstExtract.exceptionOrNull()
            if (err1 != null) {
                if (err1 is CancellationException) throw err1
                return ScanOutcome.Failed(err1.message ?: "Không đọc được phiếu")
            }

            val parsedFirst = SlipParser.parse(firstExtract.getOrThrow())
            val slip = if (parsedFirst.isSuccess) {
                parsedFirst.getOrThrow()
            } else {
                val secondExtract = extractor.extract(jpeg)
                val err2 = secondExtract.exceptionOrNull()
                if (err2 != null) {
                    if (err2 is CancellationException) throw err2
                    return ScanOutcome.Failed(err2.message ?: "Không đọc được phiếu")
                }
                SlipParser.parse(secondExtract.getOrThrow()).getOrElse { parseErr ->
                    return ScanOutcome.Failed(parseErr.message ?: "Dữ liệu phiếu không hợp lệ")
                }
            }

            if (!slip.isSlip || slip.lines.isEmpty()) {
                return ScanOutcome.NotASlip
            }

            val catalog = products.observeAll().first()
            val reviewLines = SlipMatcher.match(slip, catalog, tier)
            ScanOutcome.Ready(lines = reviewLines, customerName = slip.customerName)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            ScanOutcome.Failed(t.message ?: "Lỗi quét phiếu")
        }
    }
}
