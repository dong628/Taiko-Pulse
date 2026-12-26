#include <aaudio/AAudio.h>
#include <android/log.h>
#include <jni.h>
#include <atomic>
#include <algorithm>
#include <vector>

// The UI publishes triggers. Only the audio callback touches active voices.
struct Mixer {
    AAudioStream *stream = nullptr;
    std::vector<short> samples[2];
    struct Voice { int sound=0, pos=-1; } voices[16];
    unsigned next=0;
    std::atomic<unsigned> read{0}, write{0};
    int queue[64]{};
    std::atomic<bool> failed{false};
    ~Mixer(){if(stream) AAudioStream_close(stream);}
};

static aaudio_data_callback_result_t mix(AAudioStream*, void* data, void* out, int32_t count){
    auto& m=*static_cast<Mixer*>(data);
    unsigned end=m.write.load(), start=m.read.load();
    while(start!=end) m.voices[m.next++%16]={m.queue[start++%64],0};
    m.read.store(start);
    auto dst=static_cast<short*>(out);
    for(int i=0;i<count;i++){
        int sum=0;
        for(auto& v:m.voices) if(v.pos>=0){
            const auto& pcm=m.samples[v.sound];
            sum+=pcm[v.pos++];
            if(v.pos==pcm.size())v.pos=-1;
        }
        dst[2*i]=dst[2*i+1]=std::max(-32768,std::min(32767,sum));
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}
#define JNI_NAME(x) Java_dev_taiko_app_Drums_##x
extern "C" JNIEXPORT jlong JNICALL JNI_NAME(open)(JNIEnv* env,jobject,jbyteArray a,jbyteArray b){
    auto m=new Mixer;
    int i=0;
    for(auto arr:{a,b}){
        auto& v=m->samples[i++];
        int bytes=env->GetArrayLength(arr)-44;
        if(bytes<=0 || bytes%2){delete m;return 0;}
        v.resize(bytes/2);
        env->GetByteArrayRegion(arr,44,bytes,reinterpret_cast<jbyte*>(v.data()));
    }
    AAudioStreamBuilder* builder=nullptr;
    if(AAudio_createStreamBuilder(&builder)!=AAUDIO_OK){delete m;return 0;}
    AAudioStreamBuilder_setPerformanceMode(builder,AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setUsage(builder,AAUDIO_USAGE_GAME);
    AAudioStreamBuilder_setSampleRate(builder,48000);
    AAudioStreamBuilder_setChannelCount(builder,2);
    AAudioStreamBuilder_setFormat(builder,AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setDataCallback(builder,mix,m);
    AAudioStreamBuilder_setErrorCallback(builder,[](AAudioStream*,void* p,aaudio_result_t){
        static_cast<Mixer*>(p)->failed.store(true);
    },m);
    auto result=AAudioStreamBuilder_openStream(builder,&m->stream);
    AAudioStreamBuilder_delete(builder);
    if(result!=AAUDIO_OK){delete m;return 0;}
    auto s=m->stream;
    int burst=AAudioStream_getFramesPerBurst(s);
    int buffer=AAudioStream_setBufferSizeInFrames(s,2*burst);
    if(AAudioStream_requestStart(s)!=AAUDIO_OK){delete m;return 0;}
    __android_log_print(ANDROID_LOG_INFO,"TaikoAudio","AAudio lowLatency=%d burst=%d buffer=%d",
        AAudioStream_getPerformanceMode(s)==AAUDIO_PERFORMANCE_MODE_LOW_LATENCY,burst,buffer);
    return reinterpret_cast<jlong>(m);
}
extern "C" JNIEXPORT jboolean JNICALL JNI_NAME(trigger)(JNIEnv*,jobject,jlong ptr,jint id){
    auto m=reinterpret_cast<Mixer*>(ptr);
    unsigned w=m->write.load();
    if(m->failed.load() || w-m->read.load()>=64)return false;
    m->queue[w%64]=id;
    m->write.store(w+1);
    return true;
}
extern "C" JNIEXPORT void JNICALL JNI_NAME(stop)(JNIEnv*,jobject,jlong ptr){
    auto m=reinterpret_cast<Mixer*>(ptr);
    AAudioStream_requestStop(m->stream);
    __android_log_print(ANDROID_LOG_INFO,"TaikoAudio","xruns=%d",AAudioStream_getXRunCount(m->stream));
    delete m;
}
