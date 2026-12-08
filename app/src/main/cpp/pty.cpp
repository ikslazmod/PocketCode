#include <jni.h>

#include <cerrno>
#include <cstdio>
#include <cstring>
#include <sys/ioctl.h>
#include <termios.h>
#include <unistd.h>

// Numer fd z java.io.FileDescriptor (pole "fd" jest dostępne przez JNI).
static int fdOf(JNIEnv* env, jobject fdObj) {
    jclass cls = env->GetObjectClass(fdObj);
    jfieldID field = env->GetFieldID(cls, "fd", "I");
    return env->GetIntField(fdObj, field);
}

static void throwIo(JNIEnv* env, const char* what) {
    jclass ex = env->FindClass("java/io/IOException");
    char buf[160];
    snprintf(buf, sizeof buf, "%s: %s", what, strerror(errno));
    env->ThrowNew(ex, buf);
}

// unlockpt: odblokowuje slave po otwarciu /dev/ptmx. Bez tego otwarcie
// /dev/pts/N kończy się EIO.
extern "C" JNIEXPORT void JNICALL
Java_com_pocketagent_terminal_PtyNative_nativeUnlock(JNIEnv* env, jobject, jobject fdObj) {
    int zero = 0;
    if (ioctl(fdOf(env, fdObj), TIOCSPTLCK, &zero) != 0) {
        throwIo(env, "TIOCSPTLCK");
    }
}

// Ustawia rozmiar okna pty (TIOCSWINSZ działa też na masterze).
extern "C" JNIEXPORT void JNICALL
Java_com_pocketagent_terminal_PtyNative_nativeSetWinsize(JNIEnv* env, jobject, jobject fdObj,
                                                        jint rows, jint columns) {
    struct winsize ws = {};
    ws.ws_row = static_cast<unsigned short>(rows);
    ws.ws_col = static_cast<unsigned short>(columns);
    if (ioctl(fdOf(env, fdObj), TIOCSWINSZ, &ws) != 0) {
        throwIo(env, "TIOCSWINSZ");
    }
}
