#include <jni.h>
#include <mutex>
#include <vector>
#include <cstdint>
#include <algorithm>
namespace { std::mutex m; std::vector<uint8_t> rgba; int fw=0,fh=0; }
extern "C" JNIEXPORT jboolean JNICALL Java_com_sfj_n64plus_NativeVideoBridge_nativeSubmitFrame(JNIEnv* env,jclass,jint w,jint h,jbyteArray data){
 if(w<=0||h<=0||w>4096||h>4096||!data) return JNI_FALSE;
 const uint64_t expected=(uint64_t)w*h*4; if(expected>67108864||env->GetArrayLength(data)!=(jsize)expected)return JNI_FALSE;
 std::vector<uint8_t> copy((size_t)expected); env->GetByteArrayRegion(data,0,(jsize)expected,reinterpret_cast<jbyte*>(copy.data()));
 if(env->ExceptionCheck())return JNI_FALSE; std::lock_guard<std::mutex> lock(m); rgba.swap(copy); fw=w;fh=h;return JNI_TRUE;
}
extern "C" JNIEXPORT jint JNICALL Java_com_sfj_n64plus_NativeVideoBridge_nativeFrameWidth(JNIEnv*,jclass){std::lock_guard<std::mutex>l(m);return fw;}
extern "C" JNIEXPORT jint JNICALL Java_com_sfj_n64plus_NativeVideoBridge_nativeFrameHeight(JNIEnv*,jclass){std::lock_guard<std::mutex>l(m);return fh;}
extern "C" JNIEXPORT jbyteArray JNICALL Java_com_sfj_n64plus_NativeVideoBridge_nativeCopyFrame(JNIEnv* env,jclass){
 std::lock_guard<std::mutex>l(m);if(rgba.empty())return nullptr;jbyteArray a=env->NewByteArray((jsize)rgba.size());if(a)env->SetByteArrayRegion(a,0,(jsize)rgba.size(),reinterpret_cast<const jbyte*>(rgba.data()));return a;
}
