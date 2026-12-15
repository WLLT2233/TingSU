package me.weishu.kernelsu.tingbridge

import android.os.Binder
import android.os.Bundle
import androidx.core.os.BundleCompat
import androidx.core.os.bundleOf
import moe.shizuku.api.BinderContainer
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants.USER_SERVICE_ARG_TOKEN
import rikka.shizuku.ShizukuProvider

class TingBridgeProvider : ShizukuProvider() {
    override fun onCreate(): Boolean {
        disableAutomaticSuiInitialization()
        return super.onCreate()
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val uid = Binder.getCallingUid()
        if (uid != 0 && uid != 2000) return null
        if (method != "sendUserService") return super.call(method, arg, extras)

        extras ?: return null
        extras.classLoader = BinderContainer::class.java.classLoader
        val token = extras.getString(USER_SERVICE_ARG_TOKEN) ?: return null
        val service = BundleCompat.getParcelable(extras, EXTRA_BINDER, BinderContainer::class.java)?.binder
            ?: return null
        val server = Shizuku.getBinder()?.takeIf { it.isBinderAlive } ?: return null
        if (Shizuku.getUid() != uid) return null
        Shizuku.attachUserService(service, bundleOf(USER_SERVICE_ARG_TOKEN to token))
        return bundleOf(EXTRA_BINDER to BinderContainer(server))
    }

    private companion object {
        const val EXTRA_BINDER = "moe.shizuku.privileged.api.intent.extra.BINDER"
    }
}
