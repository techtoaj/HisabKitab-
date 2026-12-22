package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.SoraFontFamily
import com.example.ui.theme.ledgerColors

private enum class InfoTab {
    PRIVACY,
    SUPPORT,
}

@Composable
fun PrivacySupportDialog(
    initialShowSupport: Boolean = false,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val ledgerColors = MaterialTheme.ledgerColors
    val supportEmail = stringResource(R.string.support_email)
    var activeTab by remember(initialShowSupport) {
        mutableStateOf(if (initialShowSupport) InfoTab.SUPPORT else InfoTab.PRIVACY)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, ledgerColors.line),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .heightIn(max = 640.dp)
                .testTag("privacy_support_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Branded Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ledgerColors.heroStart, ledgerColors.heroEnd)
                            )
                        )
                        .padding(start = 18.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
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
                            text = stringResource(R.string.privacy_support_title),
                            fontFamily = SoraFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = ledgerColors.heroInk,
                        )
                        Text(
                            text = stringResource(R.string.privacy_support_subtitle),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = ledgerColors.heroMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("privacy_support_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = ledgerColors.heroInk,
                        )
                    }
                }

                // Tabs: Privacy Policy | Help & Support
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = activeTab == InfoTab.PRIVACY,
                        onClick = { activeTab = InfoTab.PRIVACY },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PrivacyTip,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(stringResource(R.string.tab_privacy_policy)) },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_privacy_policy"),
                    )
                    FilterChip(
                        selected = activeTab == InfoTab.SUPPORT,
                        onClick = { activeTab = InfoTab.SUPPORT },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.HelpOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(stringResource(R.string.tab_help_support)) },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_help_support"),
                    )
                }

                HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (activeTab == InfoTab.PRIVACY) {
                        PolicySectionCard(
                            icon = Icons.Rounded.VerifiedUser,
                            title = "Private Google Sign-In",
                            body = "Hisaab Kitaab uses Google Sign-In only to verify your identity and keep your ledger private. We never ask for passwords, OTPs, or unrelated device permissions.",
                        )
                        PolicySectionCard(
                            icon = Icons.Rounded.Lock,
                            title = "Your Financial & Contact Data",
                            body = "Accounts, balances, optional UPI/bank details, transactions, and udhaar contacts you enter are stored privately under your own Google account in Cloud Firestore. Other users cannot view or modify your records.",
                        )
                        PolicySectionCard(
                            icon = Icons.Rounded.CloudDone,
                            title = "No Ads or Data Selling",
                            body = "We do not sell, rent, or trade your personal or financial information with advertisers, lenders, or third parties.",
                        )
                        PolicySectionCard(
                            icon = Icons.Rounded.Share,
                            title = "Receipts, PDFs & UPI QR Sharing",
                            body = "PDF statements, WhatsApp receipt images, and UPI QR standees are generated locally on your device only when you choose to view or share them via Android's secure file sharing.",
                        )
                        PolicySectionCard(
                            icon = Icons.Rounded.DeleteOutline,
                            title = "Data Control & Deletion",
                            body = "You can edit or delete your accounts, entries, and contacts anytime inside the app. For full account and data deletion help, email our support team from the Help & Support tab.",
                        )
                        Text(
                            text = stringResource(R.string.privacy_last_updated),
                            style = MaterialTheme.typography.labelSmall,
                            color = ledgerColors.textMuted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    } else {
                        // Email Support Card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ledgerColors.line),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(20.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Contact Support",
                                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = supportEmail,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            val mailIntent = Intent(
                                                Intent.ACTION_SENDTO,
                                                Uri.parse("mailto:$supportEmail?subject=${Uri.encode("Hisaab Kitaab Support")}")
                                            )
                                            try {
                                                context.startActivity(mailIntent)
                                            } catch (_: Exception) {
                                                onNotify("No email app found — email copied instead")
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Support email", supportEmail))
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(48.dp)
                                            .testTag("support_email_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.action_email_support),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("Support email", supportEmail))
                                            onNotify("Support email copied")
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ledgerColors.line),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("support_copy_email_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.action_copy_email),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Quick Help (FAQ)",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp),
                        )

                        FaqCard(
                            question = "How do I set a default account?",
                            answer = "Go to the Accounts tab and tap the star icon beside any cash or bank account. New entries will select it automatically.",
                        )
                        FaqCard(
                            question = "How do I send a WhatsApp receipt?",
                            answer = "Open any person in Udhaar and tap the WhatsApp icon in the header or the receipt icon on any transaction to preview and share the receipt.",
                        )
                        FaqCard(
                            question = "How do I add a UPI QR code?",
                            answer = "In Accounts, tap any Bank account, enter your UPI ID (and optional account number/IFSC), save, and tap the QR icon to display or share it.",
                        )
                        FaqCard(
                            question = "Is my data backed up securely?",
                            answer = "Yes. Your entries, accounts, and udhaar list sync automatically to your signed-in Google account across devices.",
                        )

                        Text(
                            text = stringResource(R.string.support_app_version),
                            style = MaterialTheme.typography.labelSmall,
                            color = ledgerColors.textMuted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicySectionCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ledgerColors.surfaceMuted.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, ledgerColors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    ),
                    color = ledgerColors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun FaqCard(
    question: String,
    answer: String,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ledgerColors.surfaceMuted.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, ledgerColors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = question,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = answer,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                ),
                color = ledgerColors.textMuted,
            )
        }
    }
}
