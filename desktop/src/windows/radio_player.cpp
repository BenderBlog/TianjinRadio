#include <windows.h>
#include <wincrypt.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Media.Core.h>
#include <winrt/Windows.Media.Playback.h>
#include <iostream>
#include <mutex>
#include <string>
#include <vector>

using namespace winrt;
using namespace Windows::Foundation;
using namespace Windows::Media::Core;
using namespace Windows::Media::Playback;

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

int main() {
    init_apartment(apartment_type::multi_threaded);
    MediaPlayer player;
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
            } else if (line == "quit") {
                break;
            }
        } catch (const hresult_error &) {
            emit("error");
        }
    }
    player.Close();
}
