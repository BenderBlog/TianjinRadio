#include <windows.h>
#include <wincrypt.h>
#include <audioclient.h>
#include <audioclientactivationparams.h>
#include <mmdeviceapi.h>
#include <wrl.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Media.Core.h>
#include <winrt/Windows.Media.Playback.h>
#include <iostream>
#include <mutex>
#include <string>
#include <vector>
#include <thread>

using namespace winrt;
using namespace Windows::Foundation;
using namespace Windows::Media::Core;
using namespace Windows::Media::Playback;
using Microsoft::WRL::ComPtr;
using Microsoft::WRL::FtmBase;
using Microsoft::WRL::Make;
using Microsoft::WRL::RuntimeClass;
using Microsoft::WRL::RuntimeClassFlags;
using Microsoft::WRL::ClassicCom;

std::mutex outputMutex;

void emit(const char *event) {
    std::lock_guard<std::mutex> lock(outputMutex);
    std::cout << event << std::endl;
}

std::string decode(const std::string &value) {
    DWORD size = 0;
    if (!CryptStringToBinaryA(value.c_str(), 0, CRYPT_STRING_BASE64, nullptr, &size, nullptr, nullptr)) return {};
    std::vector<BYTE> bytes(size);
    if (!CryptStringToBinaryA(value.c_str(), 0, CRYPT_STRING_BASE64, bytes.data(), &size, nullptr, nullptr)) return {};
    return std::string(bytes.begin(), bytes.begin() + size);
}

class AudioActivation : public RuntimeClass<RuntimeClassFlags<ClassicCom>, FtmBase, IActivateAudioInterfaceCompletionHandler> {
public:
    HANDLE ready = CreateEventW(nullptr, TRUE, FALSE, nullptr);
    HRESULT result = E_FAIL;
    ComPtr<IAudioClient> client;

    ~AudioActivation() { if (ready) CloseHandle(ready); }

    IFACEMETHODIMP ActivateCompleted(IActivateAudioInterfaceAsyncOperation *operation) override {
        HRESULT status = E_FAIL;
        ComPtr<IUnknown> object;
        result = operation->GetActivateResult(&status, &object);
        if (SUCCEEDED(result)) result = status;
        if (SUCCEEDED(result)) result = object.As(&client);
        SetEvent(ready);
        return S_OK;
    }
};

class SpeechCapture {
    HANDLE stopEvent = CreateEventW(nullptr, TRUE, FALSE, nullptr);
    std::thread worker;

