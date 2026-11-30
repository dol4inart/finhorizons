package dev.finhorizons.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel

@Composable
fun SummaryScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val months = vm.months
    val byArticle = vm.entries
        .groupBy { it.articleName }
        .mapValues { (_, list) ->
            val plan = list.sumOf { it.entry.amountK }
            val eff = list.sumOf { it.entry.factK ?: it.entry.amountK }
            plan to eff
        }
        .toList()
        .sortedByDescending { if (it.second.second < 0) -it.second.second else it.second.second }
    LazyColumn(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(months, key = { it.month }) { m ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(vm.monthLabel(m.month), style = MaterialTheme.typography.titleMedium)
                    Text("${Strings.t("month_income")}: ${vm.money(m.incomePlanK)} / ${vm.money(m.incomeEffK)} (${Strings.t("plan")}/${Strings.t("fact")})")
                    Text("${Strings.t("month_expense")}: ${vm.money(m.expensePlanK)} / ${vm.money(m.expenseEffK)}")
                    Text("${Strings.t("month_end")}: ${vm.money(m.endPlanK)} / ${vm.money(m.endEffK)}")
                    m.bottomPlan?.let {
                        Text("${Strings.t("bottom")} ${Strings.t("plan")}: ${vm.money(it.valueK)} — ${RuFormats.formatDate(it.date)}, ${it.cause}", color = if (it.valueK < 0) Color(0xFFFF6B6B) else MaterialTheme.colorScheme.onSurface)
                    }
                    m.bottomEff?.let {
                        Text("${Strings.t("bottom")} ${Strings.t("fact")}: ${vm.money(it.valueK)} — ${RuFormats.formatDate(it.date)}, ${it.cause}", color = if (it.valueK < 0) Color(0xFFFF6B6B) else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        item {
            Text(Strings.t("by_article"), Modifier.padding(8.dp), style = MaterialTheme.typography.titleMedium)
        }
        items(byArticle, key = { it.first }) { (article, sums) ->
            Text(
                "$article — ${Strings.t("plan")}: ${vm.money(sums.first)}, ${Strings.t("fact")}: ${vm.money(sums.second)}",
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (months.isEmpty() && byArticle.isEmpty()) {
            item { Text(Strings.t("empty"), Modifier.padding(16.dp)) }
        }
    }
}
