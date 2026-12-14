package com.example.ui.v2

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.data.model.Committee
import com.example.domain.ScoringQuestions

/**
 * The five questions of «التصحيح», each a toggle: ticked when its scoring is done. After the last one,
 * «تم التصحيح» is taken by itself. [onHero] colours it for the «what to do now» card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V2ScoringQuestions(c: Committee, canTick: Boolean, onHero: Boolean = false, onToggle: (questionId: String, done: Boolean) -> Unit) {
    val p = LocalV2.current
    val questions = ScoringQuestions.of(c)
    val left = questions.count { !it.completed }
    val ink = if (onHero) p.onHero else p.ink
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (left == 0) "الأسئلة كلها اتصححت ✓"
            else "علّم كل سؤال لما يخلص تصحيحه (${questions.size - left} من ${questions.size})، و«تم التصحيح» يتفتح بعد آخر سؤال",
            style = V2Type.small, color = ink.copy(alpha = 0.75f)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            questions.forEach { q ->
                val source = remember { MutableInteractionSource() }
                val fill = when {
                    q.completed -> p.leaf
                    onHero -> p.onHero.copy(alpha = 0.14f)
                    else -> p.tonal
                }
                val text = if (q.completed) Color.White else ink
                Row(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).background(fill)
                        .toggleable(value = q.completed, enabled = canTick, role = Role.Checkbox, interactionSource = source, indication = LocalIndication.current) {
                            onToggle(q.id, it)
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(if (q.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null, tint = text, modifier = Modifier.size(18.dp))
                    Text(q.label.ifBlank { "السؤال ${q.questionNumber}" }, style = V2Type.smallStrong, color = text)
                }
            }
        }
    }
}
