package com.example.salemanager.feature.settings

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

val LocalOpenSettings = staticCompositionLocalOf<() -> Unit> { {} }

data class BankPreset(
    val shortName: String,
    val fullName: String,
    val bin: String,
)

data class BankAccountInfo(
    val bankShortName: String,
    val bankBin: String,
    val accountNumber: String,
    val accountName: String,
) {
    val isConfigured: Boolean
        get() = bankBin.filter(Char::isDigit).length == 6 && accountNumber.trim().isNotEmpty()
}

object VietnameseBanks {
    val ALL: List<BankPreset> = listOf(
        BankPreset("Vietcombank", "Ngân hàng TMCP Ngoại thương Việt Nam", "970436"),
        BankPreset("MB Bank", "Ngân hàng TMCP Quân đội", "970422"),
        BankPreset("Techcombank", "Ngân hàng TMCP Kỹ thương Việt Nam", "970407"),
        BankPreset("VietinBank", "Ngân hàng TMCP Công thương Việt Nam", "970415"),
        BankPreset("BIDV", "Ngân hàng TMCP Đầu tư và Phát triển VN", "970418"),
        BankPreset("Agribank", "Ngân hàng Nông nghiệp và PTNT VN", "970405"),
        BankPreset("ACB", "Ngân hàng TMCP Á Châu", "970416"),
        BankPreset("VPBank", "Ngân hàng TMCP Việt Nam Thịnh Vượng", "970432"),
        BankPreset("TPBank", "Ngân hàng TMCP Tiên Phong", "970423"),
        BankPreset("Sacombank", "Ngân hàng TMCP Sài Gòn Thương Tín", "970403"),
        BankPreset("VIB", "Ngân hàng TMCP Quốc tế Việt Nam", "970441"),
        BankPreset("HDBank", "Ngân hàng TMCP Phát triển TP.HCM", "970437"),
        BankPreset("SHB", "Ngân hàng TMCP Sài Gòn - Hà Nội", "970443"),
        BankPreset("OCB", "Ngân hàng TMCP Phương Đông", "970448"),
    )
}

object BankSettingsPrefs {
    private const val PREFS = "hitas_bank_settings"
    private const val KEY_BANK_NAME = "bank_short_name"
    private const val KEY_BANK_BIN = "bank_bin"
    private const val KEY_ACCOUNT_NO = "account_number"
    private const val KEY_ACCOUNT_NAME = "account_name"

    fun load(context: Context): BankAccountInfo? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val bin = prefs.getString(KEY_BANK_BIN, null).orEmpty()
        val acct = prefs.getString(KEY_ACCOUNT_NO, null).orEmpty()
        if (bin.isBlank() || acct.isBlank()) return null
        return BankAccountInfo(
            bankShortName = prefs.getString(KEY_BANK_NAME, "").orEmpty(),
            bankBin = bin,
            accountNumber = acct,
            accountName = prefs.getString(KEY_ACCOUNT_NAME, "").orEmpty(),
        )
    }

    fun save(context: Context, info: BankAccountInfo) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BANK_NAME, info.bankShortName.trim())
            .putString(KEY_BANK_BIN, info.bankBin.filter(Char::isDigit).take(6))
            .putString(KEY_ACCOUNT_NO, info.accountNumber.trim())
            .putString(KEY_ACCOUNT_NAME, info.accountName.trim().uppercase())
            .apply()
    }
}
