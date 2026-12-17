package com.example.salemanager.core

import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.StoreEvent
import com.example.salemanager.domain.model.StoreEventType
import com.example.salemanager.domain.repo.StoreEventRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StoreEventPublisher @Inject constructor(
    private val repo: StoreEventRepository,
    private val session: StoreSession,
    private val deviceIdProvider: DeviceIdProvider,
) {
    private fun actorInfo(): Pair<String, String> {
        val user = session.currentUser.value
        val uid = user?.uid.orEmpty()
        val name = user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore('@')
            ?: "Nhân viên"
        return uid to name
    }

    suspend fun publishSale(invoice: SaleInvoice) {
        val (uid, actorName) = actorInfo()
        if (uid.isBlank()) return
        val isCredit = invoice.debt > 0L
        val customer = invoice.customerName.ifBlank { "Khách lẻ" }
        val title = if (isCredit) {
            "Đơn ghi nợ mới · ${VndFormat.format(invoice.debt)} đ"
        } else {
            "Đơn bán mới · ${VndFormat.format(invoice.total)} đ"
        }
        val body = "$actorName vừa lập đơn ${invoice.number} ($customer)"
        runCatching {
            repo.publish(
                StoreEvent(
                    id = "sale_${invoice.number}",
                    type = if (isCredit) StoreEventType.CREDIT_SALE else StoreEventType.SALE,
                    title = title,
                    body = body,
                    actorUid = uid,
                    actorName = actorName,
                    deviceId = deviceIdProvider.deviceId,
                    refId = invoice.number,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun publishPurchase(invoice: PurchaseInvoice) {
        val (uid, actorName) = actorInfo()
        if (uid.isBlank()) return
        val title = "Phiếu nhập mới · ${VndFormat.format(invoice.total)} đ"
        val body = "$actorName vừa nhập phiếu ${invoice.number}"
        runCatching {
            repo.publish(
                StoreEvent(
                    id = "purchase_${invoice.number}",
                    type = StoreEventType.PURCHASE,
                    title = title,
                    body = body,
                    actorUid = uid,
                    actorName = actorName,
                    deviceId = deviceIdProvider.deviceId,
                    refId = invoice.number,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun publishPayment(partyName: String, amount: Long, paymentId: String) {
        val (uid, actorName) = actorInfo()
        if (uid.isBlank() || amount <= 0L) return
        val targetName = partyName.ifBlank { "khách hàng" }
        val title = "Thu công nợ · ${VndFormat.format(amount)} đ"
        val body = "$actorName vừa thu nợ của $targetName"
        runCatching {
            repo.publish(
                StoreEvent(
                    id = "pay_${paymentId.ifBlank { System.currentTimeMillis() }}",
                    type = StoreEventType.PAYMENT,
                    title = title,
                    body = body,
                    actorUid = uid,
                    actorName = actorName,
                    deviceId = deviceIdProvider.deviceId,
                    refId = paymentId,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }
}
