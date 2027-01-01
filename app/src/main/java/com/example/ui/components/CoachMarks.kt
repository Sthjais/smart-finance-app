package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class CoachTip(
    val id: String,
    val titleEn: String,
    val bodyEn: String,
    val titleHi: String,
    val bodyHi: String,
)

object CoachMarkPrefs {
    private const val PREFS_NAME = "sff_coach_marks"
    private const val KEY_PREFIX = "dismissed_"
    private const val KEY_TOUR_DISABLED = "tour_disabled"

    val homeTips = listOf(
        CoachTip(
            id = "home_score",
            titleEn = "Your Money Score & Forecast",
            bodyEn = "Tap the /100 score ring to see how savings, EMIs & spend affect your score. Swipe the top bar to switch months or filter by family member.",
            titleHi = "मनी स्कोर और पूर्वानुमान",
            bodyHi = "/100 रिंग पर टैप करके बचत और EMI का प्रभाव देखें। ऊपर से महीना या परिवार का सदस्य चुनें।",
        ),
        CoachTip(
            id = "home_quick",
            titleEn = "Fastest Ways to Add Expenses",
            bodyEn = "Use Voice, Receipt Scan, or share any UPI payment text directly from GPay / PhonePe / Paytm to Super Finance to auto-fill a ledger entry!",
            titleHi = "खर्च जोड़ने के सबसे तेज़ तरीके",
            bodyHi = "वॉइस, रसीद स्कैन या GPay / PhonePe / Paytm से भुगतान रसीद सीधे 'Super Finance' में शेयर करें।",
        ),
    )

    val ledgerTips = listOf(
        CoachTip(
            id = "ledger_swipe",
            titleEn = "Swipe Shortcuts",
            bodyEn = "Swipe right on any entry to edit, or swipe left to delete (with instant Undo). Use smart chips to filter by category or #tag.",
            titleHi = "स्वाइप शॉर्टकट",
            bodyHi = "बदलने के लिए दाएं स्वाइप करें या हटाने के लिए बाएं स्वाइप करें (तुरंत Undo के साथ)। #टैग या श्रेणी से फ़िल्टर करें।",
        ),
    )

    val budgetTips = listOf(
        CoachTip(
            id = "budget_envelopes",
            titleEn = "Monthly Envelopes & Strategies",
            bodyEn = "Set category limits to get alerts at 80% & 100%, or pick a rule like 50/30/20 to guide your monthly family savings.",
            titleHi = "मासिक बजट और नियम",
            bodyHi = "80% व 100% खर्च पर अलर्ट पाने के लिए श्रेणी सीमा तय करें, या 50/30/20 जैसे बचत नियम चुनें।",
        ),
    )

    val savingsTips = listOf(
        CoachTip(
            id = "savings_whatif",
            titleEn = "Festival Templates & What-If Sliders",
            bodyEn = "Tap Diwali/School templates to start sinking funds in 1 tap, or tap 'What-If' on any goal to test how faster saving finishes it earlier.",
            titleHi = "त्योहार लक्ष्य और व्हाट-इफ स्लाइडर",
            bodyHi = "दिवाली/स्कूल जैसे टेम्पलेट से लक्ष्य बनाएं, या 'अगर' स्लाइडर से देखें कि अधिक बचत करने पर लक्ष्य कब पूरा होगा।",
        ),
    )

    val moreTips = listOf(
        CoachTip(
            id = "more_tools",
            titleEn = "All Family Tools in One Hub",
            bodyEn = "Split tour/dinner bills (EN/HI share), prepay loans, track 80C taxes, check live India Gold 24K/22K rates, and manage backups here.",
            titleHi = "सभी परिवार टूल एक जगह",
            bodyHi = "ट्रिप बिल स्प्लिट (हिंदी/अंग्रेज़ी शेयर), लोन प्रीपेमेंट, 80C टैक्स, लाइव सोना 24K/22K भाव और बैकअप यहाँ देखें।",
        ),
    )

    fun isScreenDismissed(context: Context, screenKey: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_TOUR_DISABLED, false) || prefs.getBoolean("$KEY_PREFIX$screenKey", false)
    }

    fun dismissScreen(context: Context, screenKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("$KEY_PREFIX$screenKey", true)
            .apply()
    }

    fun skipAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_TOUR_DISABLED, true)
            .apply()
    }

    fun resetAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}

/**
 * Interactive non-blocking Coach Mark / Tooltip banner shown once per key screen
 * (or replayed anytime via Settings → Replay App Tour).
 */
@Composable
fun ScreenCoachMarkBanner(
    screenKey: String,
    tips: List<CoachTip>,
    language: String,
    replayNonce: Int = 0,
    modifier: Modifier = Modifier,
) {
    if (tips.isEmpty()) return
    val context = LocalContext.current
    var visible by remember(screenKey, replayNonce) {
        mutableStateOf(!CoachMarkPrefs.isScreenDismissed(context, screenKey))
    }
    var stepIndex by remember(screenKey, replayNonce) { mutableIntStateOf(0) }
    val tip = tips.getOrElse(stepIndex) { tips.first() }
    val isHi = language == "hi"
    val isLast = stepIndex >= tips.lastIndex

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .testTag("coach_mark_$screenKey"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = if (isHi) tip.titleHi else tip.titleEn,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    if (tips.size > 1) {
                        Text(
                            text = "${stepIndex + 1}/${tips.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = if (isHi) tip.bodyHi else tip.bodyEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            CoachMarkPrefs.skipAll(context)
                            visible = false
                        },
                        modifier = Modifier.testTag("coach_skip_$screenKey"),
                    ) {
                        Text(if (isHi) "सभी टिप्स बंद करें" else "Skip Tour")
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalButton(
                        onClick = {
                            if (isLast) {
                                CoachMarkPrefs.dismissScreen(context, screenKey)
                                visible = false
                            } else {
                                stepIndex += 1
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.testTag("coach_next_$screenKey"),
                    ) {
                        Text(
                            when {
                                !isLast -> if (isHi) "अगला" else "Next"
                                else -> if (isHi) "समझ गया" else "Got it"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
