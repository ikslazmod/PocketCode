#include <jni.h>

#include <cerrno>
#include <cstdio>
#include <cstring>
#include <vector>
#include <fcntl.h>
#include <sys/ioctl.h>
#include <termios.h>
#include <unistd.h>

static void throwIo(JNIEnv* env, const char* what) {
    jclass ex = env->FindClass("java/io/IOException");
    char buf[160];
    snprintf(buf, sizeof buf, "%s: %s", what, strerror(errno));
    env->ThrowNew(ex, buf);
}

// Otwiera /dev/ptmx i od razu odblokowuje slave (unlockpt / TIOCSPTLCK).
// Bez unlockpt każde otwarcie /dev/pts/N kończy się EIO. Zwraca fd jako int —
// po stronie Kotlin deskryptor trzymamy jako Int, bo java.io.FileDescriptor
// nie wystawia swojego numeru fd (a refleksja po polu "fd" pada na nowszych
// Androidach przez hidden API).
extern "C" JNIEXPORT jint JNICALL
Java_com_pocketagent_terminal_PtyNative_openPty(JNIEnv* env, jobject) {
    int fd = open("/dev/ptmx", O_RDWR | O_NOCTTY);
    if (fd < 0) {
        throwIo(env, "open /dev/ptmx");
        return -1;
    }
    int zero = 0;
    if (ioctl(fd, TIOCSPTLCK, &zero) != 0) {
        int saved = errno;
        close(fd);
        errno = saved;
        throwIo(env, "TIOCSPTLCK");
        return -1;
    }
    return fd;
}

// Numer przydzielonego pts (TIOCGPTN na masterze) — ścieżka slave to
// /dev/pts/<n>. Na tym jądrze readlink /proc/self/fd/<master> zwraca
// /dev/ptmx, więc bez tego nie da się poznać nazwy slave.
extern "C" JNIEXPORT jint JNICALL
Java_com_pocketagent_terminal_PtyNative_ptsNumber(JNIEnv* env, jobject, jint fd) {
    int number = -1;
    if (ioctl(fd, TIOCGPTN, &number) != 0) {
        throwIo(env, "TIOCGPTN");
        return -1;
    }
    return number;
}

// Ustawia rozmiar okna pty (TIOCSWINSZ działa też na masterze).
extern "C" JNIEXPORT void JNICALL
Java_com_pocketagent_terminal_PtyNative_setWinsize(JNIEnv* env, jobject, jint fd,
                                                   jint rows, jint columns) {
    struct winsize ws = {};
    ws.ws_row = static_cast<unsigned short>(rows);
    ws.ws_col = static_cast<unsigned short>(columns);
    if (ioctl(fd, TIOCSWINSZ, &ws) != 0) {
        throwIo(env, "TIOCSWINSZ");
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_pocketagent_terminal_PtyNative_readFd(JNIEnv* env, jobject, jint fd, jbyteArray buffer) {
    jsize len = env->GetArrayLength(buffer);
    std::vector<jbyte> tmp(static_cast<size_t>(len));
    ssize_t n = read(fd, tmp.data(), tmp.size());
    if (n < 0) {
        throwIo(env, "read");
        return -1;
    }
    if (n > 0) {
        env->SetByteArrayRegion(buffer, 0, static_cast<jsize>(n), tmp.data());
    }
    return static_cast<jint>(n);
}

extern "C" JNIEXPORT void JNICALL
Java_com_pocketagent_terminal_PtyNative_writeFd(JNIEnv* env, jobject, jint fd, jbyteArray data) {
    jsize len = env->GetArrayLength(data);
    std::vector<jbyte> tmp(static_cast<size_t>(len));
    env->GetByteArrayRegion(data, 0, len, tmp.data());
    size_t off = 0;
    while (off < tmp.size()) {
        ssize_t n = write(fd, tmp.data() + off, tmp.size() - off);
        if (n < 0) {
            throwIo(env, "write");
            return;
        }
        off += static_cast<size_t>(n);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_pocketagent_terminal_PtyNative_closeFd(JNIEnv*, jobject, jint fd) {
    close(fd);
}
