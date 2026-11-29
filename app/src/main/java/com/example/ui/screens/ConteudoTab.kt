package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.LessonDayEntity
import com.example.data.repository.FullClassroomData
import com.example.ui.theme.NoClassAccentText
import com.example.ui.theme.NoClassLightRedBg
import com.example.ui.theme.NoClassLightRedDarkBg
import com.example.util.DateUtils

@Composable
fun ConteudoTab(
    data: FullClassroomData,
    periodId: Long,
    onUpdateLessonContent: (LessonDayEntity, String) -> Unit,
    onUpdateClassNotes: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val periodDays = remember(data.lessonDays, periodId) {
        data.lessonDays.filter { it.schoolPeriodId == periodId }.sortedBy { it.dateIso }
    }
    var notesText by remember(data.classroom.id, data.classroom.classNotes) {
        mutableStateOf(data.classroom.classNotes)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            OutlinedCard(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Anotações sobre a turma",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = {
                            notesText = it
                            onUpdateClassNotes(it)
                        },
                        placeholder = { Text("Registre observações gerais da turma...") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (periodDays.isEmpty()) {
            item {
                Text(
                    text = "Nenhuma aula agendada neste período. Verifique os dias da semana e as datas do período.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            items(periodDays, key = { it.id }) { day ->
                LessonContentItemCard(
                    day = day,
                    isDark = isDark,
                    onContentChanged = { newText -> onUpdateLessonContent(day, newText) },
                )
            }
        }
    }
}

@Composable
private fun LessonContentItemCard(
    day: LessonDayEntity,
    isDark: Boolean,
    onContentChanged: (String) -> Unit,
) {
    var text by remember(day.id, day.content) { mutableStateOf(day.content) }
    val cardBg = if (day.isNoClass) {
        if (isDark) NoClassLightRedDarkBg else NoClassLightRedBg
    } else {
        MaterialTheme.colorScheme.surface
    }

    OutlinedCard(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = cardBg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val parsed = DateUtils.parseIso(day.dateIso)
                val weekdayLabel = parsed?.let { DateUtils.weekdayFullLabel(it.isoDayOfWeek()) } ?: ""
                Text(
                    text = "${DateUtils.isoToBr(day.dateIso)} • $weekdayLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (day.isNoClass) NoClassAccentText else MaterialTheme.colorScheme.primary,
                )
                if (day.isNoClass) {
                    Surface(
                        color = NoClassAccentText.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "Sem aula",
                            style = MaterialTheme.typography.labelSmall,
                            color = NoClassAccentText,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    onContentChanged(it)
                },
                placeholder = { Text("Descreva o conteúdo ministrado nesta aula...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
