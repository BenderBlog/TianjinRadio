import AVFoundation
import Foundation

final class RadioPlayer {
    private let player = AVPlayer()
    private var itemObservation: NSKeyValueObservation?
    private var timeObservation: NSKeyValueObservation?
    private var failureObservation: NSObjectProtocol?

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

    private func emit(_ event: String) {
        print(event)
        fflush(stdout)
    }
}

let player = RadioPlayer()
DispatchQueue.global(qos: .userInitiated).async {
    while let line = readLine() {
        DispatchQueue.main.async {
            if line.hasPrefix("play ") { player.play(String(line.dropFirst(5))) }
            else if line == "pause" { player.pause() }
            else if line == "resume" { player.resume() }
            else if line == "quit" { exit(0) }
        }
    }
    DispatchQueue.main.async { exit(0) }
}
dispatchMain()
