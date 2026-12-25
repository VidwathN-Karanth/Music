package io.github.vidwathnkaranth.songnotes.core.quiet

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.service.notification.Condition
import android.service.notification.ZenPolicy
import io.github.vidwathnkaranth.songnotes.MainActivity
import io.github.vidwathnkaranth.songnotes.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

/**
 * Do Not Disturb while notes are open. The app owns one rule and only ever switches that rule,
 * so Do Not Disturb you turned on yourself is never touched. The strictest active rule wins.
 */
class Quiet(private val context: Context, private val scope: CoroutineScope) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val inOrder = Dispatchers.IO.limitedParallelism(1)
    private val condition: Uri = Uri.parse("condition://${context.packageName}/reading")

    val allowed get() = manager.isNotificationPolicyAccessGranted

    fun on(alarms: Boolean, starred: Boolean) = scope.launch(inOrder) {
        if (allowed) runCatching {
            val id = saveRule(alarms, starred)
            manager.setAutomaticZenRuleState(id, state(Condition.STATE_TRUE))
        }
    }

    fun off() = scope.launch(inOrder) { offNow() }

    /** Also called at every launch and from the crash handler, so the phone never stays silent. */
    fun offNow() {
        if (allowed) runCatching {
            manager.automaticZenRules.keys.forEach { manager.setAutomaticZenRuleState(it, state(Condition.STATE_FALSE)) }
        }
    }

    private fun state(value: Int) = Condition(condition, context.getString(R.string.app_name), value)

    private fun saveRule(alarms: Boolean, starred: Boolean): String {
        val people = if (starred) ZenPolicy.PEOPLE_TYPE_STARRED else ZenPolicy.PEOPLE_TYPE_NONE
        val policy = ZenPolicy.Builder().disallowAllSounds().allowMedia(true).allowAlarms(alarms)
            .allowCalls(people).allowRepeatCallers(false).hideAllVisualEffects().build()
        val rule = AutomaticZenRule(
            context.getString(R.string.app_name) + ": notes open", null, ComponentName(context, MainActivity::class.java),
            condition, policy, NotificationManager.INTERRUPTION_FILTER_PRIORITY, true,
        )
        val existing = manager.automaticZenRules.entries.firstOrNull() ?: return manager.addAutomaticZenRule(rule)
        val old = existing.value
        if (old.zenPolicy != policy || old.name != rule.name) manager.updateAutomaticZenRule(existing.key, rule)
        return existing.key
    }

    /** What the phone is really doing, whoever asked for it. Drives the small moon. */
    val silent: Flow<Boolean> = callbackFlow {
        fun now() = manager.currentInterruptionFilter.let {
            it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { trySend(now()) }
        }
        context.registerReceiver(receiver, IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED))
        trySend(now())
        awaitClose { context.unregisterReceiver(receiver) }
    }
}
