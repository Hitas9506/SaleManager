package com.example.salemanager.feature.assistant

import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.assistant.SourceRef
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.SupplierRepository
import java.time.format.DateTimeFormatter

sealed interface AssistantLink {
    data object Overview : AssistantLink
    data object Stock : AssistantLink
    data object Debts : AssistantLink
    data object Purchase : AssistantLink
    data class ProductDetail(val productId: String) : AssistantLink
    data class CustomerDetail(val customerId: String) : AssistantLink
}

data class RevenueCardData(
    val periodLabel: String,
    val revenue: Long,
    val grossProfit: Long,
    val invoiceCount: Int,
    val debtIssued: Long,
)

data class SourceCard(
    val title: String,
    val subtitle: String,
    val productId: String? = null,
    val link: AssistantLink? = null,
    val linkLabel: String = "",
    val revenueData: RevenueCardData? = null,
)

class SourceCardMapper(
    private val products: ProductRepository,
    private val customers: CustomerRepository,
    @Suppress("UNUSED_PARAMETER") private val suppliers: SupplierRepository,
) {
    private val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    suspend fun map(ref: SourceRef): SourceCard? = when (ref) {
        is SourceRef.ProductRef -> {
            val product = products.get(ref.productId) ?: return null
            SourceCard(
                title = product.name,
                subtitle = "Tồn: ${Quantities.format(product.stockBase, product.units)}",
                productId = product.id,
                link = AssistantLink.ProductDetail(product.id),
                linkLabel = "Xem sản phẩm",
            )
        }
        is SourceRef.SummaryRef -> {
            val periodLabel = if (ref.from == ref.to) {
                "Doanh thu ${dateFmt.format(ref.from)}"
            } else {
                "Doanh thu ${dateFmt.format(ref.from)} - ${dateFmt.format(ref.to)}"
            }
            SourceCard(
                title = periodLabel,
                subtitle = "${VndFormat.format(ref.revenue)} đ · ${ref.invoiceCount} hóa đơn",
                productId = null,
                link = AssistantLink.Overview,
                linkLabel = "Xem trang doanh thu",
                revenueData = RevenueCardData(
                    periodLabel = periodLabel,
                    revenue = ref.revenue,
                    grossProfit = ref.grossProfit,
                    invoiceCount = ref.invoiceCount,
                    debtIssued = ref.debtIssued,
                ),
            )
        }
        is SourceRef.PartyRef -> when (ref.type) {
            PartyType.CUSTOMER -> {
                val c = customers.getCustomer(ref.partyId) ?: return null
                SourceCard(
                    title = c.name,
                    subtitle = "Còn nợ: ${VndFormat.format(c.balance)} đ",
                    productId = null,
                    link = AssistantLink.CustomerDetail(c.id),
                    linkLabel = "Xem công nợ",
                )
            }
            PartyType.SUPPLIER -> null
        }
    }
}
