package me.weishu.kernelsu.tingbridge

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.core.os.BundleCompat
import me.weishu.kernelsu.R
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants.REQUEST_PERMISSION_REPLY_ALLOWED
import rikka.shizuku.ShizukuApiConstants.REQUEST_PERMISSION_REPLY_IS_ONETIME
import rikka.shizuku.server.ServerConstants

class TingBridgePermissionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = BundleCompat.getParcelable(intent.extras ?: Bundle.EMPTY, "applicationInfo", ApplicationInfo::class.java)
        val uid = intent.getIntExtra("uid", -1)
        val pid = intent.getIntExtra("pid", -1)
        val request = intent.getIntExtra("requestCode", -1)
        val server = Shizuku.getBinder()
        if (app == null || uid != app.uid || pid <= 0 || server?.isBinderAlive != true ||
            intent.action != ServerConstants.REQUEST_PERMISSION_ACTION
        ) {
            finish()
            return
        }

        val appLabel = app.loadLabel(packageManager).toString().lineSequence().firstOrNull().orEmpty().take(80)
        val access = getString(if (Shizuku.getUid() == 0) R.string.tingbridge_root else R.string.tingbridge_adb)
        fun respond(allowed: Boolean, once: Boolean) {
            if (server === Shizuku.getBinder() && server.isBinderAlive) {
                try {
                    Shizuku.dispatchPermissionConfirmationResult(
                        uid, pid, request,
                        Bundle().apply {
                            putBoolean(REQUEST_PERMISSION_REPLY_ALLOWED, allowed)
                            putBoolean(REQUEST_PERMISSION_REPLY_IS_ONETIME, once)
                        },
                    )
                } catch (_: RuntimeException) {
                    // The service can stop while the prompt is open.
                }
            }
            finish()
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.setHideOverlayWindows(true)
        AlertDialog.Builder(this)
            .setTitle(R.string.tingbridge_permission_title)
            .setMessage(getString(R.string.tingbridge_permission_message, appLabel, app.packageName, access))
            .setPositiveButton(R.string.tingbridge_allow) { _, _ -> respond(true, false) }
            .setNeutralButton(R.string.tingbridge_allow_once) { _, _ -> respond(true, true) }
            .setNegativeButton(R.string.tingbridge_deny) { _, _ -> respond(false, true) }
            .setOnCancelListener { respond(false, true) }
            .show()
    }
}
