import AVFoundation
import ImageIO
import UIKit
import Vision

struct CardScanPhoto {
    let image: CGImage
    let corners: [CGPoint]

    var size: CGSize { CGSize(width: image.width, height: image.height) }
}

final class CardScanCamera: NSObject, ObservableObject, AVCaptureVideoDataOutputSampleBufferDelegate,
    AVCapturePhotoCaptureDelegate {
    let holdDuration: TimeInterval
    private let frameInterval: TimeInterval

    @Published private(set) var photo: CardScanPhoto?
    @Published private(set) var holdStartedAt: TimeInterval?
    @Published private(set) var isReady = false
    @Published private(set) var isCapturing = false
    @Published private(set) var isTorchOn = false
    @Published private var hasTorch = false
    @Published private var isChangingTorch = false
    @Published var error: String?

    var canCapture: Bool { isReady && !isCapturing && !isChangingTorch }
    var canToggleTorch: Bool { hasTorch && canCapture }

    let session = AVCaptureSession()
    private let video = AVCaptureVideoDataOutput()
    private let stills = AVCapturePhotoOutput()
    private let queue = DispatchQueue(label: "hx.cards.scanner", qos: .userInitiated)

    // Session configuration and frame analysis run on the camera queue.
    private var viewport = CGSize.zero
    private var orientation: UIInterfaceOrientation = .portrait
    private var configured = false
    private var cameraDevice: AVCaptureDevice?
    private var lastFrame: TimeInterval = 0
    private var activeRun: Int?
    private var frameGeometryVersion = 0
    private var pending: (id: Int64, run: Int, viewport: CGSize, corners: [CGPoint]?)?

    // UI state and the stability timer are updated on the main queue.
    private var wantsCamera = false
    private var requestingAccess = false
    private var run = 0
    private var geometryVersion = 0
    private var anchor: [CGPoint]?
    private var lastDetection: TimeInterval = 0

    init(speedUpScanning: Bool) {
        holdDuration = speedUpScanning ? 0.2 : 0.5
        // Allow two frame checks within the shorter hold.
        frameInterval = speedUpScanning ? 0.1 : 0.12
        super.init()
    }

    func start() {
        guard photo == nil, !wantsCamera else { return }
        wantsCamera = true

        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized:
            startSession()
        case .notDetermined:
            guard !requestingAccess else { return }
            requestingAccess = true
            AVCaptureDevice.requestAccess(for: .video) { [weak self] allowed in
                DispatchQueue.main.async {
                    guard let self else { return }
                    self.requestingAccess = false
                    guard self.wantsCamera else { return }
                    if allowed {
                        self.startSession()
                    } else {
                        self.error = "Allow camera access in Settings to scan a card."
                    }
                }
            }
        default:
            error = "Allow camera access in Settings to scan a card."
        }
    }

    func stop() {
        wantsCamera = false
        run += 1
        isReady = false
        isCapturing = false
        isTorchOn = false
        isChangingTorch = false
        resetDetection()
        queue.async { [self] in
            activeRun = nil
            pending = nil
            if cameraDevice?.torchMode == .on { try? setTorch(false) }
            if session.isRunning { session.stopRunning() }
        }
    }

    func retake() {
        photo = nil
        start()
    }

    func setViewport(_ size: CGSize, orientation: UIInterfaceOrientation) {
        geometryVersion += 1
        let version = geometryVersion
        resetDetection()
        queue.async { [self] in
            viewport = size
            self.orientation = orientation
            frameGeometryVersion = version
            applyOrientation()
        }
    }

    func toggleTorch() {
        guard canToggleTorch else { return }
        let enabled = !isTorchOn
        let currentRun = run
        isChangingTorch = true
        resetDetection()

        queue.async { [self] in
            guard activeRun == currentRun, session.isRunning else {
                finishTorchChange(enabled, succeeded: false, in: currentRun)
                return
            }
            do {
                try setTorch(enabled)
                finishTorchChange(enabled, succeeded: true, in: currentRun)
            } catch {
                finishTorchChange(enabled, succeeded: false, in: currentRun)
            }
        }
    }

    func capture() {
        guard canCapture else { return }
        isCapturing = true
        let previousCorners = anchor
        let currentRun = run
        resetDetection()
        queue.async { [self] in
            guard activeRun == currentRun, session.isRunning, viewport.width > 0, viewport.height > 0 else {
                captureFailed(in: currentRun)
                return
            }
            let settings = AVCapturePhotoSettings()
            pending = (settings.uniqueID, currentRun, viewport, previousCorners)
            stills.capturePhoto(with: settings, delegate: self)
        }
    }

    private func startSession() {
        let currentRun = run
        queue.async { [self] in
            do {
                if !configured {
                    try configureSession()
                }
                activeRun = currentRun
                lastFrame = 0
                if !session.isRunning { session.startRunning() }
                let ready = session.isRunning
                let hasTorch = cameraDevice?.hasTorch == true
                DispatchQueue.main.async {
                    guard self.wantsCamera, self.run == currentRun else { return }
                    self.hasTorch = hasTorch
                    self.isReady = ready
                    if !ready { self.error = "The rear camera is unavailable." }
                }
            } catch {
                DispatchQueue.main.async {
                    guard self.wantsCamera, self.run == currentRun else { return }
                    self.error = "The rear camera is unavailable."
                }
            }
        }
    }

    private func configureSession() throws {
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back)
        else { throw CameraError.unavailable }

        let input = try AVCaptureDeviceInput(device: device)
        session.beginConfiguration()
        defer { session.commitConfiguration() }
        session.sessionPreset = .photo
        guard session.canAddInput(input) else { throw CameraError.unavailable }
        session.addInput(input)
        guard session.canAddOutput(video), session.canAddOutput(stills) else {
            session.removeInput(input)
            throw CameraError.unavailable
        }
        video.alwaysDiscardsLateVideoFrames = true
        video.setSampleBufferDelegate(self, queue: queue)
        session.addOutput(video)
        session.addOutput(stills)
        applyOrientation()
        cameraDevice = device
        configured = true
    }

    private func setTorch(_ enabled: Bool) throws {
        let mode: AVCaptureDevice.TorchMode = enabled ? .on : .off
        guard let cameraDevice, cameraDevice.isTorchModeSupported(mode),
            !enabled || cameraDevice.isTorchAvailable else { throw CameraError.torchUnavailable }
        try cameraDevice.lockForConfiguration()
        defer { cameraDevice.unlockForConfiguration() }
        cameraDevice.torchMode = mode
    }

    private func finishTorchChange(_ enabled: Bool, succeeded: Bool, in currentRun: Int) {
        DispatchQueue.main.async {
            guard self.wantsCamera, self.run == currentRun else { return }
            self.isChangingTorch = false
            if succeeded {
                self.isTorchOn = enabled
            } else {
                self.error = "Couldn’t change the flashlight. Try again."
            }
        }
    }

    private func applyOrientation() {
        video.connection(with: .video)?.orientForScanner(orientation)
        stills.connection(with: .video)?.orientForScanner(orientation)
    }

    private func resetDetection() {
        anchor = nil
        if holdStartedAt != nil { holdStartedAt = nil }
    }

    func captureOutput(_ output: AVCaptureOutput, didOutput sample: CMSampleBuffer, from connection: AVCaptureConnection) {
        let now = ProcessInfo.processInfo.systemUptime
        guard let currentRun = activeRun, pending == nil, now - lastFrame >= frameInterval,
            viewport.width > 0, viewport.height > 0,
            let buffer = CMSampleBufferGetImageBuffer(sample) else { return }
        lastFrame = now
        let version = frameGeometryVersion
        let imageSize = CGSize(width: CVPixelBufferGetWidth(buffer), height: CVPixelBufferGetHeight(buffer))
        let handler = VNImageRequestHandler(cvPixelBuffer: buffer, options: [:])
        let corners = detectCard(using: handler, imageSize: imageSize, viewport: viewport)
        let guide = cardScanGuide(in: viewport)
        DispatchQueue.main.async { [weak self] in
            guard let self, self.run == currentRun, self.geometryVersion == version,
                self.isReady, !self.isCapturing, !self.isChangingTorch else { return }
            self.track(corners, within: guide, at: now)
        }
    }

    private func track(_ corners: [CGPoint]?, within guide: CGRect, at time: TimeInterval) {
        guard let corners, ProcessInfo.processInfo.systemUptime - time < 0.45 else {
            resetDetection()
            return
        }
        let moved = anchor.map { origin in
            zip(origin, corners).contains { first, second in
                abs(first.x - second.x) > guide.width * 0.035 ||
                    abs(first.y - second.y) > guide.height * 0.035
            }
        } ?? true
        let steadySince: TimeInterval
        if let holdStartedAt, !moved, time - lastDetection <= 0.45 {
            steadySince = holdStartedAt
        } else {
            anchor = corners
            steadySince = time
            holdStartedAt = time
        }
        lastDetection = time
        if time - steadySince >= holdDuration { capture() }
    }

    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        let id = photo.resolvedSettings.uniqueID
        let data = error == nil ? photo.fileDataRepresentation() : nil
        queue.async { [self] in
            guard let shot = pending, shot.id == id else { return }
            pending = nil
            guard let data, let source = CGImageSourceCreateWithData(data as CFData, nil),
                let image = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                    kCGImageSourceCreateThumbnailFromImageAlways: true,
                    kCGImageSourceCreateThumbnailWithTransform: true,
                    kCGImageSourceThumbnailMaxPixelSize: 3000,
                ] as CFDictionary) else {
                captureFailed(in: shot.run)
                return
            }
            let imageSize = CGSize(width: image.width, height: image.height)
            let detected = detectCard(
                using: VNImageRequestHandler(cgImage: image, options: [:]),
                imageSize: imageSize,
                viewport: shot.viewport
            )
            let viewCorners = detected ?? shot.corners ?? cardScanGuide(in: shot.viewport).corners
            let frame = previewImageFrame(imageSize, in: shot.viewport)
            let corners = viewCorners.map { point in
                frame.normalized(CGPoint(x: point.x * shot.viewport.width, y: point.y * shot.viewport.height))
            }
            DispatchQueue.main.async {
                guard self.wantsCamera, self.run == shot.run else { return }
                self.photo = CardScanPhoto(image: image, corners: corners)
                self.stop()
            }
        }
    }

    // A capture can fail before a processed photo is delivered.
    func photoOutput(_ output: AVCapturePhotoOutput, didFinishCaptureFor resolvedSettings: AVCaptureResolvedPhotoSettings, error: Error?) {
        guard error != nil else { return }
        queue.async { [self] in
            guard let shot = pending, shot.id == resolvedSettings.uniqueID else { return }
            pending = nil
            captureFailed(in: shot.run)
        }
    }

    private func captureFailed(in currentRun: Int) {
        DispatchQueue.main.async {
            guard self.wantsCamera, self.run == currentRun else { return }
            self.isCapturing = false
            self.error = "Couldn’t take a photo. Try again."
        }
    }

    private enum CameraError: Error {
        case unavailable
        case torchUnavailable
    }
}

