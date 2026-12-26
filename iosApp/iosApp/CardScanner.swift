import AVFoundation
import CoreImage.CIFilterBuiltins
import SwiftUI

private let scanGreen = Color(red: 0.40, green: 0.90, blue: 0.68)

struct CardScanner: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var camera: CardScanCamera
    let onConfirm: (String) -> Void

    init(speedUpScanning: Bool, onConfirm: @escaping (String) -> Void) {
        _camera = StateObject(wrappedValue: CardScanCamera(speedUpScanning: speedUpScanning))
        self.onConfirm = onConfirm
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            if let photo = camera.photo {
                CardCropReview(photo: photo, onCancel: { dismiss() }, onRetake: camera.retake) { path in
                    onConfirm(path)
                    dismiss()
                } onError: { message in
                    camera.error = message
                }
            } else {
                liveCamera
            }
        }
        .preferredColorScheme(.dark)
        .onAppear { if scenePhase == .active { camera.start() } }
        .onDisappear(perform: camera.stop)
        .onChange(of: scenePhase) { phase in
            if phase == .active { camera.start() } else { camera.stop() }
        }
        .alert("Card scanner", isPresented: Binding(
            get: { camera.error != nil },
            set: { if !$0 { camera.error = nil } }
        )) {
            Button("OK", role: .cancel) { camera.error = nil }
        } message: {
            Text(camera.error ?? "")
        }
    }

    private var liveCamera: some View {
        ZStack {
            GeometryReader { layout in
                let bounds = CGRect(origin: .zero, size: layout.size)
                let guide = cardScanGuide(in: layout.size)
                let corners = guide.corners.map { bounds.point(at: $0) }
                let showCaptureProgress = camera.holdStartedAt != nil || camera.isCapturing
                CameraPreview(camera: camera, ready: camera.isReady)
                ScanOutline(corners: corners, color: showCaptureProgress ? scanGreen : .white)
                CaptureHint(
                    holdStartedAt: camera.holdStartedAt,
                    holdDuration: camera.holdDuration,
                    isCapturing: camera.isCapturing
                )
                    .padding(.horizontal, 16)
                    .frame(width: layout.size.width, height: max(0, corners[0].y - 12), alignment: .bottom)
            }
            .ignoresSafeArea()
            .allowsHitTesting(false)

            GeometryReader { layout in
                ZStack(alignment: .topLeading) {
                    HStack {
                        Button {
                            dismiss()
                        } label: {
                            Text("Cancel")
                                .padding(.horizontal, 16)
                                .frame(minHeight: 44)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)

                        Spacer(minLength: 8)

                        Button(action: camera.toggleTorch) {
                            Text(camera.isTorchOn ? "Close Flashlight" : "Open Flashlight")
                                .padding(.horizontal, 16)
                                .frame(minHeight: 44)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .disabled(!camera.canToggleTorch)
                        .opacity(camera.canToggleTorch ? 1 : 0.5)
                    }

                    Button(action: camera.capture) {
                        ZStack {
                            Circle().strokeBorder(.white, lineWidth: 3)
                            Circle().fill(.white).padding(8)
                        }
                        .frame(width: 76, height: 76)
                        .opacity(camera.canCapture ? 1 : 0.5)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Take photo")
                    .disabled(!camera.canCapture)
                    .frame(
                        maxWidth: .infinity, maxHeight: .infinity,
                        alignment: layout.size.width > layout.size.height ? .trailing : .bottom
                    )
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 16)
        }
        .tint(.white)
    }
}

private struct CaptureHint: View {
    let holdStartedAt: TimeInterval?
    let holdDuration: TimeInterval
    let isCapturing: Bool

    var body: some View {
        TimelineView(.animation(paused: holdStartedAt == nil || isCapturing)) { _ in
            let progress = captureProgress
            let status: LocalizedStringKey = progress == nil
                ? "Position the card into the capture area"
                : "Capturing... Hold tight"
            Text(status)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.white)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .frame(maxWidth: 320)
                .background(alignment: .leading) {
                    if let progress {
                        GeometryReader { layout in
                            scanGreen.opacity(0.36)
                                .frame(width: layout.size.width * progress)
                        }
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: 16))
                .accessibilityValue(progress.map { "\(Int($0 * 100))%" } ?? "")
        }
    }

    private var captureProgress: CGFloat? {
        if isCapturing { return 1 }
        guard let holdStartedAt else { return nil }
        let elapsed = ProcessInfo.processInfo.systemUptime - holdStartedAt
        return CGFloat(min(1, max(0, elapsed / holdDuration)))
    }
}

private struct CameraPreview: UIViewRepresentable {
    let camera: CardScanCamera
    let ready: Bool

    func makeUIView(context: Context) -> PreviewView {
        let view = PreviewView()
        view.preview.session = camera.session
        view.preview.videoGravity = .resizeAspectFill
        view.onGeometry = camera.setViewport
        return view
    }

    func updateUIView(_ view: PreviewView, context: Context) {
        if ready { view.setNeedsLayout() }
    }

    static func dismantleUIView(_ view: PreviewView, coordinator: ()) {
        view.onGeometry = nil
        view.preview.session = nil
    }

    final class PreviewView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var preview: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
        var onGeometry: ((CGSize, UIInterfaceOrientation) -> Void)?
        private var lastSize = CGSize.zero
        private var lastOrientation: UIInterfaceOrientation = .unknown
        private weak var lastConnection: AVCaptureConnection?

        override func layoutSubviews() {
            super.layoutSubviews()
            guard let orientation = window?.windowScene?.interfaceOrientation,
                bounds.width > 0, bounds.height > 0 else { return }
            if let connection = preview.connection, connection !== lastConnection || orientation != lastOrientation {
                connection.orientForScanner(orientation)
                lastConnection = connection
            }
            if bounds.size != lastSize || orientation != lastOrientation {
                lastSize = bounds.size
                lastOrientation = orientation
                onGeometry?(lastSize, orientation)
            }
        }
    }
}

