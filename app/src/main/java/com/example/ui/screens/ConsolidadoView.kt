package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DiaryCalculator
import com.example.data.repository.FullClassroomData
import com.example.ui.components.ColumnResizeHandle
import com.example.ui.theme.ApprovedBlueText
import com.example.ui.theme.FailedRedText
import com.example.ui.theme.TabularNumberStyle
import com.example.util.DateUtils
import java.util.Locale

@Composable
fun ConsolidadoView(
    data: FullClassroomData,
    isExporting: Boolean,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val borderColor = MaterialTheme.colorScheme.outline
    val report = remember(data) { DiaryCalculator.buildConsolidatedReport(data) }

    var nameColWidth by remember { mutableStateOf(150.dp) }
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()

    val periodGradeW = 62.dp
    val periodAbsW = 52.dp
    val totalW = 68.dp
    val missingW = 74.dp
    val statusW = 64.dp
    val headerHeight = 46.dp
    val rowHeight = 42.dp

    Column(modifier = modifier.fillMaxSize()) {
        // Summary Box + Export Buttons
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Resumo Consolidado",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Pontuação necessária no ano: ${DateUtils.formatGrade(report.requiredTotalPoints)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Small stats box (active students, % AP, % REP)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatBox(
                        label = "Total Alunos",
                        value = "${report.activeStudentCount}",
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    StatBox(
                        label = "Aprovados",
                        value = String.format(Locale("pt", "BR"), "%.1f%%", report.approvedPercentage),
                        valueColor = ApprovedBlueText,
                        modifier = Modifier.weight(1f),
                    )
                    StatBox(
                        label = "Reprovados",
                        value = String.format(Locale("pt", "BR"), "%.1f%%", report.failedPercentage),
                        valueColor = FailedRedText,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onExportPdf,
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("consolidated_pdf_button"),
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gerar PDF")
                    }
                    OutlinedButton(
                        onClick = onExportExcel,
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("consolidated_excel_button"),
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gerar planilha")
                    }
                }
            }
        }

        // Table Header (Frozen Resizable Name | Scrollable Period Grades/Absences/Total/Missing/Status)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight),
        ) {
            Box(
                modifier = Modifier
                    .width(nameColWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .border(0.8.dp, borderColor),
            ) {
                Text(
                    text = "Aluno",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp, end = 16.dp),
                )
                ColumnResizeHandle(
                    onDragDeltaPx = { delta ->
                        val deltaDp = with(density) { delta.toDp() }
                        nameColWidth = (nameColWidth + deltaDp).coerceIn(100.dp, 280.dp)
                    },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScroll),
            ) {
                report.periods.forEach { p ->
                    Box(
                        modifier = Modifier
                            .width(periodGradeW)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .border(0.8.dp, borderColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${p.periodIndex}º Nota",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(periodAbsW)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .border(0.8.dp, borderColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${p.periodIndex}º F.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(totalW)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                        .border(0.8.dp, borderColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Soma", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .width(missingW)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                        .border(0.8.dp, borderColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Falta p/ AP", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .width(statusW)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                        .border(0.8.dp, borderColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Situação", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Body Rows
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll),
        ) {
            report.rows.forEach { r ->
                val isStruck = r.student.isStruckThrough
                val rowBg = if (isStruck) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.surface
                }
                val textDecor = if (isStruck) TextDecoration.LineThrough else TextDecoration.None

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                ) {
                    Box(
                        modifier = Modifier
                            .width(nameColWidth)
                            .fillMaxHeight()
                            .background(rowBg)
                            .border(0.8.dp, borderColor)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = r.student.name,
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = textDecor),
                            color = if (isStruck) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScroll),
                    ) {
                        r.periodGrades.indices.forEach { idx ->
                            Box(
                                modifier = Modifier
                                    .width(periodGradeW)
                                    .fillMaxHeight()
                                    .background(rowBg)
                                    .border(0.8.dp, borderColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = DateUtils.formatGrade(r.periodGrades[idx]),
                                    style = TabularNumberStyle.copy(textDecoration = textDecor),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(periodAbsW)
                                    .fillMaxHeight()
                                    .background(rowBg)
                                    .border(0.8.dp, borderColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = r.periodAbsences[idx].toString(),
                                    style = TabularNumberStyle.copy(textDecoration = textDecor),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(totalW)
                                .fillMaxHeight()
                                .background(rowBg)
                                .border(0.8.dp, borderColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = DateUtils.formatGrade(r.totalGrade),
                                style = TabularNumberStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = textDecor,
                                ),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(missingW)
                                .fillMaxHeight()
                                .background(rowBg)
                                .border(0.8.dp, borderColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = DateUtils.formatGrade(r.missingPoints),
                                style = TabularNumberStyle.copy(textDecoration = textDecor),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(statusW)
                                .fillMaxHeight()
                                .background(rowBg)
                                .border(0.8.dp, borderColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (r.isApproved) "AP" else "REP",
                                style = TabularNumberStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = textDecor,
                                ),
                                color = if (r.isApproved) ApprovedBlueText else FailedRedText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}
