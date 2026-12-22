package com.example.data

import android.net.Uri
import java.util.Locale

data class BankPaymentSpec(
    val currency: String,
    val countryName: String,
    val sectionTitle: String,
    val badgeLabel: String,
    val instantPayLabel: String,
    val instantPayPlaceholder: String,
    val accountNumberLabel: String,
    val accountNumberPlaceholder: String,
    val bankCodeLabel: String,
    val bankCodePlaceholder: String,
    val qrTitle: String,
    val qrScanHint: String,
    val standeeFooter: String,
    val primaryActionLabel: String,
    val supportsUpiAppLaunch: Boolean,
    val requiresAtInInstantId: Boolean,
) {
    companion object {
        fun forCurrency(currency: String): BankPaymentSpec = when (currency.uppercase(Locale.ROOT)) {
            "INR" -> BankPaymentSpec(
                currency = "INR",
                countryName = "India",
                sectionTitle = "India payment & UPI details (optional)",
                badgeLabel = "UPI",
                instantPayLabel = "UPI ID",
                instantPayPlaceholder = "e.g. name@okaxis or 9876543210@ybl",
                accountNumberLabel = "Account number",
                accountNumberPlaceholder = "e.g. 50100123456789",
                bankCodeLabel = "IFSC code",
                bankCodePlaceholder = "e.g. HDFC0001234",
                qrTitle = "UPI Payment QR",
                qrScanHint = "Scan with Google Pay, PhonePe, Paytm, or BHIM",
                standeeFooter = "Scan with Google Pay · PhonePe · Paytm · BHIM",
                primaryActionLabel = "Pay via UPI app",
                supportsUpiAppLaunch = true,
                requiresAtInInstantId = true,
            )
            "SAR" -> BankPaymentSpec(
                currency = "SAR",
                countryName = "Saudi Arabia",
                sectionTitle = "Saudi bank & IBAN details (optional)",
                badgeLabel = "IBAN",
                instantPayLabel = "STC Pay / Mobile (optional)",
                instantPayPlaceholder = "e.g. +966 5X XXX XXXX",
                accountNumberLabel = "IBAN",
                accountNumberPlaceholder = "e.g. SA03 8000 0000 6080 1016 7519",
                bankCodeLabel = "SWIFT / BIC code",
                bankCodePlaceholder = "e.g. RJHISARI",
                qrTitle = "Bank & IBAN QR",
                qrScanHint = "Scan to copy Saudi IBAN, SWIFT & STC Pay details",
                standeeFooter = "Saudi Bank Transfer · IBAN / SWIFT / STC Pay",
                primaryActionLabel = "Copy details",
                supportsUpiAppLaunch = false,
                requiresAtInInstantId = false,
            )
            "AED" -> BankPaymentSpec(
                currency = "AED",
                countryName = "UAE",
                sectionTitle = "UAE bank & IBAN details (optional)",
                badgeLabel = "IBAN",
                instantPayLabel = "Aani / Mobile ID (optional)",
                instantPayPlaceholder = "e.g. +971 5X XXX XXXX",
                accountNumberLabel = "IBAN",
                accountNumberPlaceholder = "e.g. AE07 0331 2345 6789 0123 456",
                bankCodeLabel = "SWIFT / BIC code",
                bankCodePlaceholder = "e.g. EBILAEAD",
                qrTitle = "UAE Bank & IBAN QR",
                qrScanHint = "Scan to copy UAE IBAN, SWIFT & Aani details",
                standeeFooter = "UAE Bank Transfer · IBAN / SWIFT / Aani",
                primaryActionLabel = "Copy details",
                supportsUpiAppLaunch = false,
                requiresAtInInstantId = false,
            )
            "PKR" -> BankPaymentSpec(
                currency = "PKR",
                countryName = "Pakistan",
                sectionTitle = "Pakistan bank & Raast details (optional)",
                badgeLabel = "RAAST",
                instantPayLabel = "Raast ID / Mobile (optional)",
                instantPayPlaceholder = "e.g. 03001234567",
                accountNumberLabel = "IBAN / Account number",
                accountNumberPlaceholder = "e.g. PK36 SCBL 0000 0011 2345 6702",
                bankCodeLabel = "SWIFT / Branch code",
                bankCodePlaceholder = "e.g. HABBPKKA or 0123",
                qrTitle = "Bank & Raast QR",
                qrScanHint = "Scan to copy IBAN, SWIFT & Raast ID details",
                standeeFooter = "Pakistan Bank Transfer · Raast / IBAN / SWIFT",
                primaryActionLabel = "Copy details",
                supportsUpiAppLaunch = false,
                requiresAtInInstantId = false,
            )
            "USD" -> BankPaymentSpec(
                currency = "USD",
                countryName = "United States",
                sectionTitle = "US bank & SWIFT details (optional)",
                badgeLabel = "SWIFT",
                instantPayLabel = "Zelle / PayPal ID (optional)",
                instantPayPlaceholder = "e.g. name@email.com or phone",
                accountNumberLabel = "Account number",
                accountNumberPlaceholder = "e.g. 0123456789",
                bankCodeLabel = "Routing (ABA) / SWIFT code",
                bankCodePlaceholder = "e.g. 021000021 or CHASUS33",
                qrTitle = "Bank & Routing QR",
                qrScanHint = "Scan to copy Account, Routing (ABA) / SWIFT & Zelle",
                standeeFooter = "US Bank Transfer · Routing (ABA) / SWIFT / Zelle",
                primaryActionLabel = "Copy details",
                supportsUpiAppLaunch = false,
                requiresAtInInstantId = false,
            )
            "GBP" -> BankPaymentSpec(
                currency = "GBP",
                countryName = "United Kingdom",
                sectionTitle = "UK bank & SWIFT details (optional)",
                badgeLabel = "SORT",
                instantPayLabel = "Paym / Email ID (optional)",
                instantPayPlaceholder = "e.g. name@email.com or mobile",
                accountNumberLabel = "Account number / IBAN",
                accountNumberPlaceholder = "e.g. 12345678 or GB29 NWBK...",
                bankCodeLabel = "Sort code / SWIFT",
                bankCodePlaceholder = "e.g. 04-00-75 or NWBKGB2L",
                qrTitle = "UK Bank Transfer QR",
                qrScanHint = "Scan to copy Sort Code, Account No / IBAN & SWIFT",
                standeeFooter = "UK Bank Transfer · Sort Code / IBAN / SWIFT",
                primaryActionLabel = "Copy details",
                supportsUpiAppLaunch = false,
                requiresAtInInstantId = false,
            )
            "EUR" -> BankPaymentSpec(
                currency = "EUR",
                countryName = "Europe",
                sectionTitle = "SEPA / Euro bank details (optional)",
                badgeLabel = "SEPA",
                instantPayLabel = "PayPal / Instant ID (optional)",
                instantPayPlaceholder = "e.g. name@email.com",
                accountNumberLabel = "IBAN",
                accountNumberPlaceholder = "e.g. DE89 3704 0044 0532 0130 00",
                bankCodeLabel = "BIC / SWIFT code",
                bankCodePlaceholder = "e.g. COBADEFFXXX",
                qrTitle = "SEPA Payment QR",
                qrScanHint = "Scan with any European banking app (SEPA EPC QR)",
                standeeFooter = "SEPA Instant / Euro Bank Transfer · IBAN / BIC",
                primaryActionLabel = "Copy details",
                supportsUpiAppLaunch = false,
                requiresAtInInstantId = false,
            )
            else -> BankPaymentSpec(
                currency = currency,
                countryName = currency,
                sectionTitle = "International bank & SWIFT details (optional)",
                badgeLabel = "SWIFT",
                instantPayLabel = "Instant pay ID (optional)",
                instantPayPlaceholder = "e.g. phone, email, or handle",
                accountNumberLabel = "IBAN / Account number",
                accountNumberPlaceholder = "Enter IBAN or account number",
                bankCodeLabel = "SWIFT / BIC / IFSC code",
                bankCodePlaceholder = "e.g. SWIFT or bank code",
                qrTitle = "Bank Payment QR",
                qrScanHint = "Scan to copy bank transfer & SWIFT details",
                standeeFooter = "International Bank Transfer · IBAN / SWIFT",
                primaryActionLabel = "Copy details",
                supportsUpiAppLaunch = false,
                requiresAtInInstantId = false,
            )
        }
    }

    fun shortCodeLabel(): String = when (currency.uppercase(Locale.ROOT)) {
        "INR" -> "IFSC"
        "USD" -> "Routing / SWIFT"
        "GBP" -> "Sort / SWIFT"
        "EUR" -> "BIC / SWIFT"
        "PKR" -> "SWIFT / Branch"
        else -> "SWIFT"
    }

    fun shortAccountLabel(): String = when (currency.uppercase(Locale.ROOT)) {
        "SAR", "AED", "EUR" -> "IBAN"
        else -> "A/C"
    }

    fun shortInstantLabel(): String = when (currency.uppercase(Locale.ROOT)) {
        "INR" -> "UPI ID"
        "SAR" -> "STC Pay"
        "AED" -> "Aani ID"
        "PKR" -> "Raast ID"
        "USD" -> "Zelle / PayPal"
        "GBP" -> "Paym / ID"
        "EUR" -> "Instant ID"
        else -> "Instant ID"
    }

    fun buildQrPayload(
        account: LedgerAccount,
        amount: Double? = null,
        note: String? = null,
    ): String {
        val cleanCur = currency.uppercase(Locale.ROOT)
        val pa = account.upiId?.trim().orEmpty()
        val pn = account.accountHolder?.trim()?.takeIf { it.isNotEmpty() } ?: account.name
        val cleanAcc = account.accountNumber?.replace(" ", "")?.trim().orEmpty()
        val cleanCode = account.ifscCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }.orEmpty()

        // 1. India UPI standard QR URI
        if (cleanCur == "INR" && pa.contains("@")) {
            return buildString {
                append("upi://pay?pa=")
                append(Uri.encode(pa))
                append("&pn=")
                append(Uri.encode(pn))
                append("&cu=INR")
                if (amount != null && amount > 0.0) {
                    append("&am=")
                    append(String.format(Locale.US, "%.2f", LedgerMath.round2(amount)))
                }
                if (cleanNote.isNotEmpty()) {
                    append("&tn=")
                    append(Uri.encode(cleanNote.take(80)))
                }
            }
        }

        // 2. Europe SEPA EPC standard QR payload (when IBAN is provided)
        if (cleanCur == "EUR" && cleanAcc.length >= 15) {
            val amtLine = if (amount != null && amount > 0.0) {
                "EUR" + String.format(Locale.US, "%.2f", LedgerMath.round2(amount))
            } else {
                ""
            }
            return listOf(
                "BCD",
                "002",
                "1",
                "SCT",
                cleanCode.take(11),
                pn.take(70),
                cleanAcc.take(34),
                amtLine,
                "",
                "",
                cleanNote.take(70),
            ).joinToString("\n")
        }

        // 3. International scannable Bank Transfer Details QR
        return formatPaymentText(account, amount, note)
    }

    fun formatPaymentText(
        account: LedgerAccount,
        amount: Double? = null,
        note: String? = null,
    ): String = buildString {
        appendLine("Payment Details — ${account.name} ($countryName)")
        account.accountHolder?.takeIf { it.isNotBlank() }?.let { appendLine("Name: $it") }
        account.upiId?.takeIf { it.isNotBlank() }?.let { appendLine("${shortInstantLabel()}: $it") }
        account.accountNumber?.takeIf { it.isNotBlank() }?.let { appendLine("${shortAccountLabel()}: $it") }
        account.ifscCode?.takeIf { it.isNotBlank() }?.let { appendLine("${shortCodeLabel()}: $it") }
        if (amount != null && amount > 0.0) {
            appendLine("Amount: $currency ${LedgerMath.formatPlain(amount)}")
        }
        note?.trim()?.takeIf { it.isNotEmpty() }?.let { appendLine("Note: $it") }
    }.trim()
}
