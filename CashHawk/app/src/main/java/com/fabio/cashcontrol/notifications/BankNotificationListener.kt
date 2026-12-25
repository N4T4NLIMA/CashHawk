package com.fabio.cashcontrol.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.fabio.cashcontrol.CashHawkApp
import com.fabio.cashcontrol.domain.bankByPackage
import com.fabio.cashcontrol.domain.Suggestion
import com.fabio.cashcontrol.domain.parseNotification
import kotlinx.coroutines.launch

/**
 * Recebe as notificações do aparelho (só depois que o usuário libera o acesso).
 * Tudo é processado no próprio celular: o app não tem permissão de internet.
 */
class BankNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        // Ignora o resumo de grupo, que repete as notificações individuais
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        val parsed = parseNotification(title, text) ?: return

        val app = application as CashHawkApp
        app.scope.launch {
            val bank = bankByPackage(pkg)
            // App desconhecido: guarda só o nome do pacote e espera o usuário ativar
            if (bank == null && !app.settings.isEnabled(pkg)) {
                app.settings.markSeen(pkg)
                return@launch
            }
            app.repository.addSuggestion(
                Suggestion(
                    bank = bank?.name ?: appLabel(pkg),
                    bankKey = bank?.key,
                    rawText = "$title\n$text",
                    description = parsed.description,
                    amountCents = parsed.amountCents,
                    type = parsed.type,
                    method = parsed.method,
                    postedAt = sbn.postTime,
                    fingerprint = "$pkg|$title|$text".hashCode()
                )
            )
        }
    }

    private fun appLabel(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}