private struct ScanOutline: View {
    let corners: [CGPoint]
    let color: Color

    var body: some View {
        GeometryReader { layout in
            let outline = Path { path in
                path.move(to: corners[0])
                path.addLines(corners)
                path.closeSubpath()
            }
            Path { path in
                path.addRect(CGRect(origin: .zero, size: layout.size))
                path.addPath(outline)
            }
            .fill(.black.opacity(0.62), style: FillStyle(eoFill: true))
            outline.stroke(color, lineWidth: 2)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

private struct CardCropReview: View {
    let photo: CardScanPhoto
    let onCancel: () -> Void
    let onRetake: () -> Void
    let onConfirm: (String) -> Void
    let onError: (String) -> Void
    @State private var corners: [CGPoint]
    @State private var dragOffset: CGSize?
    @State private var saving = false

    init(photo: CardScanPhoto, onCancel: @escaping () -> Void, onRetake: @escaping () -> Void,
         onConfirm: @escaping (String) -> Void, onError: @escaping (String) -> Void) {
        self.photo = photo
        self.onCancel = onCancel
        self.onRetake = onRetake
        self.onConfirm = onConfirm
        self.onError = onError
        _corners = State(initialValue: photo.corners)
    }

    var body: some View {
        VStack(spacing: 12) {
            Text("Drag the corners to fit the card")
            GeometryReader { layout in
                let frame = imageFrame(in: layout.size)
                let handles = corners.map { frame.point(at: $0) }
                ZStack {
                    Image(decorative: photo.image, scale: 1)
                        .resizable()
                        .frame(width: frame.width, height: frame.height)
                        .position(x: frame.midX, y: frame.midY)
                    ScanOutline(corners: handles, color: scanGreen)
                    ForEach(handles.indices, id: \.self) { index in
                        Circle()
                            .fill(scanGreen)
                            .frame(width: 16, height: 16)
                            .overlay(Circle().strokeBorder(.black, lineWidth: 2))
                            .frame(width: 48, height: 48)
                            .contentShape(Rectangle())
                            .position(handles[index])
                            .gesture(DragGesture(minimumDistance: 0, coordinateSpace: .named("cardCrop"))
                                .onChanged { value in
                                    guard !saving else { return }
                                    let offset = dragOffset ?? CGSize(
                                        width: handles[index].x - value.startLocation.x,
                                        height: handles[index].y - value.startLocation.y
                                    )
                                    dragOffset = offset
                                    var adjusted = corners
                                    adjusted[index] = frame.normalized(CGPoint(
                                        x: value.location.x + offset.width, y: value.location.y + offset.height
                                    ))
                                    if adjusted.validCardQuad { corners = adjusted }
                                }
                                .onEnded { _ in dragOffset = nil })
                            .accessibilityLabel(["Top left corner", "Top right corner",
                                                 "Bottom right corner", "Bottom left corner"][index])
                    }
                }
                .frame(width: layout.size.width, height: layout.size.height)
                .coordinateSpace(name: "cardCrop")
            }
            HStack {
                Button("Cancel", action: onCancel)
                Spacer()
                Button("Retake", action: onRetake)
                Spacer()
                Button("Confirm", action: confirm)
                    .buttonStyle(.borderedProminent)
                    .foregroundStyle(.black)
            }
            .disabled(saving)
        }
        .padding(16)
        .foregroundStyle(.white)
        .tint(scanGreen)
    }

    private func imageFrame(in viewport: CGSize) -> CGRect {
        let scale = min(max(1, viewport.width - 32) / photo.size.width,
                        max(1, viewport.height - 32) / photo.size.height)
        let width = photo.size.width * scale
        let height = photo.size.height * scale
        return CGRect(x: (viewport.width - width) / 2, y: (viewport.height - height) / 2,
                      width: width, height: height)
    }

    private func confirm() {
        saving = true
        let points = corners
        let image = photo.image
        DispatchQueue.global(qos: .userInitiated).async {
            let path = correctedImage(image, corners: points).flatMap(ImageStore.save)
            DispatchQueue.main.async {
                saving = false
                if let path { onConfirm(path) } else { onError("Couldn’t save the cropped photo. Try again.") }
            }
        }
    }
}

private func correctedImage(_ image: CGImage, corners: [CGPoint]) -> UIImage? {
    guard corners.validCardQuad else { return nil }
    let source = CIImage(cgImage: image)
    let points = corners.map {
        CGPoint(x: $0.x * source.extent.width, y: (1 - $0.y) * source.extent.height)
    }
    let correction = CIFilter.perspectiveCorrection()
    correction.inputImage = source
    correction.crop = true
    correction.topLeft = points[0]
    correction.topRight = points[1]
    correction.bottomRight = points[2]
    correction.bottomLeft = points[3]
    guard let output = correction.outputImage,
        let result = CIContext().createCGImage(output, from: output.extent) else { return nil }
    return UIImage(cgImage: result)
}
