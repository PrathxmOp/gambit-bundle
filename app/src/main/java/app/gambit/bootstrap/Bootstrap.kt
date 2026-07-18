package app.gambit.bootstrap

import android.util.Log
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam

class Bootstrap : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: LoadPackageParam) {
        if (lpparam.packageName != "com.chess") return
        Log.i("GambitBootstrap", "Successfully injected into com.chess!")
        try {
            Hooks.init(lpparam.classLoader)
        } catch (t: Throwable) {
            Log.e("GambitBootstrap", "Failed to initialize hooks", t)
        }
    }
}
