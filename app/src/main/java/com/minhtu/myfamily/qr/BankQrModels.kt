package com.minhtu.myfamily.qr

data class BankInfo(
    val bin: String,
    val shortCode: String,
    val displayName: String,
    val brandColorHex: String
)

data class VietQrInfo(
    val bankBin: String,
    val accountNumber: String,
    val accountName: String = "",
    val bankInfo: BankInfo? = null
)

data class BankQrItem(
    val id: String,
    val bankBin: String,
    val bankName: String,
    val bankCode: String,
    val brandColorHex: String,
    val accountNumber: String,
    val accountName: String,
    val label: String,
    val payload: String,
    val isDefault: Boolean,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

object VietnameseBankDirectory {
    val banks: List<BankInfo> = listOf(
        BankInfo("970407", "TCB", "Techcombank", "#E11D48"),
        BankInfo("970436", "VCB", "Vietcombank", "#006B3C"),
        BankInfo("970422", "MB", "MB Bank", "#1D4ED8"),
        BankInfo("970415", "CTG", "VietinBank", "#0284C7"),
        BankInfo("970418", "BIDV", "BIDV", "#0F766E"),
        BankInfo("970416", "ACB", "ACB", "#1E40AF"),
        BankInfo("970423", "TPB", "TPBank", "#7C3AED"),
        BankInfo("970432", "VPB", "VPBank", "#15803D"),
        BankInfo("970403", "STB", "Sacombank", "#0369A1"),
        BankInfo("970437", "HDB", "HDBank", "#DC2626"),
        BankInfo("970441", "VIB", "VIB", "#0284C7"),
        BankInfo("970448", "OCB", "OCB", "#059669"),
        BankInfo("970426", "MSB", "MSB", "#EA580C"),
        BankInfo("970443", "SHB", "SHB", "#D97706"),
        BankInfo("970431", "EIB", "Eximbank", "#0E7490"),
        BankInfo("970405", "VBA", "Agribank", "#991B1B"),
        BankInfo("970424", "SHBVN", "Shinhan Bank", "#2563EB"),
        BankInfo("970454", "BVB", "BVBank", "#4F46E5"),
        BankInfo("970449", "LPB", "LPBank", "#B45309"),
        BankInfo("970429", "SCB", "SCB", "#1D4ED8"),
        BankInfo("970438", "BVBANK", "Bảo Việt", "#1E3A8A"),
        BankInfo("970414", "OJB", "OceanBank", "#0284C7"),
        BankInfo("970425", "ABB", "ABBank", "#0F766E"),
        BankInfo("970428", "NAB", "Nam A Bank", "#CA8A04"),
        BankInfo("970419", "NCB", "NCB", "#1D4ED8"),
        BankInfo("970440", "SEAB", "SeABank", "#DC2626"),
        BankInfo("970409", "BAB", "Bac A Bank", "#0F766E"),
        BankInfo("970452", "KLB", "KienlongBank", "#0D9488"),
        BankInfo("970427", "VAB", "VietABank", "#2563EB"),
        BankInfo("970433", "VIETBANK", "VietBank", "#0E7490")
    )

    private val byBin: Map<String, BankInfo> = banks.associateBy { it.bin }

    fun findByBin(bin: String?): BankInfo? {
        if (bin.isNullOrBlank()) return null
        return byBin[bin.trim()]
    }

    fun deriveShortCode(bankName: String): String {
        val clean = bankName.trim()
        if (clean.isEmpty()) return "QR"
        val known = banks.firstOrNull {
            it.displayName.equals(clean, ignoreCase = true) ||
                it.shortCode.equals(clean, ignoreCase = true)
        }
        if (known != null) return known.shortCode
        val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return if (words.size >= 2) {
            words.take(4).joinToString("") { it.first().uppercaseChar().toString() }
        } else {
            clean.take(4).uppercase()
        }
    }
}
