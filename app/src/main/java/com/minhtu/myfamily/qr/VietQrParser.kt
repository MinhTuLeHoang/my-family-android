package com.minhtu.myfamily.qr

/**
 * Pure-Kotlin EMVCo TLV parser for Vietnamese bank QR (VietQR / NAPAS) payloads.
 * Extracts bank BIN, account number, and optional account holder name.
 */
object VietQrParser {

    fun parse(rawPayload: String?): VietQrInfo? {
        val payload = rawPayload?.trim().orEmpty()
        if (payload.length < 10) return null

        val rootTags = parseTlv(payload)
        if (rootTags.isEmpty()) return null

        // Tag 38 holds Merchant Account Information for NAPAS / VietQR
        val merchantInfoRaw = rootTags["38"] ?: return null
        val merchantTags = parseTlv(merchantInfoRaw)

        // Sub-tag 01 holds beneficiary bank BIN (00) + account number (01)
        val beneficiaryRaw = merchantTags["01"] ?: return null
        val beneficiaryTags = parseTlv(beneficiaryRaw)

        val bankBin = beneficiaryTags["00"]?.trim().orEmpty()
        val accountNumber = beneficiaryTags["01"]?.trim().orEmpty()
        if (bankBin.isEmpty() && accountNumber.isEmpty()) return null

        val accountName = rootTags["59"]?.trim().orEmpty()
        val bankInfo = VietnameseBankDirectory.findByBin(bankBin)

        return VietQrInfo(
            bankBin = bankBin,
            accountNumber = accountNumber,
            accountName = accountName,
            bankInfo = bankInfo
        )
    }

    /**
     * Parses EMVCo TLV formatted string into a map of 2-char tag ID -> value.
     */
    internal fun parseTlv(input: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        var idx = 0
        while (idx + 4 <= input.length) {
            val tag = input.substring(idx, idx + 2)
            val lenStr = input.substring(idx + 2, idx + 4)
            val len = lenStr.toIntOrNull() ?: break
            val valueStart = idx + 4
            val valueEnd = valueStart + len
            if (len < 0 || valueEnd > input.length) break
            result[tag] = input.substring(valueStart, valueEnd)
            idx = valueEnd
        }
        return result
    }
}
