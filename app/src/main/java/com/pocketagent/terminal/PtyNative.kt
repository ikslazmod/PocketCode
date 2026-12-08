package com.pocketagent.terminal

import java.io.FileDescriptor

/**
 * Mały most JNI do ioctl na deskryptorze pty: unlockpt (TIOCSPTLCK) po
 * otwarciu /dev/ptmx oraz rozmiar okna (TIOCSWINSZ). android.system.Os nie
 * wystawia publicznego ioctl, a refleksja po ukrytym Os.ioctlInt jest
 * blokowana przez hidden API.
 */
object PtyNative {
    init {
        System.loadLibrary("pty")
    }

    external fun unlock(fd: FileDescriptor)

    external fun setWinsize(fd: FileDescriptor, rows: Int, columns: Int)
}
