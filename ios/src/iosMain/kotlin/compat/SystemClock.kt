package android.os

import platform.Foundation.NSProcessInfo

object SystemClock {
    fun uptimeMillis(): Long = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()
}
