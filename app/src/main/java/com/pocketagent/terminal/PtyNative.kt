package com.pocketagent.terminal

/**
 * Mały most JNI do PTY. android.system.Os nie wystawia publicznego ioctl,
 * a refleksja po ukrytym Os.ioctlInt / polu FileDescriptor.fd jest blokowana
 * przez hidden API, więc deskryptor fd trzymamy jako Int i wszystkie operacje
 * (open+unlockpt, TIOCGPTN, TIOCSWINSZ, read/write/close) robimy natywnie.
 */
object PtyNative {
    init {
        System.loadLibrary("pty")
    }

    /** Otwiera /dev/ptmx i odblokowuje slave. Zwraca fd (int) albo -1 z IOException. */
    external fun openPty(): Int

    /** Numer pts przydzielonego do mastera (TIOCGPTN). */
    external fun ptsNumber(fd: Int): Int

    /** TIOCSWINSZ na masterze. */
    external fun setWinsize(fd: Int, rows: Int, columns: Int)

    external fun readFd(fd: Int, buffer: ByteArray): Int

    external fun writeFd(fd: Int, data: ByteArray)

    external fun closeFd(fd: Int)
}
