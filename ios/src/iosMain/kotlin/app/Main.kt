package github.qwenz.vexel.ios

import android.content.Context
import androidx.compose.ui.window.ComposeUIViewController
import github.qwenz.vexel.data.Library
import github.qwenz.vexel.data.ProjectStore
import github.qwenz.vexel.render.installTextMetrics
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.render.Fonts
import github.qwenz.vexel.render.IconLibrary
import java.io.File
import kotlin.experimental.ExperimentalNativeApi
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toCValues
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSLibraryDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSStringFromClass
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDelegateProtocol
import platform.UIKit.UIApplicationDelegateProtocolMeta
import platform.UIKit.UIApplicationMain
import platform.UIKit.UIResponder
import platform.UIKit.UIResponderMeta
import platform.UIKit.UIScreen
import platform.UIKit.UIWindow

private var launchArgs: Array<String> = emptyArray()

private fun directory(kind: ULong): String = NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).first() as String

class AppDelegate : UIResponder, UIApplicationDelegateProtocol {
    @OverrideInit
    constructor() : super()

    companion object : UIResponderMeta(), UIApplicationDelegateProtocolMeta

    private var mainWindow: UIWindow? = null
    override fun window(): UIWindow? = mainWindow
    override fun setWindow(window: UIWindow?) { mainWindow = window }

    override fun application(application: UIApplication, didFinishLaunchingWithOptions: Map<Any?, *>?): Boolean {
        val documents = directory(NSDocumentDirectory)
        val context = Context(File(directory(NSLibraryDirectory), "vexel").apply { mkdirs() })
        Assets.init(context)
        Fonts.init(context)
        IconLibrary.init(context)
        Library.init(context)
        installTextMetrics()
        // для проверки в симуляторе: template:<id> сразу открывает шаблон
        val start = launchArgs.firstOrNull { it.startsWith("template:") }?.let { fromTemplate(it.removePrefix("template:")) }
        launchArgs.firstOrNull { it.startsWith("panel:") }?.let { a ->
            startPanel = Panel.entries.firstOrNull { it.name.equals(a.removePrefix("panel:"), ignoreCase = true) } ?: Panel.NONE
        }
        startDemo = "demo" in launchArgs
        val window = UIWindow(frame = UIScreen.mainScreen.bounds)
        window.rootViewController = ComposeUIViewController { App(documents, ProjectStore(context), start) }
        window.makeKeyAndVisible()
        mainWindow = window
        return true
    }
}

@OptIn(ExperimentalNativeApi::class)
fun main(args: Array<String>) {
    launchArgs = args
    // причина падения остаётся в папке приложения: её можно прислать
    setUnhandledExceptionHook { e ->
        runCatching { File(directory(NSDocumentDirectory), "crash.txt").writeText(e.stackTraceToString()) }
    }
    memScoped {
        val all = arrayOf("Vexel") + args
        val argv = all.map { it.cstr.ptr }.toCValues()
        autoreleasepool {
            UIApplicationMain(all.size, argv, null, NSStringFromClass(AppDelegate))
        }
    }
}
