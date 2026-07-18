package app.gambit.bootstrap

import android.app.AndroidAppHelper
import android.util.Log
import app.prathxm.chess.extension.stockfish.StockfishExtension
import app.prathxm.chess.extension.lichesspuzzle.LichessPuzzleExtension
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.lang.reflect.Array
import java.lang.reflect.Method

object Hooks {
    private const val TAG = "GambitHooks"

    fun init(classLoader: ClassLoader) {
        Log.i(TAG, "Initializing hooks...")
        
        hookAdFree(classLoader)
        hookBotUnlock(classLoader)
        hookStockfishAndConnectivity(classLoader)
        hookLichessPuzzle(classLoader)
        
        Log.i(TAG, "Hooks initialization complete!")
    }

    private fun hookAdFree(classLoader: ClassLoader) {
        try {
            val loginDataClass = "com.chess.net.model.LoginData"
            val userDataClass = "com.chess.net.model.UserData"

            XposedHelpers.findAndHookMethod(loginDataClass, classLoader, "getShow_ads", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = false
                }
            })

            XposedHelpers.findAndHookMethod(loginDataClass, classLoader, "getShow_interstitial_ads", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = java.lang.Boolean.FALSE
                }
            })

            XposedHelpers.findAndHookMethod(userDataClass, classLoader, "getShow_ads", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = java.lang.Boolean.FALSE
                }
            })

            XposedHelpers.findAndHookMethod(userDataClass, classLoader, "getShow_interstitial_ads", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = java.lang.Boolean.FALSE
                }
            })

            XposedHelpers.findAndHookMethod(loginDataClass, classLoader, "getPremium_status", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val username = XposedHelpers.callMethod(param.thisObject, "getUsername") as? String
                    if (!username.isNullOrEmpty()) {
                        param.result = 3 // Diamond
                    } else {
                        param.result = 0
                    }
                }
            })

            XposedHelpers.findAndHookMethod("com.chess.apputils.SharedPreferencesSessionStore", classLoader, "i", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val session = XposedHelpers.callMethod(param.thisObject, "getSession")
                    if (session != null) {
                        val username = XposedHelpers.callMethod(session, "getUsername") as? String
                        if (!username.isNullOrEmpty()) {
                            param.result = false // isGuest = false
                            return
                        }
                    }
                    param.result = true
                }
            })

            XposedHelpers.findAndHookMethod(userDataClass, classLoader, "getPremium_status", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val diamondStatus = StockfishExtension.getDiamondStatus()
                    if (diamondStatus != null) {
                        param.result = diamondStatus
                    }
                }
            })
            
            Log.i(TAG, "Ad-Free hooks successfully placed.")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed placing Ad-Free hooks", t)
        }
    }

    private fun hookBotUnlock(classLoader: ClassLoader) {
        try {
            val personalityBotClass = "com.chess.features.versusbots.Bot\$PersonalityBot"

            // PersonalityBot.i() and k() -> returns Z
            for (methodName in listOf("i", "k")) {
                try {
                    XposedHelpers.findAndHookMethod(personalityBotClass, classLoader, methodName, object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            param.result = true
                        }
                    })
                } catch (ignored: Throwable) {}
            }

            // PersonalityBot.E() and B() -> returns Z
            for (methodName in listOf("E", "B")) {
                try {
                    XposedHelpers.findAndHookMethod(personalityBotClass, classLoader, methodName, object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            param.result = false
                        }
                    })
                } catch (ignored: Throwable) {}
            }

            val protoBotClass = "chesscom.bots.v1.BotPersonality"
            XposedHelpers.findAndHookMethod(protoBotClass, classLoader, "getCan_play", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = java.lang.Boolean.TRUE
                }
            })

            XposedHelpers.findAndHookMethod(protoBotClass, classLoader, "getEnabled", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = true
                }
            })

            XposedHelpers.findAndHookMethod(protoBotClass, classLoader, "getPremium", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = java.lang.Boolean.FALSE
                }
            })

            // Dynamic hook for LockedBots check method:
            // Matches class in com.chess.features.versusbots.ui.* package with 1 Set field
            // and a method taking Bot and returning boolean.
            val botClass = classLoader.loadClass("com.chess.features.versusbots.Bot")
            val lockedBotsClass = findClass(classLoader, "com.chess.features.versusbots.ui.") { clazz ->
                clazz.declaredFields.size == 1 &&
                clazz.declaredFields.any { java.util.Set::class.java.isAssignableFrom(it.type) } &&
                clazz.declaredMethods.any { method ->
                    method.returnType == Boolean::class.javaPrimitiveType &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0] == botClass
                }
            }

            if (lockedBotsClass != null) {
                val method = lockedBotsClass.declaredMethods.first { m ->
                    m.returnType == Boolean::class.javaPrimitiveType &&
                    m.parameterTypes.size == 1 &&
                    m.parameterTypes[0] == botClass
                }
                XposedBridge.hookMethod(method, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = false // Not locked!
                    }
                })
                Log.i(TAG, "LockedBots check method dynamic hook succeeded.")
            } else {
                Log.e(TAG, "LockedBots check class not found via dynamic fingerprinting.")
            }

            Log.i(TAG, "Bot Unlock hooks successfully placed.")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed placing Bot Unlock hooks", t)
        }
    }

    private fun hookStockfishAndConnectivity(classLoader: ClassLoader) {
        try {
            // Hook PositionSetter and GetPosition
            val cbViewModelStateClass = classLoader.loadClass("com.chess.chessboard.vm.movesinput.CBViewModelStateImpl")
            val getPositionMethod = cbViewModelStateClass.declaredMethods.find { it.name == "getPosition" }
            val positionType = getPositionMethod?.returnType
            if (positionType != null) {
                val setterMethod = cbViewModelStateClass.declaredMethods.find { method ->
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0] == positionType &&
                    method.returnType == Void.TYPE &&
                    method.name != "<init>"
                }
                if (setterMethod != null) {
                    XposedBridge.hookMethod(setterMethod, object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            StockfishExtension.onBoardChanged(param.thisObject, param.args[0])
                        }
                    })
                }
            }

            // Hook SetMoveArrows
            XposedHelpers.findAndHookMethod(
                "com.chess.chessboard.vm.movesinput.CBViewModelStateImpl",
                classLoader,
                "a2",
                java.util.List::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        StockfishExtension.onArrowsChanged(param.thisObject, (param.args[0] as? List<*>) ?: emptyList<Any>())
                    }
                }
            )

            // Hook OptionalPainters
            val painterTypeClass = classLoader.loadClass("com.chess.internal.utils.chessboard.ChessBoardViewOptionalPainterType")
            val painterHelperClass = findClass(classLoader, "com.chess.") { clazz ->
                clazz.name.contains("ChessBoardViewOptionalPainterType") &&
                clazz.declaredMethods.any { method ->
                    method.name == "b" &&
                    method.parameterTypes.size == 7 &&
                    method.parameterTypes[3] == Array.newInstance(painterTypeClass, 0).javaClass
                }
            }
            if (painterHelperClass != null) {
                val method = painterHelperClass.declaredMethods.first { m ->
                    m.name == "b" &&
                    m.parameterTypes.size == 7 &&
                    m.parameterTypes[3] == Array.newInstance(painterTypeClass, 0).javaClass
                }
                XposedBridge.hookMethod(method, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val array = param.args[3] as? kotlin.Array<Any>
                        if (array != null) {
                            param.args[3] = StockfishExtension.ensureHintArrowsEnabled(array)
                        }
                    }
                })
            }

            // Hook MainApplication onCreate
            XposedHelpers.findAndHookMethod(
                "com.chess.MainApplication",
                classLoader,
                "onCreate",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        StockfishExtension.ensureEngineReady()
                    }
                }
            )

            // Hook GameAnalysisPermissions
            val permissionClass = "com.chess.entities.GameAnalysisPermissions"
            val permissionNames = listOf("canCreate", "canMoveFeedback", "canMoveStrength", "canViewAccuracyAndMoves", "canViewCoachCommentary")
            for (pName in permissionNames) {
                val getterName = "get" + pName.replaceFirstChar { it.uppercase() }
                try {
                    XposedHelpers.findAndHookMethod(permissionClass, classLoader, getterName, object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            param.result = StockfishExtension.getAnalysisPermission(param.result as Boolean, pName)
                        }
                    })
                } catch (ignored: Throwable) {}
            }

            // Hook GameAnalysisRepository
            val repoImplClass = classLoader.loadClass("com.chess.gamereview.repository.GameAnalysisRepositoryImpl")
            val getAnalysisMethod = repoImplClass.declaredMethods.find { method ->
                method.name == "b" &&
                method.parameterTypes.size == 7 &&
                method.parameterTypes[1] == String::class.java
            }
            if (getAnalysisMethod != null) {
                XposedBridge.hookMethod(getAnalysisMethod, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = StockfishExtension.getLocalAnalysisFlow(
                            param.thisObject,
                            param.args[0],
                            param.args[1] as? String,
                            param.args[2],
                            param.args[3],
                            (param.args[4] as? Set<*>) ?: emptySet<Any>(),
                            param.args[5],
                            param.args[6]
                        )
                    }
                })
            }

            // Hook GameReview Helpers (v0/u0 classes)
            val variantDClass = classLoader.loadClass("com.chess.chessboard.variants.d")
            val evalClass = classLoader.loadClass("com.chess.gamereview.repository.AnalyzedGameData\$AnalyzedPosition\$Eval")
            val apiNClass = classLoader.loadClass("com.chess.gamereview.api.n")
            val analyzedPosClass = classLoader.loadClass("com.chess.gamereview.repository.AnalyzedGameData\$AnalyzedPosition")
            val historyIClass = classLoader.loadClass("com.chess.chessboard.history.i")
            val apiDClass = classLoader.loadClass("com.chess.gamereview.api.d")

            val reviewClasses = listOf("com.chess.gamereview.v2.v0", "com.chess.gamereview.v2.u0")
            for (className in reviewClasses) {
                try {
                    val targetClass = classLoader.loadClass(className)
                    
                    // Hook D/E method returning api.n
                    val methodD = targetClass.declaredMethods.find { method ->
                        (method.name == "D" || method.name == "E") &&
                        method.parameterTypes.size == 2 &&
                        method.parameterTypes[0] == variantDClass &&
                        method.parameterTypes[1] == evalClass &&
                        method.returnType == apiNClass
                    }
                    if (methodD != null) {
                        XposedBridge.hookMethod(methodD, object : XC_MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam) {
                                param.result = null
                            }
                        })
                    }

                    // Hook J/K method returning api.d
                    val methodJ = targetClass.declaredMethods.find { method ->
                        (method.name == "J" || method.name == "K") &&
                        method.parameterTypes.size == 4 &&
                        method.parameterTypes[0] == analyzedPosClass &&
                        method.parameterTypes[1] == historyIClass &&
                        method.parameterTypes[2] == classLoader.loadClass(permissionClass) &&
                        method.parameterTypes[3] == java.lang.Boolean.TYPE &&
                        method.returnType == apiDClass
                    }
                    if (methodJ != null) {
                        XposedBridge.hookMethod(methodJ, object : XC_MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam) {
                                val a = param.thisObject
                                val b = param.args[0]
                                if (!StockfishExtension.shouldUseDummyMove(a, b)) return
                                
                                val history = param.args[1]
                                val variantD = history.javaClass.getMethod("e").invoke(history)
                                val side = variantD.javaClass.getMethod("getSideToMove").invoke(variantD)

                                val scoreCompanionClass = classLoader.loadClass("com.chess.entities.Score\$Companion")
                                val companionInstance = scoreCompanionClass.getField("Companion").get(null)
                                val fromMethod = scoreCompanionClass.getMethod("from", java.lang.Float.TYPE, java.lang.Integer::class.java, classLoader.loadClass("com.chess.entities.Color"))
                                val score = fromMethod.invoke(companionInstance, 0f, null, side)

                                val classificationClass = classLoader.loadClass("com.chess.compengine.AnalysisMoveClassification")
                                val classification = classificationClass.getField("g").get(null)

                                val kClass = classLoader.loadClass("com.chess.gamereview.api.k")
                                val kConstructor = kClass.getConstructor(
                                    historyIClass,
                                    classificationClass,
                                    apiNClass,
                                    historyIClass,
                                    classLoader.loadClass("com.chess.entities.Score"),
                                    classLoader.loadClass("com.chess.gamereview.api.k\$a"),
                                    classLoader.loadClass("com.chess.coach.AnimatedCoachExpression")
                                )
                                val kInstance = kConstructor.newInstance(history, classification, null, null, score, null, null)

                                val dConstructor = apiDClass.getConstructor(kClass, kClass)
                                val dInstance = dConstructor.newInstance(kInstance, null)

                                param.result = dInstance
                            }
                        })
                    }
                } catch (ignored: Throwable) {}
            }

            // Hook Connectivity checks
            val connectivityClass = "com.chess.utils.android.misc.ConnectivityUtilImpl"
            XposedHelpers.findAndHookMethod(connectivityClass, classLoader, "b", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = false // isOffline = false
                }
            })
            XposedHelpers.findAndHookMethod(connectivityClass, classLoader, "c", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = true // isOnline = true
                }
            })

            // Hook GameAnalysisServiceImpl permissions
            val serviceClass = classLoader.loadClass("com.chess.net.v1.analysis.GameAnalysisServiceImpl")
            val getPermissionsMethod = serviceClass.declaredMethods.find { method ->
                method.name == "a" &&
                method.parameterTypes.size == 2 &&
                method.parameterTypes[0].name.contains("CompatGameIdAndType") &&
                method.returnType == Any::class.java
            }
            if (getPermissionsMethod != null) {
                XposedBridge.hookMethod(getPermissionsMethod, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = StockfishExtension.getFullGameAnalysisPermissions()
                    }
                })
            }

            Log.i(TAG, "Stockfish and Connectivity hooks successfully placed.")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed placing Stockfish/Connectivity hooks", t)
        }
    }

    private fun hookLichessPuzzle(classLoader: ClassLoader) {
        try {
            // 1. NewDailyPuzzleServiceImpl.a(String, Continuation) -> daily puzzle get
            XposedHelpers.findAndHookMethod(
                "com.chess.features.puzzles.daily.net.NewDailyPuzzleServiceImpl",
                classLoader,
                "a",
                String::class.java,
                Any::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = LichessPuzzleExtension.getDailyPuzzle(
                            param.args[0] as? String,
                            param.args[1]
                        )
                    }
                }
            )

            // 2. NewDailyPuzzleServiceImpl.b(Int, DailyPuzzleAction, DailyPuzzleHintState, Continuation) -> daily puzzle submit
            val actionClass = classLoader.loadClass("chesscom.puzzles.v2alpha.DailyPuzzleAction")
            val hintClass = classLoader.loadClass("chesscom.puzzles.v2alpha.DailyPuzzleHintState")
            val submitMethod = classLoader.loadClass("com.chess.features.puzzles.daily.net.NewDailyPuzzleServiceImpl").declaredMethods.find { method ->
                method.name == "b" &&
                method.parameterTypes.size == 4 &&
                method.parameterTypes[0] == Int::class.javaPrimitiveType &&
                method.parameterTypes[1] == actionClass &&
                method.parameterTypes[2] == hintClass
            }
            if (submitMethod != null) {
                XposedBridge.hookMethod(submitMethod, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = LichessPuzzleExtension.submitDailyPuzzleAction(
                            param.args[0] as Int,
                            param.args[1],
                            param.args[2],
                            param.args[3]
                        )
                    }
                })
            }

            // 3. PuzzlePaywallGate.b(PathPuzzlesMode)
            val pathPuzzlesModeClass = classLoader.loadClass("com.chess.navigationinterface.PathPuzzlesMode")
            XposedHelpers.findAndHookMethod(
                "com.chess.home.play.PuzzlePaywallGate",
                classLoader,
                "b",
                pathPuzzlesModeClass,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = true
                    }
                }
            )

            // 4. PuzzlePaywallGate.c(Throwable)
            XposedHelpers.findAndHookMethod(
                "com.chess.home.play.PuzzlePaywallGate",
                classLoader,
                "c",
                Throwable::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = false
                    }
                }
            )

            // 5. PuzzlePaywallGate.d(PathPuzzlesMode, Continuation) -> daily puzzle paywall check bypass
            val checkMethod = classLoader.loadClass("com.chess.home.play.PuzzlePaywallGate").declaredMethods.find { method ->
                method.name == "d" &&
                method.parameterTypes.size == 2 &&
                method.parameterTypes[0] == pathPuzzlesModeClass
            }
            if (checkMethod != null) {
                XposedBridge.hookMethod(checkMethod, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        LichessPuzzleExtension.launchLichessActivity()
                        param.throwable = java.util.concurrent.CancellationException("Lichess puzzle launched")
                    }
                })
            }

            // 6. PuzzleOfflineLimit.f(Int, Continuation) -> puzzle offline limit bypass
            val offlineClass = classLoader.loadClass("com.chess.internal.puzzles.PuzzleOfflineLimit")
            val fMethod = offlineClass.declaredMethods.find { method ->
                method.name == "f" &&
                method.parameterTypes.size == 2 &&
                method.parameterTypes[0] == Int::class.javaPrimitiveType
            }
            if (fMethod != null) {
                XposedBridge.hookMethod(fMethod, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = kotlin.Unit
                    }
                })
            }

            // 7. SessionStore.i() and SessionStore.t() / u()
            val sessionStoreClass = "com.chess.net.v1.users.SessionStore"
            XposedHelpers.findAndHookMethod(sessionStoreClass, classLoader, "i", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.result = true
                }
            })

            for (methodName in listOf("t", "u")) {
                try {
                    XposedHelpers.findAndHookMethod(sessionStoreClass, classLoader, methodName, object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            param.result = true
                        }
                    })
                } catch (ignored: Throwable) {}
            }

            Log.i(TAG, "Lichess Puzzle hooks successfully placed.")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed placing Lichess Puzzle hooks", t)
        }
    }

    // Helper class scanner to resolve obfuscated classes from APK dex files
    private fun findClass(
        classLoader: ClassLoader,
        packagePrefix: String,
        predicate: (Class<*>) -> Boolean
    ): Class<*>? {
        try {
            val context = AndroidAppHelper.currentApplication() ?: return null
            val paths = mutableListOf<String>()
            paths.add(context.applicationInfo.sourceDir)
            context.applicationInfo.splitSourceDirs?.let { paths.addAll(it) }

            for (path in paths) {
                val dexFile = dalvik.system.DexFile(path)
                val entries = dexFile.entries()
                while (entries.hasMoreElements()) {
                    val className = entries.nextElement()
                    if (className.startsWith(packagePrefix)) {
                        try {
                            val clazz = classLoader.loadClass(className)
                            if (predicate(clazz)) {
                                return clazz
                            }
                        } catch (ignored: Throwable) {}
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Class scanning error", t)
        }
        return null
    }
}
