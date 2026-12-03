package dev.finhorizons

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.core.repo.CoreRepository
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.EntryView
import dev.finhorizons.core.model.Money
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.theme.FinHorizonsTheme
import dev.finhorizons.widget.QuickEntryWidgetProvider
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.datetime.todayIn

class QuickEntryActivity : FragmentActivity() {

    companion object {
        const val ACTION_NEW_EXPENSE = "dev.finhorizons.action.NEW_EXPENSE"
        const val ACTION_NEW_INCOME = "dev.finhorizons.action.NEW_INCOME"
        const val ACTION_SET_FACT = "dev.finhorizons.action.SET_FACT"
        const val EXTRA_ENTRY_ID = "entry_id"
    }

    private var picked by mutableStateOf<EntryView?>(null)
    private var newIncome by mutableStateOf<Boolean?>(null)

    @OptIn(kotlin.time.ExperimentalTime::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = CoreRepository(AndroidDatabaseFactory.create(this))
        val settings = repo.settings()
        val today = kotlin.time.Clock.System.todayIn(TimeZone.currentSystemDefault())
        val days = settings.quickDays.coerceIn(1, 30)
        val upcoming = repo.entriesBetween(today, today.plus(days, DateTimeUnit.DAY))
            .filter { it.entry.factK == null }
            .sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }))
        val entryId = intent.getLongExtra(EXTRA_ENTRY_ID, -1L).takeIf { it > 0 }
        picked = entryId?.let { id -> repo.entries().firstOrNull { it.entry.id == id } }
        when (intent.action) {
            ACTION_NEW_EXPENSE -> newIncome = false
            ACTION_NEW_INCOME -> newIncome = true
        }

        setContent {
            FinHorizonsTheme(settings.theme, settings.dynamicColor) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    when {
                        picked != null -> FactScreen(this, picked!!, settings.quickOpenAfter, today)
                        newIncome != null -> NewEntryScreen(this, newIncome!!, settings.quickOpenAfter, today)
                        else -> PickScreen(this, upcoming, settings.quickOpenAfter, onPick = { picked = it })
                    }
                }
            }
        }
    }

    fun saveFact(view: EntryView, factK: Long, openAfter: Boolean) {
        val repo = CoreRepository(AndroidDatabaseFactory.create(this))
        repo.setFact(view.entry.id, factK)
        afterSave(openAfter)
    }

    fun saveNew(income: Boolean, amountK: Long, name: String, today: LocalDate, openAfter: Boolean) {
        val repo = CoreRepository(AndroidDatabaseFactory.create(this))
        val settings = repo.settings()
        val wanted = if (income) settings.quickArticleIncome else settings.quickArticleExpense
        val kind = if (income) ArticleKind.INCOME else ArticleKind.EXPENSE
        val articleName = wanted.ifBlank {
            repo.articles().firstOrNull { it.kind == kind }?.name
                ?: if (income) "Прочие доходы" else "Прочие расходы"
        }
        val articleId = repo.ensureArticle(articleName, if (income) 1L else -1L)
        repo.insertEntry(today, name, articleId, 0L, amountK, "", "", repo.nextSortOrder(today))
        afterSave(openAfter)
    }

    private fun afterSave(openAfter: Boolean) {
        QuickEntryWidgetProvider.updateAll(applicationContext)
        if (openAfter) {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
            )
        }
        finish()
    }
}

@Composable
private fun PickScreen(activity: QuickEntryActivity, upcoming: List<EntryView>, openAfter: Boolean, onPick: (EntryView) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(Strings.t("quick_pick_entry"), style = MaterialTheme.typography.titleLarge)
        Text(
            Strings.t("quick_widget"),
            Modifier.padding(top = 2.dp, bottom = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Button(
                onClick = { activity.startActivity(newEntryIntent(activity, false)) },
                modifier = Modifier.weight(1f),
            ) { Text(Strings.t("quick_new_expense")) }
            Button(
                onClick = { activity.startActivity(newEntryIntent(activity, true)) },
                modifier = Modifier.weight(1f),
            ) { Text(Strings.t("quick_new_income")) }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(upcoming) { view ->
                FhCard(onClick = { onPick(view) }, contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(view.entry.name.ifEmpty { view.articleName }, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${RuFormats.formatDate(view.entry.date)} · ${Strings.t("plan")}: ${Money.formatRu(view.entry.amountK)} ₽",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        TextButton(
            onClick = { activity.finish() },
            Modifier.align(Alignment.End).padding(top = 8.dp),
        ) { Text(Strings.t("close")) }
    }
}

private fun newEntryIntent(activity: QuickEntryActivity, income: Boolean): Intent =
    Intent(activity, QuickEntryActivity::class.java).apply {
        action = if (income) QuickEntryActivity.ACTION_NEW_INCOME else QuickEntryActivity.ACTION_NEW_EXPENSE
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

@Composable
private fun FactScreen(activity: QuickEntryActivity, view: EntryView, openAfter: Boolean, today: LocalDate) {
    var amount by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(Strings.t("quick_pick_entry"), style = MaterialTheme.typography.titleLarge)
        Text(
            "${RuFormats.formatDate(view.entry.date)} · ${view.entry.name.ifEmpty { view.articleName}} · " +
                "${Strings.t("plan")}: ${Money.formatRu(view.entry.amountK)} ₽",
            Modifier.padding(top = 2.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            amount,
            { amount = it },
            label = { Text(Strings.t("quick_amount")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val parsed = Money.parseRu(amount)
                    if (parsed != null) {
                        val signed = if (view.entry.amountK < 0) -kotlin.math.abs(parsed) else kotlin.math.abs(parsed)
                        activity.saveFact(view, signed, openAfter)
                    }
                },
                enabled = Money.parseRu(amount) != null,
                modifier = Modifier.weight(1f),
            ) { Text(Strings.t("quick_save")) }
            TextButton(onClick = { activity.finish() }) { Text(Strings.t("cancel")) }
        }
    }
}

@Composable
private fun NewEntryScreen(activity: QuickEntryActivity, income: Boolean, openAfter: Boolean, today: LocalDate) {
    var amount by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(Strings.t(if (income) "quick_new_income" else "quick_new_expense"), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            amount,
            { amount = it },
            label = { Text(Strings.t("quick_amount")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        OutlinedTextField(
            name,
            { name = it },
            label = { Text(Strings.t("quick_name")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val parsed = Money.parseRu(amount)
                    if (parsed != null) {
                        val signed = if (income) kotlin.math.abs(parsed) else -kotlin.math.abs(parsed)
                        activity.saveNew(income, signed, name, today, openAfter)
                    }
                },
                enabled = Money.parseRu(amount) != null,
                modifier = Modifier.weight(1f),
            ) { Text(Strings.t("quick_save")) }
            TextButton(onClick = { activity.finish() }) { Text(Strings.t("cancel")) }
        }
    }
}
