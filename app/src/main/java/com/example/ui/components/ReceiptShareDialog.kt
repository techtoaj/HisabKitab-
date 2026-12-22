package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowCircleDown
import androidx.compose.material.icons.rounded.ArrowCircleUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.LedgerMath
import com.example.pdf.ReceiptKind
import com.example.pdf.ReceiptShareHelper
import com.example.pdf.UdhaarReceiptData
import com.example.ui.theme.LightHeroBg
import com.example.ui.theme.LightInk
import com.example.ui.theme.LightLine
import com.example.ui.theme.LightMuted
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ReceiptDotCoral
import com.example.ui.theme.ReceiptDotLavender
import com.example.ui.theme.ReceiptDotMint
import com.example.ui.theme.ReceiptDotPeach
import com.example.ui.theme.ReceiptDotRose
import com.example.ui.theme.ReceiptDotSky
import com.example.ui.theme.ReceiptPaperLight
import com.example.ui.theme.ReceiptTimeAccent
import com.example.ui.theme.SoraFontFamily
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.ledgerColors
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

private enum class ReceiptBusyAction {
    NONE,
    VIEW,
    WHATSAPP,
    SHARE,
}

private class ScallopedTicketShape(
    private val scallopRadius: Dp = 6.dp,
    private val scallopStep: Dp = 16.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = with(density) { scallopRadius.toPx() }
        val step = with(density) { scallopStep.toPx() }
        val path = Path().apply {
            moveTo(0f, 0f)
            var x = step * 0.5f
            while (x < size.width - r) {
                lineTo(x - r, 0f)
                arcTo(
                    rect = Rect(x - r, -r, x + r, r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false,
                )
                x += step
            }
            lineTo(size.width, 0f)
            lineTo(size.width, size.height)
            var bx = size.width - step * 0.5f
            while (bx > r) {
                lineTo(bx + r, size.height)
                arcTo(
                    rect = Rect(bx - r, size.height - r, bx + r, size.height + r),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false,
                )
                bx -= step
            }
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
fun ReceiptShareDialog(
    primaryReceipt: UdhaarReceiptData,
    alternateSummaryReceipt: UdhaarReceiptData? = null,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
    onRequestPhoneEdit: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ledgerColors = MaterialTheme.ledgerColors

    var showSummary by remember(primaryReceipt, alternateSummaryReceipt) {
        mutableStateOf(false)
    }
    val activeReceipt = if (showSummary && alternateSummaryReceipt != null) {
        alternateSummaryReceipt
    } else {
        primaryReceipt
    }

    var busyAction by remember { mutableStateOf(ReceiptBusyAction.NONE) }
    val cachedFiles = remember { mutableMapOf<ReceiptKind, File>() }

    fun ensureFile(receipt: UdhaarReceiptData, action: ReceiptBusyAction, onReady: (File) -> Unit) {
        if (busyAction != ReceiptBusyAction.NONE) return
        val existing = cachedFiles[receipt.kind]
        if (existing != null && existing.exists()) {
            onReady(existing)
            return
        }
        busyAction = action
        scope.launch {
            try {
                val pngFile = ReceiptShareHelper.renderToCachePng(context, receipt)
                cachedFiles[receipt.kind] = pngFile
                onReady(pngFile)
            } catch (e: Exception) {
                onNotify(e.localizedMessage ?: "Could not generate receipt image.")
            } finally {
                busyAction = ReceiptBusyAction.NONE
            }
        }
    }

    val titleColor = when (activeReceipt.kind) {
        ReceiptKind.CREDIT -> ledgerColors.moneyIn
        ReceiptKind.DEBIT -> ledgerColors.moneyOut
        ReceiptKind.SUMMARY -> MaterialTheme.colorScheme.primary
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (alternateSummaryReceipt != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !showSummary,
                        onClick = { showSummary = false },
                        label = { Text(stringResource(R.string.receipt_tab_latest)) },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("receipt_tab_latest"),
                    )
                    FilterChip(
                        selected = showSummary,
                        onClick = { showSummary = true },
                        label = { Text(stringResource(R.string.receipt_tab_balance)) },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("receipt_tab_balance"),
                    )
                }
            }

            // Scalloped paper receipt ticket (always crisp light receipt paper for readability)
            val ticketShape = remember { ScallopedTicketShape() }
            Surface(
                shape = ticketShape,
                color = ReceiptPaperLight,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("receipt_ticket_card"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header band with logo, title, tagline, and receipt type
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ledgerColors.bgWashTop,
                                        MaterialTheme.colorScheme.secondaryContainer,
                                    )
                                )
                            )
                            .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ReceiptPaperLight,
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.app_logo),
                                    contentDescription = stringResource(R.string.cd_brand_logo),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.padding(4.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    fontFamily = SoraFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = LightHeroBg,
                                )
                                Text(
                                    text = stringResource(R.string.receipt_tagline),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Box(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = activeReceipt.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = titleColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.align(Alignment.Center),
                            )
                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                listOf(
                                    ReceiptDotPeach,
                                    ReceiptDotLavender,
                                    ReceiptDotMint,
                                    ReceiptDotCoral,
                                    ReceiptDotSky,
                                    ReceiptDotRose,
                                ).forEach { dotColor ->
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                            .border(0.75.dp, LightInk.copy(alpha = 0.25f), CircleShape),
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = LightLine, thickness = 1.dp)

                    // Receipt details rows
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ReceiptInfoRow(
                            icon = Icons.Rounded.Person,
                            iconTint = LightHeroBg,
                            content = {
                                Text(
                                    text = buildString {
                                        append(activeReceipt.personName)
                                        if (!activeReceipt.personPhone.isNullOrBlank()) {
                                            append(" · ")
                                            append(activeReceipt.personPhone)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = LightInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )

                        ReceiptInfoRow(
                            icon = Icons.Rounded.Schedule,
                            iconTint = ReceiptTimeAccent,
                            content = {
                                Text(
                                    text = activeReceipt.dateTimeLabel,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = ReceiptTimeAccent,
                                )
                            },
                        )

                        if (activeReceipt.kind == ReceiptKind.SUMMARY) {
                            activeReceipt.totalCredit?.let { cr ->
                                ReceiptInfoRow(
                                    icon = Icons.Rounded.ArrowCircleDown,
                                    iconTint = ledgerColors.moneyIn,
                                    content = {
                                        ReceiptLabelAmount(
                                            label = "${stringResource(R.string.udhaar_total_credit)} : ",
                                            amount = LedgerMath.formatMoney(cr, activeReceipt.currency),
                                            amountColor = ledgerColors.moneyIn,
                                            amountSize = 16,
                                        )
                                    },
                                )
                            }
                            activeReceipt.totalDebit?.let { dr ->
                                ReceiptInfoRow(
                                    icon = Icons.Rounded.ArrowCircleUp,
                                    iconTint = ledgerColors.moneyOut,
                                    content = {
                                        ReceiptLabelAmount(
                                            label = "${stringResource(R.string.udhaar_total_debit)} : ",
                                            amount = LedgerMath.formatMoney(dr, activeReceipt.currency),
                                            amountColor = ledgerColors.moneyOut,
                                            amountSize = 16,
                                        )
                                    },
                                )
                            }
                        } else {
                            val amtCol = if (activeReceipt.kind == ReceiptKind.CREDIT) {
                                ledgerColors.moneyIn
                            } else {
                                ledgerColors.moneyOut
                            }
                            ReceiptInfoRow(
                                icon = Icons.Rounded.CurrencyRupee,
                                iconTint = amtCol,
                                content = {
                                    ReceiptLabelAmount(
                                        label = "${activeReceipt.amountLabel} : ",
                                        amount = LedgerMath.formatMoney(activeReceipt.amount, activeReceipt.currency),
                                        amountColor = amtCol,
                                        amountSize = 19,
                                    )
                                },
                            )
                        }

                        activeReceipt.previousBalance?.let { prev ->
                            val isDr = prev < -0.0001
                            val isCr = prev > 0.0001
                            val pCol = when {
                                isDr -> ledgerColors.moneyOut
                                isCr -> ledgerColors.moneyIn
                                else -> LightMuted
                            }
                            val tag = when {
                                isDr -> "(Dr) : "
                                isCr -> "(Cr) : "
                                else -> ": "
                            }
                            val sign = if (isDr) "\u2212" else ""
                            ReceiptInfoRow(
                                icon = if (isDr) Icons.Rounded.ArrowCircleDown else Icons.Rounded.ArrowCircleUp,
                                iconTint = pCol,
                                content = {
                                    ReceiptLabelAmount(
                                        label = "${stringResource(R.string.receipt_prev_bal)} $tag",
                                        amount = "$sign${activeReceipt.currency} ${LedgerMath.formatPlain(abs(prev))}",
                                        amountColor = pCol,
                                        amountSize = 15,
                                    )
                                },
                            )
                        }

                        run {
                            val cls = activeReceipt.closingBalance
                            val isDr = cls < -0.0001
                            val isCr = cls > 0.0001
                            val cCol = when {
                                isDr -> ledgerColors.moneyOut
                                isCr -> ledgerColors.moneyIn
                                else -> LightMuted
                            }
                            val tag = when {
                                isDr -> "(Dr) : "
                                isCr -> "(Cr) : "
                                else -> ": "
                            }
                            val sign = if (isDr) "\u2212" else ""
                            ReceiptInfoRow(
                                icon = if (isDr) Icons.Rounded.ArrowCircleDown else Icons.Rounded.ArrowCircleUp,
                                iconTint = cCol,
                                content = {
                                    ReceiptLabelAmount(
                                        label = "${stringResource(R.string.receipt_cls_bal)} $tag",
                                        amount = "$sign${activeReceipt.currency} ${LedgerMath.formatPlain(abs(cls))}",
                                        amountColor = cCol,
                                        amountSize = 15,
                                    )
                                },
                            )
                        }

                        activeReceipt.note?.let { note ->
                            ReceiptInfoRow(
                                icon = Icons.Rounded.EditNote,
                                iconTint = MaterialTheme.colorScheme.primary,
                                content = {
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                        color = LightInk,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                }
            }

            // Action Bar right below the receipt: View | WhatsApp | Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ledgerColors.line),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clickable(enabled = busyAction == ReceiptBusyAction.NONE) {
                            ensureFile(activeReceipt, ReceiptBusyAction.VIEW) { file ->
                                ReceiptShareHelper.viewReceiptImage(context, file, onNotify)
                            }
                        }
                        .testTag("receipt_view_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        if (busyAction == ReceiptBusyAction.VIEW) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Preview,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.receipt_view),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Center green circular WhatsApp button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(60.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(ReceiptPaperLight)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(WhatsAppBrandGreen)
                        .clickable(enabled = busyAction == ReceiptBusyAction.NONE) {
                            ensureFile(activeReceipt, ReceiptBusyAction.WHATSAPP) { file ->
                                ReceiptShareHelper.shareReceiptViaWhatsApp(
                                    context = context,
                                    file = file,
                                    receipt = activeReceipt,
                                    onNotice = onNotify,
                                )
                            }
                        }
                        .testTag("receipt_whatsapp_button"),
                ) {
                    if (busyAction == ReceiptBusyAction.WHATSAPP) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        WhatsAppLogoGlyph(modifier = Modifier.size(30.dp))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ledgerColors.line),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clickable(enabled = busyAction == ReceiptBusyAction.NONE) {
                            ensureFile(activeReceipt, ReceiptBusyAction.SHARE) { file ->
                                ReceiptShareHelper.shareReceiptGeneric(context, file, activeReceipt)
                            }
                        }
                        .testTag("receipt_share_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        if (busyAction == ReceiptBusyAction.SHARE) {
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
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.receipt_share),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Secondary row: SMS + Close
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ledgerColors.line),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            if (activeReceipt.personPhone.isNullOrBlank()) {
                                onNotify("Add a phone number first to send SMS")
                                onRequestPhoneEdit?.invoke()
                            } else {
                                ReceiptShareHelper.sendSmsReceipt(context, activeReceipt, onNotify)
                            }
                        }
                        .testTag("receipt_sms_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_message),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("receipt_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_close),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiptInfoRow(
    icon: ImageVector,
    iconTint: Color,
    content: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun ReceiptLabelAmount(
    label: String,
    amount: String,
    amountColor: Color,
    amountSize: Int,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = LightMuted,
        )
        Text(
            text = amount,
            style = MonoAmountStyle.copy(
                fontSize = amountSize.sp,
                fontWeight = FontWeight.Bold,
                color = amountColor,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WhatsAppLogoGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.095f

        // Chat bubble with bottom-left tail
        val bubblePath = Path().apply {
            val r = w * 0.42f
            val cx = w * 0.52f
            val cy = h * 0.48f
            arcTo(
                rect = Rect(cx - r, cy - r, cx + r, cy + r),
                startAngleDegrees = 140f,
                sweepAngleDegrees = 315f,
                forceMoveTo = false,
            )
            lineTo(w * 0.08f, h * 0.90f)
            lineTo(w * 0.27f, h * 0.80f)
            close()
        }
        drawPath(
            path = bubblePath,
            color = tint,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Stylized phone handset inside bubble
        val handset = Path().apply {
            moveTo(w * 0.39f, h * 0.31f)
            cubicTo(w * 0.35f, h * 0.35f, w * 0.36f, h * 0.43f, w * 0.44f, h * 0.52f)
            cubicTo(w * 0.52f, h * 0.60f, w * 0.61f, h * 0.63f, w * 0.66f, h * 0.59f)
        }
        drawPath(
            path = handset,
            color = tint,
            style = Stroke(width = strokeW * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = tint, radius = strokeW * 0.65f, center = Offset(w * 0.41f, h * 0.32f))
        drawCircle(color = tint, radius = strokeW * 0.65f, center = Offset(w * 0.65f, h * 0.58f))
    }
}
