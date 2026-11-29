#include <jni.h>
#include <dlfcn.h>
#include <android/log.h>
#include <atomic>
#include <thread>
#include <mutex>
#include <string>
#include <vector>
#include <cstdint>
#include <chrono>
#include <cmath>
#include <sstream>
#include "libretro.h"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR,"N64Plus",__VA_ARGS__)
namespace {
JavaVM* vm=nullptr; jobject surface=nullptr; jmethodID submit=nullptr; jmethodID audio_submit=nullptr; void* core=nullptr;
std::thread worker; std::atomic<bool> running{false}; std::mutex lock;
using set_env=void(*)(retro_environment_t); using set_video=void(*)(retro_video_refresh_t);
using set_audio=void(*)(retro_audio_sample_t); using set_batch=void(*)(retro_audio_sample_batch_t);
using set_poll=void(*)(retro_input_poll_t); using set_state=void(*)(retro_input_state_t);
using init_fn=void(*)(); using load_fn=bool(*)(const retro_game_info*); using run_fn=void(*)();
using void_fn=void(*)(); using version_fn=unsigned(*)();
set_env env_fn; set_video video_fn; set_audio audio_fn; set_batch batch_fn; set_poll poll_fn; set_state state_fn;
init_fn init_core; load_fn load_game; run_fn run_core; void_fn unload_game,deinit_core; version_fn api_version;
std::string data_dir; std::atomic<double> target_fps{60.0}; std::string last_error; bool core_initialized=false; bool game_loaded=false;
std::atomic<uint64_t> run_entered{0}, run_completed{0}, video_callbacks{0}, frames_delivered{0}, rejected_frames{0}, jni_errors{0};
std::atomic<unsigned> last_width{0}, last_height{0};
template<class T> bool get(T& p,const char* n){p=(T)dlsym(core,n);if(!p)LOGE("Missing symbol %s",n);return p!=nullptr;}
bool environment(unsigned cmd,void* data){
 switch(cmd){
 case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:return data&&*static_cast<retro_pixel_format*>(data)==RETRO_PIXEL_FORMAT_XRGB8888;
 case RETRO_ENVIRONMENT_GET_CAN_DUPE:if(data){*static_cast<bool*>(data)=true;return true;}return false;
 case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
  if(data){*static_cast<const char**>(data)=data_dir.c_str();return true;}return false;
 case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:if(data){*static_cast<bool*>(data)=false;return true;}return false;
 case RETRO_ENVIRONMENT_SET_MESSAGE:case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
 case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:case RETRO_ENVIRONMENT_SET_GEOMETRY:return true;
 case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
  if(data){double fps=static_cast<retro_system_av_info*>(data)->timing.fps;if(std::isfinite(fps)&&fps>=20.0&&fps<=240.0)target_fps.store(fps);return true;}return false;
 case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:return true;
 default:return false;
 }}
void send_audio(const int16_t* samples,size_t frames){if(!samples||!frames||!vm||!surface||!audio_submit||frames>8192)return;JNIEnv* e=nullptr;bool attached=false; jint s=vm->GetEnv((void**)&e,JNI_VERSION_1_6);if(s==JNI_EDETACHED){if(vm->AttachCurrentThread(&e,nullptr)!=JNI_OK)return;attached=true;}else if(s!=JNI_OK)return;jshortArray a=e->NewShortArray((jsize)(frames*2));if(a){e->SetShortArrayRegion(a,0,(jsize)(frames*2),(const jshort*)samples);if(!e->ExceptionCheck())e->CallVoidMethod(surface,audio_submit,a);if(e->ExceptionCheck())e->ExceptionClear();e->DeleteLocalRef(a);}if(attached)vm->DetachCurrentThread();}\nvoid audio(int16_t l,int16_t r){int16_t pair[2]={l,r};send_audio(pair,1);} size_t audio_batch(const int16_t* data,size_t n){send_audio(data,n);return n;}
void poll(){} int16_t input(unsigned,unsigned,unsigned,unsigned){return 0;}
void video(const void* data,unsigned w,unsigned h,size_t pitch){
 video_callbacks.fetch_add(1);
 if(!data||data==RETRO_HW_FRAME_BUFFER_VALID||!vm||!surface||!submit||!w||!h||w>4096||h>4096||pitch<(size_t)w*4||(uint64_t)w*h>16000000){rejected_frames.fetch_add(1);return;}
 JNIEnv* e=nullptr;bool attached=false; jint s=vm->GetEnv((void**)&e,JNI_VERSION_1_6);
 if(s==JNI_EDETACHED){if(vm->AttachCurrentThread(&e,nullptr)!=JNI_OK)return;attached=true;}else if(s!=JNI_OK)return;
 std::vector<jint> p((size_t)w*h);auto b=(const uint8_t*)data;
 for(unsigned y=0;y<h;y++){auto row=(const uint32_t*)(b+(size_t)y*pitch);for(unsigned x=0;x<w;x++)p[(size_t)y*w+x]=(jint)(0xFF000000u|(row[x]&0x00FFFFFFu));}
 jintArray a=e->NewIntArray((jsize)p.size());
 if(a){e->SetIntArrayRegion(a,0,(jsize)p.size(),p.data());if(!e->ExceptionCheck())e->CallVoidMethod(surface,submit,a,(jint)w,(jint)h);e->DeleteLocalRef(a);
  if(!e->ExceptionCheck()){frames_delivered.fetch_add(1);last_width.store(w);last_height.store(h);}else{jni_errors.fetch_add(1);LOGE("Exception while delivering SNES video frame");e->ExceptionClear();}
 }else{jni_errors.fetch_add(1);if(e->ExceptionCheck())e->ExceptionClear();}
 if(attached)vm->DetachCurrentThread();
}
void cleanup(JNIEnv* e){
 running=false;if(worker.joinable())worker.join();
 if(core){if(game_loaded&&unload_game)unload_game();game_loaded=false;if(core_initialized&&deinit_core)deinit_core();core_initialized=false;dlclose(core);core=nullptr;}
 if(surface&&e){e->DeleteGlobalRef(surface);surface=nullptr;}submit=nullptr;audio_submit=nullptr;
}
}
extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* v,void*){vm=v;return JNI_VERSION_1_6;}
extern "C" JNIEXPORT jboolean JNICALL
Java_org_safjran_n64plus_video_LibretroVideoBridge_startSnes(JNIEnv* e,jclass,jstring corePath,jstring romPath,jstring dir,jobject view){
 std::lock_guard<std::mutex> g(lock);cleanup(e);last_error.clear();target_fps.store(60.0);
 run_entered.store(0);run_completed.store(0);video_callbacks.store(0);frames_delivered.store(0);rejected_frames.store(0);jni_errors.store(0);last_width.store(0);last_height.store(0);
 if(!corePath||!romPath||!dir||!view){last_error="Missing core, ROM, data directory or video surface";return JNI_FALSE;}
 const char* c=e->GetStringUTFChars(corePath,nullptr);core=dlopen(c,RTLD_NOW|RTLD_LOCAL);e->ReleaseStringUTFChars(corePath,c);
 if(!core){const char* err=dlerror();last_error=err?err:"dlopen failed";LOGE("dlopen failed: %s",last_error.c_str());return JNI_FALSE;}
 bool ok=get(api_version,"retro_api_version")&&get(env_fn,"retro_set_environment")&&get(video_fn,"retro_set_video_refresh")&&get(audio_fn,"retro_set_audio_sample")&&get(batch_fn,"retro_set_audio_sample_batch")&&get(poll_fn,"retro_set_input_poll")&&get(state_fn,"retro_set_input_state")&&get(init_core,"retro_init")&&get(load_game,"retro_load_game")&&get(run_core,"retro_run")&&get(unload_game,"retro_unload_game")&&get(deinit_core,"retro_deinit");
 if(!ok){last_error="The selected core is missing required Libretro functions";cleanup(e);return JNI_FALSE;}if(api_version()!=RETRO_API_VERSION){last_error="Unsupported Libretro API version";cleanup(e);return JNI_FALSE;}
 jclass cls=e->GetObjectClass(view);submit=e->GetMethodID(cls,"submitXrgb8888","([III)V");audio_submit=e->GetMethodID(cls,"submitAudioSamples","([S)V");e->DeleteLocalRef(cls);
 if(!submit||!audio_submit){last_error="EmulatorVideoSurface video/audio callbacks were not found";cleanup(e);return JNI_FALSE;}surface=e->NewGlobalRef(view);
 const char* d=e->GetStringUTFChars(dir,nullptr);data_dir=d;e->ReleaseStringUTFChars(dir,d);
 env_fn(environment);video_fn(video);audio_fn(audio);batch_fn(audio_batch);poll_fn(poll);state_fn(input);init_core();core_initialized=true;
 const char* r=e->GetStringUTFChars(romPath,nullptr);retro_game_info game{};game.path=r;bool loaded=load_game(&game);e->ReleaseStringUTFChars(romPath,r);
 if(!loaded){last_error="The SNES core rejected the ROM (check its format and required BIOS files)";cleanup(e);return JNI_FALSE;}
 game_loaded=true;
 running=true;worker=std::thread([]{using clock=std::chrono::steady_clock;auto next=clock::now();while(running.load()){run_entered.fetch_add(1);run_core();run_completed.fetch_add(1);double fps=target_fps.load();auto frame=std::chrono::duration_cast<clock::duration>(std::chrono::duration<double>(1.0/fps));next+=frame;auto now=clock::now();if(next>now)std::this_thread::sleep_until(next);else next=now;}});return JNI_TRUE;
}
extern "C" JNIEXPORT void JNICALL
Java_org_safjran_n64plus_video_LibretroVideoBridge_stopSnes(JNIEnv* e,jclass){std::lock_guard<std::mutex> g(lock);cleanup(e);}
extern "C" JNIEXPORT jstring JNICALL Java_org_safjran_n64plus_video_LibretroVideoBridge_lastError(JNIEnv* e,jclass){return e->NewStringUTF(last_error.c_str());}
extern "C" JNIEXPORT jstring JNICALL Java_org_safjran_n64plus_video_LibretroVideoBridge_getStats(JNIEnv* e,jclass){
 std::ostringstream out;out<<"run_entered="<<run_entered.load()<<";run_completed="<<run_completed.load()<<";video_callbacks="<<video_callbacks.load()<<";frames_delivered="<<frames_delivered.load()<<";rejected_frames="<<rejected_frames.load()<<";jni_errors="<<jni_errors.load()<<";size="<<last_width.load()<<"x"<<last_height.load();
 return e->NewStringUTF(out.str().c_str());
}