    void capture(const std::string &id) {
        init_apartment(apartment_type::multi_threaded);
        auto activation = Make<AudioActivation>();
        if (!activation || !activation->ready) { emit("speech_error"); return; }
        AUDIOCLIENT_ACTIVATION_PARAMS params{};
        params.ActivationType = AUDIOCLIENT_ACTIVATION_TYPE_PROCESS_LOOPBACK;
        params.ProcessLoopbackParams.ProcessLoopbackMode = PROCESS_LOOPBACK_MODE_INCLUDE_TARGET_PROCESS_TREE;
        params.ProcessLoopbackParams.TargetProcessId = GetCurrentProcessId();
        PROPVARIANT property{};
        property.vt = VT_BLOB;
        property.blob.cbSize = sizeof(params);
        property.blob.pBlobData = reinterpret_cast<BYTE *>(&params);
        ComPtr<IActivateAudioInterfaceAsyncOperation> operation;
        HRESULT result = ActivateAudioInterfaceAsync(VIRTUAL_AUDIO_DEVICE_PROCESS_LOOPBACK,
            __uuidof(IAudioClient), &property, activation.Get(), &operation);
        HANDLE events[] = { stopEvent, activation->ready };
        if (FAILED(result) || WaitForMultipleObjects(2, events, FALSE, 10000) != WAIT_OBJECT_0 + 1 ||
            FAILED(activation->result)) {
            if (WaitForSingleObject(stopEvent, 0) != WAIT_OBJECT_0) emit("speech_error");
            return;
        }
        WAVEFORMATEX format{};
        format.wFormatTag = WAVE_FORMAT_PCM;
        format.nChannels = 1;
        format.nSamplesPerSec = 16000;
        format.wBitsPerSample = 16;
        format.nBlockAlign = 2;
        format.nAvgBytesPerSec = format.nSamplesPerSec * format.nBlockAlign;
        auto client = activation->client;
        result = client->Initialize(AUDCLNT_SHAREMODE_SHARED,
            AUDCLNT_STREAMFLAGS_LOOPBACK | AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM,
            0, 0, &format, nullptr);
        ComPtr<IAudioCaptureClient> captureClient;
        if (SUCCEEDED(result)) result = client->GetService(IID_PPV_ARGS(&captureClient));
        if (SUCCEEDED(result)) result = client->Start();
        if (FAILED(result)) { emit("speech_error"); return; }
        while (WaitForSingleObject(stopEvent, 50) == WAIT_TIMEOUT) {
            UINT32 packet = 0;
            if (FAILED(captureClient->GetNextPacketSize(&packet))) break;
            while (packet > 0) {
                BYTE *data = nullptr;
                UINT32 frames = 0;
                DWORD flags = 0;
                if (FAILED(captureClient->GetBuffer(&data, &frames, &flags, nullptr, nullptr))) break;
                std::vector<float> samples(frames, 0.0f);
                if (!(flags & AUDCLNT_BUFFERFLAGS_SILENT)) {
                    auto input = reinterpret_cast<const short *>(data);
                    for (UINT32 i = 0; i < frames; ++i) samples[i] = input[i] / 32768.0f;
                }
                captureClient->ReleaseBuffer(frames);
                DWORD size = 0;
                CryptBinaryToStringA(reinterpret_cast<const BYTE *>(samples.data()),
                    static_cast<DWORD>(samples.size() * sizeof(float)), CRYPT_STRING_BASE64 | CRYPT_STRING_NOCRLF, nullptr, &size);
                std::string encoded(size, '\0');
                if (CryptBinaryToStringA(reinterpret_cast<const BYTE *>(samples.data()),
                    static_cast<DWORD>(samples.size() * sizeof(float)), CRYPT_STRING_BASE64 | CRYPT_STRING_NOCRLF, encoded.data(), &size)) {
                    encoded.resize(size);
                    if (!encoded.empty() && encoded.back() == '\0') encoded.pop_back();
                    emit(("pcm " + id + " " + encoded).c_str());
                }
                if (FAILED(captureClient->GetNextPacketSize(&packet))) break;
            }
        }
        client->Stop();
    }

public:
    ~SpeechCapture() { stop(); if (stopEvent) CloseHandle(stopEvent); }
    void start(const std::string &id) {
        stop();
        ResetEvent(stopEvent);
        worker = std::thread([this, id] {
            try { capture(id); } catch (...) { emit("speech_error"); }
        });
    }
    void stop() {
        SetEvent(stopEvent);
        if (worker.joinable()) worker.join();
    }
};

int main() {
    init_apartment(apartment_type::multi_threaded);
    MediaPlayer player;
    SpeechCapture speech;
    player.MediaFailed([](auto const &, auto const &) { emit("error"); });
    player.PlaybackSession().PlaybackStateChanged([](auto const &session, auto const &) {
        switch (session.PlaybackState()) {
            case MediaPlaybackState::Playing: emit("playing"); break;
            case MediaPlaybackState::Buffering:
            case MediaPlaybackState::Opening: emit("buffering"); break;
            case MediaPlaybackState::Paused: emit("paused"); break;
            default: break;
        }
    });
    std::string line;
    while (std::getline(std::cin, line)) {
        try {
            if (line.rfind("play ", 0) == 0) {
                auto url = decode(line.substr(5));
                if (url.empty()) { emit("error"); continue; }
                player.Source(MediaSource::CreateFromUri(Uri(to_hstring(url))));
                player.Play();
            } else if (line == "pause") {
                player.Pause();
            } else if (line == "resume") {
                player.Play();
            } else if (line.rfind("speech ", 0) == 0) {
                speech.start(line.substr(7));
            } else if (line == "speech-off") {
                speech.stop();
            } else if (line == "quit") {
                break;
            }
        } catch (const hresult_error &) {
            emit("error");
        }
    }
    player.Close();
}