extension AVCaptureConnection {
    func orientForScanner(_ orientation: UIInterfaceOrientation) {
        if #available(iOS 17, *) {
            let angle: CGFloat
            switch orientation {
            case .landscapeRight: angle = 0
            case .landscapeLeft: angle = 180
            case .portraitUpsideDown: angle = 270
            default: angle = 90
            }
            if isVideoRotationAngleSupported(angle) { videoRotationAngle = angle }
        } else if isVideoOrientationSupported {
            switch orientation {
            case .landscapeRight: videoOrientation = .landscapeRight
            case .landscapeLeft: videoOrientation = .landscapeLeft
            case .portraitUpsideDown: videoOrientation = .portraitUpsideDown
            default: videoOrientation = .portrait
            }
        }
    }
}

// Vision points use a bottom-left origin. The scanner and crop editor use a top-left origin.
private func detectCard(using handler: VNImageRequestHandler, imageSize: CGSize, viewport: CGSize) -> [CGPoint]? {
    let request = VNDetectRectanglesRequest()
    request.minimumAspectRatio = 0.45
    request.maximumAspectRatio = 0.83
    request.minimumConfidence = 0.7
    request.minimumSize = 0.18
    request.maximumObservations = 12
    try? handler.perform([request])

    let frame = previewImageFrame(imageSize, in: viewport)
    let guide = cardScanGuide(in: viewport)
    let allowed = guide.insetBy(dx: -guide.width * 0.035, dy: -guide.height * 0.035)
    return request.results?.lazy.compactMap { observation -> [CGPoint]? in
        let points = [observation.topLeft, observation.topRight, observation.bottomRight, observation.bottomLeft]
            .map { point -> CGPoint in
                let display = frame.point(at: CGPoint(x: point.x, y: 1 - point.y))
                return CGPoint(x: display.x / viewport.width, y: display.y / viewport.height)
            }
        guard points.allSatisfy(allowed.contains), points.validCardQuad,
            abs(points[1].x - points[0].x) >= guide.width * 0.44,
            abs(points[3].y - points[0].y) >= guide.height * 0.44 else { return nil }
        return points
    }.first
}

