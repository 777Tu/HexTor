#include <jni.h>
#include <android/log.h>

#include "onion_crypto.h"
#include "socks5_relay.h"

#include <memory>
#include <string>
#include <vector>

namespace {
constexpr const char* LOG_TAG = "DeepOnionNative";
std::unique_ptr<deeponion::Socks5Relay> g_relay;

deeponion::Socks5Relay& relay_instance() {
    if (!g_relay) {
        g_relay = std::make_unique<deeponion::Socks5Relay>();
    }
    return *g_relay;
}

std::string jstring_to_std(JNIEnv* env, jstring jstr) {
    if (!jstr) return "";
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return "";
    std::string out(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return out;
}
} // namespace

extern "C" {

JNIEXPORT jint JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeStartRelay(
    JNIEnv* env,
    jobject /* thiz */,
    jint preferred_port,
    jstring socks_host,
    jint socks_port,
    jboolean use_tor_socks
) {
    std::string host = jstring_to_std(env, socks_host);
    int bound = relay_instance().start(
        static_cast<int>(preferred_port),
        host.empty() ? "127.0.0.1" : host,
        static_cast<int>(socks_port),
        use_tor_socks == JNI_TRUE
    );
    __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "C++ relay started on port %d", bound);
    return static_cast<jint>(bound);
}

JNIEXPORT void JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeStopRelay(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    if (g_relay) {
        g_relay->stop();
        __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "C++ relay stopped");
    }
}

JNIEXPORT void JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeUpdateUpstream(
    JNIEnv* env,
    jobject /* thiz */,
    jstring socks_host,
    jint socks_port,
    jboolean use_tor_socks
) {
    std::string host = jstring_to_std(env, socks_host);
    relay_instance().update_upstream(
        host.empty() ? "127.0.0.1" : host,
        static_cast<int>(socks_port),
        use_tor_socks == JNI_TRUE
    );
}

JNIEXPORT jboolean JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeIsRelayRunning(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    return (g_relay && g_relay->is_running()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeGetTelemetryJson(
    JNIEnv* env,
    jobject /* thiz */
) {
    std::string json = relay_instance().telemetry_json();
    return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeRotateIdentity(
    JNIEnv* env,
    jobject /* thiz */
) {
    auto cid = relay_instance().rotate_identity();
    std::string summary =
        "Circuit #" + std::to_string(cid.circuit_id) +
        " | Epoch " + std::to_string(cid.rotation_epoch) +
        " | Guard " + cid.guard_fingerprint.substr(0, 8) +
        " -> Middle " + cid.middle_fingerprint.substr(0, 8) +
        " -> Exit " + cid.exit_fingerprint.substr(0, 8);
    return env->NewStringUTF(summary.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeValidateOnionAddress(
    JNIEnv* env,
    jobject /* thiz */,
    jstring host
) {
    std::string h = jstring_to_std(env, host);
    return deeponion::validate_onion_v3(h) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_example_nativebridge_OnionNativeEngine_nativeTestOnionCellRoundtrip(
    JNIEnv* env,
    jobject /* thiz */,
    jbyteArray payload
) {
    jsize len = env->GetArrayLength(payload);
    std::vector<uint8_t> raw(static_cast<size_t>(len));
    env->GetByteArrayRegion(payload, 0, len, reinterpret_cast<jbyte*>(raw.data()));

    auto cid = deeponion::create_fresh_circuit(99);
    auto wrapped = deeponion::wrap_onion_cell(cid.circuit_id, 0x03 /* RELAY */, raw, cid);
    auto peeled = deeponion::peel_onion_cell(wrapped, cid);

    jbyteArray result = env->NewByteArray(static_cast<jsize>(peeled.size()));
    if (!peeled.empty()) {
        env->SetByteArrayRegion(result, 0, static_cast<jsize>(peeled.size()), reinterpret_cast<const jbyte*>(peeled.data()));
    }
    return result;
}

} // extern "C"
