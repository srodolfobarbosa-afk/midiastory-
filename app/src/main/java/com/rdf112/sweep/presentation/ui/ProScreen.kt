package com.rdf112.sweep.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.rdf112.sweep.R
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors

@Composable
fun ProScreen(
    state: ProUiState,
    onPurchaseRequested: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val plans = if (state.plans.isNotEmpty()) {
        state.plans
    } else {
        listOf(
            ProPlanUiModel(
                productId = "sweep_pro_annual",
                title = stringResource(R.string.pro_plan_annual_title),
                priceLabel = stringResource(R.string.plan_annual_unavailable),
                description = stringResource(R.string.pro_plan_annual_description),
                isFeatured = true,
            ),
            ProPlanUiModel(
                productId = "sweep_pro_monthly",
                title = stringResource(R.string.pro_plan_monthly_title),
                priceLabel = stringResource(R.string.plan_monthly_unavailable),
                description = stringResource(R.string.pro_plan_monthly_description),
            ),
            ProPlanUiModel(
                productId = "sweep_pro_lifetime",
                title = stringResource(R.string.pro_plan_lifetime_title),
                priceLabel = stringResource(R.string.plan_lifetime_unavailable),
                description = stringResource(R.string.pro_plan_lifetime_description),
            ),
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidiastoreColors.ElevatedBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ProMariaHeaderSection(
                isActive = true,
                isProActive = state.isProActive,
            )
        }

        items(plans, key = { it.productId }) { plan ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidiastoreColors.CardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (plan.isFeatured) 1.5.dp else 1.dp,
                        color = if (plan.isFeatured) MidiastoreColors.AccentBlue else MidiastoreColors.CardStroke,
                        shape = RoundedCornerShape(14.dp),
                    ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (plan.isFeatured) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MidiastoreColors.GreenSoft,
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.pro_featured_badge),
                                color = MidiastoreColors.GreenSegment,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = plan.title,
                            color = MidiastoreColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = plan.priceLabel,
                            color = MidiastoreColors.AccentBlue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = plan.description,
                        color = MidiastoreColors.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onPurchaseRequested(plan.productId) },
                        enabled = !state.isPurchasing && !state.isProActive,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (plan.isFeatured) MidiastoreColors.AccentBlue else MidiastoreColors.CardSurfaceAlt,
                            contentColor = if (plan.isFeatured) Color.White else MidiastoreColors.TextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (state.isProActive) stringResource(R.string.pro_plan_active) else stringResource(R.string.pro_plan_continue),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidiastoreColors.CardSurface,
                modifier = Modifier.fillMaxWidth().border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(14.dp)),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.pro_memory_bundle_title),
                        color = MidiastoreColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.pro_memory_bundle_body),
                        color = MidiastoreColors.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onRestorePurchases,
                enabled = !state.isPurchasing,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.restore_purchases_button),
                    color = MidiastoreColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            ProGeminiNanoBottomCard()
        }

        item {
            Text(
                text = stringResource(R.string.pro_billing_terms_disclosure),
                color = MidiastoreColors.TextSubtle,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
            )
        }
    }
}