func cardScanGuide(in viewport: CGSize) -> CGRect {
    guard viewport.width > 0, viewport.height > 0 else { return .zero }
    let side = min(viewport.width * 0.84, viewport.height * 0.60)
    let x = side / viewport.width
    let y = side / viewport.height
    return CGRect(x: (1 - x) / 2, y: (1 - y) / 2, width: x, height: y)
}

func previewImageFrame(_ image: CGSize, in viewport: CGSize) -> CGRect {
    let scale = max(viewport.width / image.width, viewport.height / image.height)
    let size = CGSize(width: image.width * scale, height: image.height * scale)
    return CGRect(x: (viewport.width - size.width) / 2, y: (viewport.height - size.height) / 2,
                  width: size.width, height: size.height)
}

extension CGRect {
    var corners: [CGPoint] {
        [CGPoint(x: minX, y: minY), CGPoint(x: maxX, y: minY),
         CGPoint(x: maxX, y: maxY), CGPoint(x: minX, y: maxY)]
    }

    func point(at normalized: CGPoint) -> CGPoint {
        CGPoint(x: minX + normalized.x * width, y: minY + normalized.y * height)
    }

    func normalized(_ point: CGPoint) -> CGPoint {
        CGPoint(x: min(1, max(0, (point.x - minX) / width)),
                y: min(1, max(0, (point.y - minY) / height)))
    }
}

extension Array where Element == CGPoint {
    var validCardQuad: Bool {
        count == 4 && indices.allSatisfy { index in
            let a = self[index]
            let b = self[(index + 1) % count]
            let c = self[(index + 2) % count]
            return (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x) > 0.0004
        }
    }
}
