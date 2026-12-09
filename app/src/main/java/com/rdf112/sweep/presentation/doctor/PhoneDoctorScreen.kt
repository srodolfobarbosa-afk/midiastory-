package com.rdf112.sweep.presentation.doctor

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rdf112.sweep.R
import com.rdf112.sweep.domain.doctor.DoctorDiagnosticCode
import com.rdf112.sweep.domain.doctor.DoctorRepairTarget
import com.rdf112.sweep.domain.doctor.LocalDataCoverage
import com.rdf112.sweep.domain.doctor.PhoneDoctorDiagnostic
import com.rdf112.sweep.domain.doctor.PhoneHealthReport
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors
import java.text.NumberFormat

@Composable
fun PhoneDoctorCard(
    report: PhoneHealthReport?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = MidiastoreColors.HeroSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.phone_doctor_title),
                color = MidiastoreColors.HeroText,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
            if (report != null) {
                Text(
                    stringResource(R.string.phone_doctor_score, report.score),
                    color = MidiastoreColors.AccentBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Button(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MidiastoreColors.AccentBlue,
                    contentColor = Color.White,
                ),
            ) {
                Text(stringResource(R.string.phone_doctor_diagnose), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PhoneDoctorScreen(
    viewModel: PhoneDoctorViewModel,
    isProActive: Boolean,
    onBack: () -> Unit,
    onOpenPro: () -> Unit,
    onRepair: (DoctorRepairTarget) -> Unit,
    onShareAchievement: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    var offerDismissed by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.refresh() }
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier.fillMaxSize().background(MidiastoreColors.OledBlack).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.memory_back), color = MidiastoreColors.AccentBlue) }
            Text(
                stringResource(R.string.phone_doctor_title),
                modifier = Modifier.weight(1f),
                color = MidiastoreColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
            )
            if (state.isLoading) CircularProgressIndicator(color = MidiastoreColors.AccentBlue)
        }
        val report = state.report
        if (report != null) {
            Text(
                stringResource(R.string.phone_doctor_score, report.score),
                color = MidiastoreColors.AccentBlue,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            MetricLine(
                "${stringResource(R.string.phone_doctor_storage_detail)}: " +
                    "${Formatter.formatFileSize(context, report.metrics.storageFreeBytes)} / " +
                    Formatter.formatFileSize(context, report.metrics.storageTotalBytes),
            )
            MetricLine(
                "${stringResource(R.string.phone_doctor_ram_detail)}: " +
                    "${Formatter.formatFileSize(context, report.metrics.ramAvailableBytes)} / " +
                    Formatter.formatFileSize(context, report.metrics.ramTotalBytes),
            )
            listOf(report.metrics.mediaCoverage, report.metrics.documentCoverage).distinct()
                .filter { it != LocalDataCoverage.COMPLETE_ACCESSIBLE }
                .forEach { coverage ->
                    MetricLine(stringResource(coverageLabel(coverage)))
                }
            val batteryText = buildString {
                append(report.metrics.batteryPercent?.let { "$it%" } ?: "—")
                report.metrics.batteryTemperatureCelsius?.let {
                    val locale = context.resources.configuration.locales[0]
                    append(" · ").append(String.format(locale, "%.1f°C", it))
                }
            }
            MetricLine("${stringResource(R.string.phone_doctor_battery_detail)}: $batteryText")
            val locale = context.resources.configuration.locales[0]
            val numberFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
            MetricLine("${stringResource(R.string.phone_doctor_diagnostic_large_files)}: ${numberFormat.format(report.metrics.largeFileCount)}")
            MetricLine("${stringResource(R.string.phone_doctor_diagnostic_duplicates)}: ${numberFormat.format(report.metrics.confirmedDuplicateGroupCount)}")
            MetricLine("${stringResource(R.string.phone_doctor_diagnostic_unprotected)}: ${numberFormat.format(report.metrics.unprotectedIndexedDocumentCount)}")

            if (report.diagnostics.isEmpty()) {
                Surface(color = MidiastoreColors.CardSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.phone_doctor_no_diagnostics),
                        modifier = Modifier.padding(14.dp),
                        color = MidiastoreColors.TextMuted,
                    )
                }
            } else {
                report.diagnostics.forEach { diagnostic ->
                    DiagnosticRow(diagnostic, onRepair)
                }
            }

            if (!isProActive && !offerDismissed) {
                Surface(color = MidiastoreColors.CardSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.maria_pro_context_title), color = MidiastoreColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.maria_pro_context_body), color = MidiastoreColors.TextMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenPro) { Text(stringResource(R.string.maria_pro_context_cta)) }
                            TextButton(onClick = { offerDismissed = true }) {
                                Text(stringResource(R.string.maria_pro_continue_free))
                            }
                        }
                    }
                }
            }
            OutlinedButton(onClick = onShareAchievement, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.share_achievement_button))
            }
            OutlinedButton(onClick = viewModel::refresh, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.phone_doctor_diagnose))
            }
        } else if (state.failed) {
            Text(stringResource(R.string.phone_doctor_retry), color = MidiastoreColors.TextMuted)
            Button(onClick = viewModel::refresh) { Text(stringResource(R.string.phone_doctor_diagnose)) }
        } else if (!state.isLoading) {
            Button(onClick = viewModel::refresh) { Text(stringResource(R.string.phone_doctor_diagnose)) }
        }
    }
}

@Composable
private fun MetricLine(text: String) {
    Text(text, color = MidiastoreColors.TextMuted, fontSize = 12.sp)
}

@Composable
private fun DiagnosticRow(diagnostic: PhoneDoctorDiagnostic, onRepair: (DoctorRepairTarget) -> Unit) {
    Surface(color = MidiastoreColors.CardSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(diagnosticTitle(diagnostic.code)),
                modifier = Modifier.fillMaxWidth(),
                color = MidiastoreColors.TextPrimary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Button(
                onClick = { onRepair(diagnostic.repairTarget) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.phone_doctor_repair_now), color = Color.White)
            }
        }
    }
}

private fun diagnosticTitle(code: DoctorDiagnosticCode): Int = when (code) {
    DoctorDiagnosticCode.STORAGE_LOW -> R.string.phone_doctor_diagnostic_storage
    DoctorDiagnosticCode.LARGE_FILES -> R.string.phone_doctor_diagnostic_large_files
    DoctorDiagnosticCode.CONFIRMED_DUPLICATES -> R.string.phone_doctor_diagnostic_duplicates
    DoctorDiagnosticCode.RAM_PRESSURE -> R.string.phone_doctor_diagnostic_ram
    DoctorDiagnosticCode.BATTERY_LOW -> R.string.phone_doctor_diagnostic_battery_low
    DoctorDiagnosticCode.BATTERY_HOT -> R.string.phone_doctor_diagnostic_battery_hot
    DoctorDiagnosticCode.BATTERY_HEALTH -> R.string.phone_doctor_diagnostic_battery_health
    DoctorDiagnosticCode.UNPROTECTED_DOCUMENTS -> R.string.phone_doctor_diagnostic_unprotected
}

private fun coverageLabel(coverage: LocalDataCoverage): Int = when (coverage) {
    LocalDataCoverage.COMPLETE_ACCESSIBLE -> R.string.phone_doctor_coverage_complete
    LocalDataCoverage.PARTIAL -> R.string.phone_doctor_coverage_partial
    LocalDataCoverage.PERMISSION_RESTRICTED -> R.string.phone_doctor_coverage_restricted
    LocalDataCoverage.UNAVAILABLE -> R.string.phone_doctor_coverage_unavailable
}
