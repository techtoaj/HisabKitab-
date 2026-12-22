package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BankPaymentSpec
import com.example.data.LedgerAccount
import com.example.pdf.UpiQrHelper
import com.example.ui.theme.LightHeroBg
import com.example.ui.theme.LightInk
import com.example.ui.theme.LightLine
import com.example.ui.theme.LightMuted
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ReceiptPaperLight
import com.example.ui.theme.SoraFontFamily
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.ledgerColors
import kotlinx.coroutines.launch

@Composable
fun UpiQrPaymentDialog(
    accounts: List<LedgerAccount>,
    currency: String = "INR",
    initialAccountId: String? = null,
    initialAmount: String = "",
    initialNote: String = "",
    targetPhone: String? = null,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
) {
    if (accounts.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ledgerColors = MaterialTheme.ledgerColors
    val spec = remember(currency) { BankPaymentSpec.forCurrency(currency) }

    var selectedAccountId by remember(accounts, initialAccountId) {
        mutableStateOf(
            accounts.firstOrNull { it.id == initialAccountId }?.id
                ?: accounts.firstOrNull { it.hasUpi() }?.id
                ?: accounts.first().id
        )
    }
    val account = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.first()

    var amountRaw by remember(initialAmount) { mutableStateOf(initialAmount) }
    var noteText by remember(initialNote) { mutableStateOf(initialNote) }
    var busyMode by remember { mutableStateOf<String?>(null) }

    val parsedAmount = remember(amountRaw) {
        amountRaw.replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
    }
    val qrPayload = remember(account, currency, parsedAmount, noteText) {
        UpiQrHelper.buildQrPayload(account, currency, parsedAmount, noteText)
    }
    val canLaunchUpiApp = spec.supportsUpiAppLaunch && qrPayload.startsWith("upi://")
    val qrBitmap = remember(qrPayload) {
        if (qrPayload.isNotBlank()) UpiQrHelper.generateQrBitmap(qrPayload, 560) else null
    }

    fun copyToClipboard(label: String, text: String, toast: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        onNotify(toast)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (accounts.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = acc.id == account.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name) },
                            shape = RoundedCornerShape(999.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("upi_account_chip_${acc.id}"),
                        )
                    }
                }
            }

            // White Payment Standee Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ReceiptPaperLight,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upi_qr_card"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Brand header strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ledgerColors.heroStart, ledgerColors.heroEnd)
                                )
                            )
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ReceiptPaperLight,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.app_logo),
                                contentDescription = stringResource(R.string.cd_brand_logo),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.padding(4.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.accountHolder?.takeIf { it.isNotBlank() } ?: account.name,
                                fontFamily = SoraFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = ledgerColors.heroInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${account.name} \u00B7 ${spec.qrTitle}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = ledgerColors.heroMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("upi_qr_close_icon"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = ledgerColors.heroInk,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (qrBitmap != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ReceiptPaperLight,
                                border = BorderStroke(1.5.dp, LightLine),
                                modifier = Modifier.size(214.dp),
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = spec.qrTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                            Text(
                                text = spec.qrScanHint,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = LightMuted,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalance,
                                        contentDescription = null,
                                        tint = LightHeroBg,
                                    )
                                    Text(
                                        text = "Add ${spec.instantPayLabel}, ${spec.accountNumberLabel}, or ${spec.bankCodeLabel} to generate a scannable QR code.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                        color = LightInk,
                                    )
                                }
                            }
                        }

                        // Instant Pay ID / UPI ID copy row
                        account.upiId?.takeIf { it.isNotBlank() }?.let { instantId ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ledgerColors.bgWashTop.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, LightLine),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = spec.shortInstantLabel(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = LightMuted,
                                        )
                                        Text(
                                            text = instantId,
                                            style = MonoAmountStyle.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = LightInk,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            copyToClipboard(
                                                spec.shortInstantLabel(),
                                                instantId,
                                                "${spec.shortInstantLabel()} copied",
                                            )
                                        },
                                        modifier = Modifier.testTag("copy_upi_id_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.action_copy_upi),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Bank Account No / IBAN & IFSC / SWIFT / Sort / Routing copy card
                        if (!account.accountNumber.isNullOrBlank() || !account.ifscCode.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ledgerColors.bgWashTop.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, LightLine),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        account.accountNumber?.takeIf { it.isNotBlank() }?.let { accNo ->
                                            Text(
                                                text = "${spec.shortAccountLabel()}: $accNo",
                                                style = MonoAmountStyle.copy(fontSize = 12.5.sp, color = LightInk),
                                            )
                                        }
                                        account.ifscCode?.takeIf { it.isNotBlank() }?.let { code ->
                                            Text(
                                                text = "${spec.shortCodeLabel()}: $code",
                                                style = MonoAmountStyle.copy(fontSize = 12.5.sp, color = LightInk),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            copyToClipboard(
                                                "Bank details",
                                                UpiQrHelper.formatBankDetailsText(account, currency, parsedAmount, noteText),
                                                "Bank details copied",
                                            )
                                        },
                                        modifier = Modifier.testTag("copy_bank_details_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.action_copy_bank_details),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Optional amount & note fields to dynamically update QR
                        if (account.hasPaymentDetails()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = amountRaw,
                                    onValueChange = { amountRaw = it },
                                    label = { Text("Amount ($currency)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("upi_amount_input"),
                                )
                                OutlinedTextField(
                                    value = noteText,
                                    onValueChange = { if (it.length <= 50) noteText = it },
                                    label = { Text("Note") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("upi_note_input"),
                                )
                            }
                        }
                    }
                }
            }

            // Action buttons below standee: Pay via UPI / Copy | WhatsApp | Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (canLaunchUpiApp) {
                            UpiQrHelper.launchUpiPaymentApp(context, qrPayload, onNotify)
                        } else {
                            copyToClipboard(
                                "Bank details",
                                UpiQrHelper.formatBankDetailsText(account, currency, parsedAmount, noteText),
                                "Bank details copied",
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(50.dp)
                        .testTag("upi_pay_app_button"),
                ) {
                    Icon(
                        imageVector = if (canLaunchUpiApp) Icons.Rounded.OpenInNew else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (canLaunchUpiApp) spec.primaryActionLabel else "Copy details",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    )
                }

                // Center WhatsApp button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(58.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(ReceiptPaperLight)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(WhatsAppBrandGreen)
                        .clickable(enabled = busyMode == null) {
                            busyMode = "whatsapp"
                            scope.launch {
                                try {
                                    val png = UpiQrHelper.renderStandeeToCachePng(
                                        context = context,
                                        account = account,
                                        currency = currency,
                                        amount = parsedAmount,
                                        note = noteText,
                                    )
                                    UpiQrHelper.shareStandeeViaWhatsApp(
                                        context = context,
                                        file = png,
                                        account = account,
                                        currency = currency,
                                        amount = parsedAmount,
                                        note = noteText,
                                        targetPhone = targetPhone,
                                        onNotice = onNotify,
                                    )
                                } catch (e: Exception) {
                                    onNotify(e.localizedMessage ?: "Could not share QR card.")
                                } finally {
                                    busyMode = null
                                }
                            }
                        }
                        .testTag("upi_whatsapp_share_button"),
                ) {
                    if (busyMode == "whatsapp") {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        WhatsAppLogoGlyph(modifier = Modifier.size(28.dp))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ledgerColors.line),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(50.dp)
                        .clickable(enabled = busyMode == null) {
                            busyMode = "share"
                            scope.launch {
                                try {
                                    val png = UpiQrHelper.renderStandeeToCachePng(
                                        context = context,
                                        account = account,
                                        currency = currency,
                                        amount = parsedAmount,
                                        note = noteText,
                                    )
                                    UpiQrHelper.shareStandeeGeneric(
                                        context = context,
                                        file = png,
                                        account = account,
                                        currency = currency,
                                        amount = parsedAmount,
                                        note = noteText,
                                    )
                                } catch (e: Exception) {
                                    onNotify(e.localizedMessage ?: "Could not share QR card.")
                                } finally {
                                    busyMode = null
                                }
                            }
                        }
                        .testTag("upi_generic_share_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    ) {
                        if (busyMode == "share") {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.receipt_share),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("upi_qr_dismiss_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_close),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}
