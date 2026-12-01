package dev.finhorizons.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhDivider
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.components.FhSettingsRow
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel

@Composable
fun SummaryScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val months = vm.months
    val cs = MaterialTheme.colorScheme
    val byArticle = remember(vm.entries.toList()) { vm.entries
        .groupBy { it.articleName }
        .mapValues { (_, list) ->
            val plan = list.sumOf { it.entry.amountK }
            val eff = list.sumOf { it.entry.factK ?: 0L }
            plan to eff
        }
        .toList()
        .sortedByDescending { if (it.second.second < 0) -it.second.second else it.second.second } }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { FhSectionHeader(Strings.t("summary")) }
        items(months, key = { it.month }) { m ->
            FhCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(vm.monthLabel(m.month), style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    val (fInc, fExp) = vm.monthFactSums[m.month] ?: (0L to 0L)
                    Text("${Strings.t("month_income")}: ${Strings.t("plan")} ${vm.money(m.incomePlanK)} / ${Strings.t("fact")} ${vm.money(fInc)}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    Text("${Strings.t("month_expense")}: ${Strings.t("plan")} ${vm.money(m.expensePlanK)} / ${Strings.t("fact")} ${vm.money(fExp)}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    Text("${Strings.t("month_end")}: ${vm.money(m.endPlanK)} / ${vm.money(m.endEffK)}", style = MaterialTheme.typography.bodyMedium, color = if (m.endEffK < 0) cs.error else cs.onSurface)
                    m.bottomPlan?.let {
                        Text("${Strings.t("bottom")} ${Strings.t("plan")}: ${vm.money(it.valueK)} — ${RuFormats.formatDate(it.date)}, ${it.cause}", style = MaterialTheme.typography.bodySmall, color = if (it.valueK < 0) cs.error else cs.onSurfaceVariant)
                    }
                    m.bottomEff?.let {
                        Text("${Strings.t("bottom")} ${Strings.t("fact")}: ${vm.money(it.valueK)} — ${RuFormats.formatDate(it.date)}, ${it.cause}", style = MaterialTheme.typography.bodySmall, color = if (it.valueK < 0) cs.error else cs.onSurfaceVariant)
                    }
                }
            }
        }
        item { FhSectionHeader(Strings.t("by_article")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                byArticle.forEachIndexed { i, (article, sums) ->
                    if (i > 0) FhDivider()
                    FhSettingsRow(
                        headline = article,
                        supporting = "${Strings.t("plan")}: ${vm.money(sums.first)}, ${Strings.t("fact")}: ${vm.money(sums.second)} (${vm.articleEntryCountByName(article)})",
                    )
                }
            }
        }
        if (months.isEmpty() && byArticle.isEmpty()) {
            item { Text(Strings.t("empty"), Modifier.padding(16.dp)) }
        }
    }
}
