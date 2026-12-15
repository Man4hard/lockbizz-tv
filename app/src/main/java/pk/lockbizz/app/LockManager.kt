package pk.lockbizz.app

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserManager

object LockManager {
    fun admin(ctx: Context) = ComponentName(ctx, LockbizzAdminReceiver::class.java)
    fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)
    fun isOwner(ctx: Context) = dpm(ctx).isDeviceOwnerApp(ctx.packageName)

    private val RESTRICTIONS = listOf(
        UserManager.DISALLOW_FACTORY_RESET, UserManager.DISALLOW_SAFE_BOOT,
        UserManager.DISALLOW_ADD_USER, UserManager.DISALLOW_DEBUGGING_FEATURES,
        UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, UserManager.DISALLOW_UNINSTALL_APPS,
    )

    /** Applied once after provisioning; persists while financed. */
    fun applyBasePolicy(ctx: Context) {
        if (!isOwner(ctx)) return
        val d = dpm(ctx); val a = admin(ctx)
        // Kiosk allow-list first: without it Android only "pins" the lock screen and Back+Overview escapes it.
        // Each step runs on its own so one failing call on some phones cannot skip the rest.
        runCatching { d.setLockTaskPackages(a, kioskPackages(ctx)) }
        runCatching { d.setLockTaskFeatures(a, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS or
                DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO) }
        RESTRICTIONS.forEach { r -> runCatching { d.addUserRestriction(a, r) } }
        runCatching { d.setUninstallBlocked(a, ctx.packageName, true) }
        runCatching { applyAppPolicy(ctx) }
    }

    /** Make sure the lock screen is allowed to run as a true kiosk (not just a pinned app). */
    fun ensureKiosk(ctx: Context) {
        if (!isOwner(ctx) || SecureStore(ctx).released) return
        val d = dpm(ctx)
        if (!d.isLockTaskPermitted(ctx.packageName)) { applyBasePolicy(ctx); return }
        // Phones enrolled with an older app keep their old allow-list; add what is missing (emergency dialer).
        runCatching {
            val wanted = kioskPackages(ctx)
            if (!d.getLockTaskPackages(admin(ctx)).toSet().containsAll(wanted.toSet())) d.setLockTaskPackages(admin(ctx), wanted)
        }
    }

    /** TV kiosk opens only this app; contact QR is rendered inside it. */
    fun kioskPackages(ctx: Context): Array<String> = arrayOf(ctx.packageName)

    fun applyAppPolicy(ctx: Context) {
        if (!isOwner(ctx)) return
        val s = SecureStore(ctx)
        val blocked = s.blockedPackages.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val pm = ctx.packageManager
        // Unhide everything previously hidden that is no longer blocked.
        pm.getInstalledApplications(android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES).forEach {
            val hide = it.packageName in blocked
            if (dpm(ctx).isApplicationHidden(admin(ctx), it.packageName) != hide)
                dpm(ctx).setApplicationHidden(admin(ctx), it.packageName, hide)
        }
    }

    fun lock(ctx: Context, reason: String) {
        val s = SecureStore(ctx)
        if (s.released) return
        if (reason == "remote" || reason == "clock_tamper") s.offlineUnlockUntil = 0L
        if (!s.locked) EventQueue.add(ctx, "lock", mapOf("reason" to reason))
        s.locked = true
        // Re-launching a lock screen that is already showing makes the TV picture flash on every check-in.
        if (LockActivity.visible) return
        ctx.startActivity(Intent(ctx, LockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
    }

    fun unlock(ctx: Context, reason: String) {
        val s = SecureStore(ctx)
        if (s.locked) EventQueue.add(ctx, "unlock", mapOf("reason" to reason))
        s.locked = false
        ctx.sendBroadcast(Intent(LockActivity.ACTION_FINISH).setPackage(ctx.packageName))
    }

    /** Mark released only after this app's management restrictions are actually removed. */
    fun release(ctx: Context) {
        val s=SecureStore(ctx)
        if(isOwner(ctx)) {
            val d=dpm(ctx);val a=admin(ctx)
            s.blockedPackages="";applyAppPolicy(ctx)
            RESTRICTIONS.forEach{d.clearUserRestriction(a,it)}
            d.setUninstallBlocked(a,ctx.packageName,false)
            d.setLockTaskPackages(a,arrayOf())
            @Suppress("DEPRECATION") d.clearDeviceOwnerApp(ctx.packageName)
            check(!isOwner(ctx)){"Device management release was not confirmed"}
        }
        unlock(ctx,"release")
        s.released=true
        EventQueue.add(ctx,"unlock",mapOf("reason" to "released"))
        EventQueue.flushBlocking(ctx)
        Scheduler.cancelAll(ctx)
    }

    /** Decide lock state from local data only (offline-safe). */
    /** No grace period: the server sends 0 days, so the phone locks at 12:00 am Pakistan time when the due date starts. */
    fun lockAt(s: SecureStore): Long = OfflineUnlock.lockAt(
        s.dueDateMillis + s.graceDays * ReminderPlan.DAY, s.offlineUnlockUntil
    )

    fun evaluate(ctx: Context) {
        val s = SecureStore(ctx)
        if (s.released || s.dueDateMillis == 0L) return
        if (ClockGuard.check(ctx)) { lock(ctx, "clock_tamper"); return }
        if (OfflineUnlock.isActive(ClockGuard.trustedNow(ctx), s.offlineUnlockUntil)) return
        if (ClockGuard.trustedNow(ctx) >= lockAt(s)) lock(ctx, "overdue")
        else if (s.locked) lock(ctx, "still_locked") // keep showing lock screen until unlocked
    }

}
