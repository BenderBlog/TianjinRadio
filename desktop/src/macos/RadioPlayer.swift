import AVFoundation
import Foundation
import MediaToolbox

private let outputLock = NSLock()

private func emitLine(_ text: String) {
    outputLock.lock()
    print(text)
    fflush(stdout)
    outputLock.unlock()
}

final class SpeechTapContext {
    let id: String
    let queue = DispatchQueue(label: "radio.speech.output")
    let pending = DispatchSemaphore(value: 2)

    init(_ id: String) { self.id = id }

    func send(_ data: Data) {
        guard pending.wait(timeout: .now()) == .success else { return }
        queue.async {
            emitLine("pcm \(self.id) \(data.base64EncodedString())")
            self.pending.signal()
        }
    }
}

final class RadioPlayer {
    private let player = AVPlayer()
    private var itemObservation: NSKeyValueObservation?
    private var timeObservation: NSKeyValueObservation?
    private var failureObservation: NSObjectProtocol?
    private var speechId: String?

    init() {
        timeObservation = player.observe(\.timeControlStatus, options: [.new]) { player, _ in
            switch player.timeControlStatus {
            case .playing: self.emit("playing")
            case .waitingToPlayAtSpecifiedRate: self.emit("buffering")
            case .paused: self.emit("paused")
            @unknown default: break
            }
        }
    }

    func play(_ value: String) {
        guard let data = Data(base64Encoded: value),
              let text = String(data: data, encoding: .utf8),
              let url = URL(string: text) else {
            emit("error")
            return
        }
        if let failureObservation { NotificationCenter.default.removeObserver(failureObservation) }
        let item = AVPlayerItem(url: url)
        configureSpeech(item)
        itemObservation = item.observe(\.status, options: [.new]) { item, _ in
            if item.status == .failed { self.emit("error") }
        }
        failureObservation = NotificationCenter.default.addObserver(
            forName: AVPlayerItem.failedToPlayToEndTimeNotification, object: item, queue: .main
        ) { _ in self.emit("error") }
        player.replaceCurrentItem(with: item)
        player.play()
    }

    func pause() { player.pause() }
    func resume() { player.play() }

    func setSpeech(_ id: String?) {
        speechId = id
        if let item = player.currentItem { configureSpeech(item) }
    }

    private func configureSpeech(_ item: AVPlayerItem) {
        guard let speechId else { item.audioMix = nil; return }
        guard #available(macOS 27.0, *) else { emit("speech_error"); return }
        let context = Unmanaged.passRetained(SpeechTapContext(speechId))
        var callbacks = MTAudioProcessingTapCallbacks(
            version: kMTAudioProcessingTapCallbacksVersion_0,
            clientInfo: context.toOpaque(),
            init: { _, clientInfo, storage in storage.pointee = clientInfo },
            finalize: { tap in
                Unmanaged<SpeechTapContext>.fromOpaque(MTAudioProcessingTapGetStorage(tap)).release()
            },
            prepare: { _, _, _ in },
            unprepare: { _ in },
            process: { tap, frames, flags, buffers, framesOut, flagsOut in
                let status = MTAudioProcessingTapGetSourceAudio(tap, frames, buffers, flagsOut, nil, framesOut)
                guard status == noErr, framesOut.pointee > 0 else { return }
                let buffer = buffers.pointee.mBuffers
                guard let bytes = buffer.mData else { return }
                let size = min(Int(buffer.mDataByteSize), Int(framesOut.pointee) * MemoryLayout<Float>.size)
                let context = Unmanaged<SpeechTapContext>.fromOpaque(MTAudioProcessingTapGetStorage(tap)).takeUnretainedValue()
                context.send(Data(bytes: bytes, count: size))
            }
        )
        var format = AudioStreamBasicDescription(
            mSampleRate: 16000, mFormatID: kAudioFormatLinearPCM,
            mFormatFlags: kAudioFormatFlagIsFloat | kAudioFormatFlagIsPacked,
            mBytesPerPacket: 4, mFramesPerPacket: 1, mBytesPerFrame: 4,
            mChannelsPerFrame: 1, mBitsPerChannel: 32, mReserved: 0
        )
        var description: CMAudioFormatDescription?
        guard CMAudioFormatDescriptionCreate(allocator: kCFAllocatorDefault, asbd: &format,
            layoutSize: 0, layout: nil, magicCookieSize: 0, magicCookie: nil,
            extensions: nil, formatDescriptionOut: &description) == noErr else {
            context.release(); emit("speech_error"); return
        }
        var tap: MTAudioProcessingTap?
        guard MTAudioProcessingTapCreateWithPreferredFormat(kCFAllocatorDefault, &callbacks,
            kMTAudioProcessingTapCreationFlag_PreEffects, description, &tap) == noErr, let tap else {
            context.release(); emit("speech_error"); return
        }
        let parameters = AVMutableAudioMixInputParameters()
        parameters.trackID = AVAudioMixInputParametersTrackID.mixID.rawValue
        parameters.audioTapProcessor = tap
        let mix = AVMutableAudioMix()
        mix.inputParameters = [parameters]
        item.audioMix = mix
    }

    private func emit(_ event: String) {
        emitLine(event)
    }
}

let player = RadioPlayer()
DispatchQueue.global(qos: .userInitiated).async {
    while let line = readLine() {
        DispatchQueue.main.async {
            if line.hasPrefix("play ") { player.play(String(line.dropFirst(5))) }
            else if line == "pause" { player.pause() }
            else if line == "resume" { player.resume() }
            else if line.hasPrefix("speech ") { player.setSpeech(String(line.dropFirst(7))) }
            else if line == "speech-off" { player.setSpeech(nil) }
            else if line == "quit" { exit(0) }
        }
    }
    DispatchQueue.main.async { exit(0) }
}
dispatchMain()
