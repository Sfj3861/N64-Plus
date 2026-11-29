#include <jni.h>
#include <dlfcn.h>
#include <cstdint>
#include <vector>
#include "libretro.h"

// bsnes libretro calls this once per completed frame. Its videoOut buffer is
// XRGB8888 and its pitch is expressed in bytes.
static JavaVM* g_vm = nullptr;
static jobject g_surface = nullptr;
static jmethodID g_submit = nullptr;

static void snes_video_refresh(const void* data, unsigned width,
                               unsigned height, size_t pitch) {
    if (!data || data == RETRO_HW_FRAME_BUFFER_VALID || !g_vm ||
        !g_surface || !g_submit || width == 0 || height == 0 ||
        pitch < width * sizeof(uint32_t)) return;

    JNIEnv* env = nullptr;
    bool attached = false;
    jint state = g_vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    if (state == JNI_EDETACHED) {
        if (g_vm->AttachCurrentThread(&env, nullptr) != JNI_OK) return;
        attached = true;
    } else if (state != JNI_OK) {
        return;
    }

    std::vector<jint> pixels(static_cast<size_t>(width) * height);
    const auto* bytes = static_cast<const uint8_t*>(data);
    for (unsigned y = 0; y < height; ++y) {
        const auto* row = reinterpret_cast<const uint32_t*>(bytes + y * pitch);
        for (unsigned x = 0; x < width; ++x)
            pixels[static_cast<size_t>(y) * width + x] = static_cast<jint>(row[x]);
    }

    jintArray frame = env->NewIntArray(static_cast<jsize>(pixels.size()));
    if (frame) {
        env->SetIntArrayRegion(frame, 0, static_cast<jsize>(pixels.size()), pixels.data());
        env->CallVoidMethod(g_surface, g_submit, frame,
                            static_cast<jint>(width), static_cast<jint>(height));
        env->DeleteLocalRef(frame);
    }
    if (env->ExceptionCheck()) env->ExceptionClear();
    if (attached) g_vm->DetachCurrentThread();
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    g_vm = vm;
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_org_safjran_n64plus_video_LibretroVideoBridge_attachCore(
        JNIEnv* env, jclass, jlong coreHandle, jobject surface) {
    if (!coreHandle || !surface) return JNI_FALSE;

    auto setVideoRefresh = reinterpret_cast<void (*)(retro_video_refresh_t)>(
        dlsym(reinterpret_cast<void*>(coreHandle), "retro_set_video_refresh"));
    if (!setVideoRefresh) return JNI_FALSE;

    jclass surfaceClass = env->GetObjectClass(surface);
    jmethodID submit = env->GetMethodID(surfaceClass, "submitXrgb8888", "([III)V");
    env->DeleteLocalRef(surfaceClass);
    if (!submit) return JNI_FALSE;

    if (g_surface) env->DeleteGlobalRef(g_surface);
    g_surface = env->NewGlobalRef(surface);
    g_submit = submit;
    setVideoRefresh(snes_video_refresh);
    return g_surface ? JNI_TRUE : JNI_FALSE;
}
