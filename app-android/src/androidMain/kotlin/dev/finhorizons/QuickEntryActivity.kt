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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.EntryView
import dev.finhorizons.core.model.Money
import dev.finhorizons.core.repo.CoreRepository
import dev.finhorizons.ui.PlatformActions
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.flow.EntryEditorDialog
import dev.finhorizons.ui.flow.EntryEditorState
import dev.finhorizons.ui.flow.FactDialog
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.theme.FinHorizonsTheme
import dev.finhorizons.ui.viewmodel.AppViewModel
import dev.finhorizons.widget.QuickEntryWidgetProvider
import kotlin.time.ExperimentalTime
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.coroutines.runBlocking

class QuickEntryActivity : FragmentActivity() {

    companion object {
        const val ACTION_NEW_EXPENSE = "dev.finhorizons.action.NEW_EXPENSE"
        const val ACTION_NEW_INCOME = "dev.finhorizons.action.NEW_INCOME"
        const val ACTION_SET_FACT = "dev.finhorizons.action.SET_FACT"
        const val EXTRA_ENTRY_ID = "entry_id"
    }

    private var picked by mutableStateOf<EntryView?>(null)
    private var newIncome by mutableStateOf<Boolean?>(null)
    private lateinit var vm: AppViewModel

    @OptIn(ExperimentalTime::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val platform = PlatformActions(this, AndroidDatabaseFactory.DEFAULT_NAME, defaultBackupDir())
        val repo = runBlocking { platform.initialRepoAsync() }
        vm = AppViewModel(repo, platform)
        runBlocking { vm.loadInitial() }
        val today = kotlin.time.Clock.System.todayIn(kotlinx.datetime.TimeZone.currentSystemDefault())
        val days = vm.settings.quickDays.coerceIn(1, 30)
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
            FinHorizonsTheme(vm.settings.theme, vm.settings.dynamicColor) {
                QuickEntryDialog(this) {
                    when {
                        picked != null -> FactDialog(vm, picked!!, onDismiss = { afterSave(vm.settings.quickOpenAfter) })
                        newIncome != null -> EntryEditorDialog(
                            vm,
                            EntryEditorState(date = today, defaultArticleId = defaultArticleId(newIncome == true)),
                            onDismiss = { finish() },
                            onSave = { afterSave(vm.settings.quickOpenAfter) },
                        )
                        else -> PickScreen(this, upcoming, onPick = { picked = it })
                    }
                }
            }
        }
    }

    private fun defaultBackupDir(): String =
        getExternalFilesDir("backups")?.absolutePath ?: filesDir.resolve("backups").absolutePath

    private fun defaultArticleId(income: Boolean): Long? {
        val wanted = if (income) vm.settings.quickArticleIncome else vm.settings.quickArticleExpense
        val kind = if (income) ArticleKind.INCOME else ArticleKind.EXPENSE
        if (wanted.isNotBlank()) {
            vm.articles.firstOrNull { it.name.trim().lowercase() == wanted.trim().lowercase() }?.let { return it.id }
        }
        return vm.articles.firstOrNull { it.kind == kind }?.id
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
private fun QuickEntryDialog(activity: QuickEntryActivity, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = { activity.finish() },
        properties = DialogProperties(usePlatformDefaultWidth = true),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surface,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun PickScreen(activity: QuickEntryActivity, upcoming: List<EntryView>, onPick: (EntryView) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Text(Strings.t("quick_pick_entry"), style = MaterialTheme.typography.titleLarge)
        Text(
            Strings.t("quick_widget"),
            Modifier.padding(top = 2.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Button(
                onClick = { activity.startActivity(newEntryIntent(activity, false)) },
                modifier = Modifier.weight(1f),
            ) { Text(Strings.t("quick_new_expense")) }
            Button(
                onClick = { activity.startActivity(newEntryIntent(activity, true)) },
                modifier = Modifier.weight(1f),
            ) { Text(Strings.t("quick_new_income")) }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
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
            Modifier.align(Alignment.End).padding(top = 4.dp),
        ) { Text(Strings.t("close")) }
    }
}

private fun newEntryIntent(activity: QuickEntryActivity, income: Boolean): Intent =
    Intent(activity, QuickEntryActivity::class.java).apply {
        action = if (income) QuickEntryActivity.ACTION_NEW_INCOME else QuickEntryActivity.ACTION_NEW_EXPENSE
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
