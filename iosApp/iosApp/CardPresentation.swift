import SwiftUI
import UIKit
import SharedLogic

// UIWindow coordinates let the artwork travel across the tab and navigation containers.
final class CardPhotoAnchor {
    weak var view: UIView?

    var frame: CGRect? {
        guard let view, let window = view.window, !view.bounds.isEmpty else { return nil }
        return view.convert(view.bounds, to: window)
    }

    var visibleFrame: CGRect? {
        guard let view, let window = view.window, let frame else { return nil }
        var visible = frame.intersection(window.bounds)
        var ancestor = view.superview
        while let parent = ancestor, parent !== window {
            if parent.clipsToBounds {
                visible = visible.intersection(parent.convert(parent.bounds, to: window))
            }
            ancestor = parent.superview
        }
        return visible.isEmpty ? nil : frame
    }
}

private struct PresentedLibraryItem: Identifiable {
    let id = UUID()
    var item: LibraryItem
    let source: CardPhotoAnchor
    let sourceFrame: CGRect?
    var image: UIImage?

    init(item: LibraryItem, source: CardPhotoAnchor) {
        self.item = item
        self.source = source
        sourceFrame = source.frame
        image = item.imagePath.flatMap { UIImage(contentsOfFile: $0) }
    }

    mutating func refresh(_ updated: LibraryItem) {
        if updated.imagePath != item.imagePath {
            image = updated.imagePath.flatMap { UIImage(contentsOfFile: $0) }
        }
        item = updated
    }

    var usesCroppedArtwork: Bool {
        if case .deck = item { return true }
        return false
    }

    var artworkSourceFrame: CGRect? { usesCroppedArtwork && image == nil ? nil : sourceFrame }
}

private struct LibraryPresentationAction {
    var next: PresentedLibraryItem?
    var open: (PresentedLibraryItem) -> Void = { _ in }
}

private struct LibraryPresentationKey: EnvironmentKey {
    static let defaultValue = LibraryPresentationAction()
}

private struct CardPhotoSourceKey: EnvironmentKey {
    static let defaultValue: CardPhotoAnchor? = nil
}

private extension EnvironmentValues {
    var libraryPresentation: LibraryPresentationAction {
        get { self[LibraryPresentationKey.self] }
        set { self[LibraryPresentationKey.self] = newValue }
    }

    var cardPhotoSource: CardPhotoAnchor? {
        get { self[CardPhotoSourceKey.self] }
        set { self[CardPhotoSourceKey.self] = newValue }
    }
}

extension EnvironmentValues {
    var isLibraryDetailPresented: Bool { libraryPresentation.next != nil }
}

struct LibraryPresentationHost<Content: View>: View {
    @EnvironmentObject private var model: CardsAppModel
    @State private var selections: [PresentedLibraryItem] = []
    let fullscreenFirst: Bool
    @ViewBuilder let content: () -> Content

    var body: some View {
        ZStack {
            content()
                .environment(\.libraryPresentation, presentation(next: selections.first))
                .allowsHitTesting(selections.isEmpty)
                .accessibilityHidden(!selections.isEmpty)

            ForEach(Array(selections.enumerated()), id: \.element.id) { index, selection in
                let next = selections.dropFirst(index + 1).first
                LibraryPresentationView(selection: selection, fullscreenFirst: index == 0 && fullscreenFirst) {
                    if selections.last?.id == selection.id { selections.removeLast() }
                }
                .environment(\.libraryPresentation, presentation(next: next, owner: selection.id))
                .allowsHitTesting(next == nil)
                .accessibilityHidden(next != nil)
            }
        }
        // Keep the presentation and its source anchor alive through edits.
        .onReceive(model.$cards) { cards in
            for index in selections.indices {
                if case .card(let card) = selections[index].item,
                   let updated = cards.first(where: { $0.id == card.id }) {
                    selections[index].refresh(.card(updated))
                }
            }
        }
        .onReceive(model.$decks) { decks in
            for index in selections.indices {
                if case .deck(let deck) = selections[index].item,
                   let updated = decks.first(where: { $0.id == deck.id }) {
                    selections[index].refresh(.deck(updated))
                }
            }
        }
    }

    private func presentation(next: PresentedLibraryItem?, owner: UUID? = nil) -> LibraryPresentationAction {
        LibraryPresentationAction(next: next) { item in
            guard selections.last?.id == owner else { return }
            selections.append(item)
        }
    }
}

struct LibraryDetailLink<Label: View>: View {
    let item: LibraryItem
    @ViewBuilder let label: () -> Label
    @Environment(\.libraryPresentation) private var presentation
    @State private var source = CardPhotoAnchor()

    var body: some View {
        Button {
            presentation.open(PresentedLibraryItem(item: item, source: source))
        } label: {
            label()
                .environment(\.cardPhotoSource, source)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(item.name)
    }
}

private struct CardSourcePhoto: ViewModifier {
    @Environment(\.libraryPresentation) private var presentation
    @Environment(\.cardPhotoSource) private var source

    func body(content: Content) -> some View {
        if let source {
            let next = presentation.next
            let hidden = next?.artworkSourceFrame != nil && next?.source === source
            content
                .background(CardPhotoAnchorView(anchor: source))
                .opacity(hidden ? 0 : 1)
        } else {
            content
        }
    }
}

extension View {
    func cardSourcePhoto() -> some View {
        modifier(CardSourcePhoto())
    }
}

struct LibraryDetailBar: View {
    let item: LibraryItem
    let onBack: () -> Void
    @State private var editing = false

    var body: some View {
        HStack(spacing: 4) {
            Button(action: onBack) {
                Image(systemName: "chevron.backward").frame(width: 44, height: 44)
            }
            .accessibilityLabel("Back")
            Text(item.name)
                .font(.largeTitle.bold())
                .lineLimit(1)
                .minimumScaleFactor(0.6)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityAddTraits(.isHeader)
            Button { editing = true } label: {
                Image(systemName: "pencil").frame(width: 44, height: 44)
            }
            .accessibilityLabel("Edit")
        }
        .padding(.horizontal, 6)
        .sheet(isPresented: $editing) {
            NavigationView {
                switch item {
                case .card(let card): CardEditorScreen(card: card)
                case .deck(let deck): DeckEditorScreen(deck: deck)
                }
            }
            .navigationViewStyle(.stack)
        }
    }
}

struct CardPhotoAnchorView: UIViewRepresentable {
    let anchor: CardPhotoAnchor

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.isUserInteractionEnabled = false
        return view
    }

    func updateUIView(_ view: UIView, context: Context) {
        anchor.view = view
    }
}

private enum ArtworkMotionKind {
    case openDetail, closeDetail, openPhoto, closePhoto
    case openFromGrid, closeToGrid
}

private struct ArtworkMotion: Identifiable {
    let id = UUID()
    let kind: ArtworkMotionKind
    var from: CGRect?
    var to: CGRect?
    var start: Date?
    let duration: TimeInterval = 0.32
}

private struct LibraryPresentationView: View {
    private enum PhotoOrigin { case library, detail }

    let selection: PresentedLibraryItem
    let onDismiss: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.libraryTheme) private var theme
    @State private var detailAnchor = CardPhotoAnchor()
    @State private var zoomAnchor = CardPhotoAnchor()
    @State private var motion: ArtworkMotion?
    @State private var photoOrigin: PhotoOrigin?
    private var viewingPhoto: Bool { photoOrigin != nil }
    @AccessibilityFocusState private var closeFocused: Bool

    init(selection: PresentedLibraryItem, fullscreenFirst: Bool, onDismiss: @escaping () -> Void) {
        self.selection = selection
        self.onDismiss = onDismiss
        let direct: Bool
        if case .card = selection.item {
            direct = fullscreenFirst && selection.image != nil
        } else {
            direct = false
        }
        _photoOrigin = State(initialValue: direct ? .library : nil)
        _motion = State(initialValue: ArtworkMotion(
            kind: direct ? .openFromGrid : .openDetail, from: selection.artworkSourceFrame
        ))
    }

    var body: some View {
        GeometryReader { geometry in
            let safe = geometry.frame(in: .global)
            let insets = geometry.safeAreaInsets
            let screen = CGRect(
                x: safe.minX - insets.leading,
                y: safe.minY - insets.top,
                width: safe.width + insets.leading + insets.trailing,
                height: safe.height + insets.top + insets.bottom
            )
            TimelineView(.animation(paused: motion == nil)) { timeline in
                let progress = motion.map { motion in
                    if reduceMotion { return 1.0 }
                    guard let start = motion.start else { return 0.0 }
                    return min(max(timeline.date.timeIntervalSince(start) / motion.duration, 0), 1)
                } ?? 1
                let detailBackground = detailOpacity(progress, start: 0.05, end: 0.64)
                let detailChrome = detailOpacity(progress, start: 0.55, end: 1)
                let photoBackground = photoOpacity(progress, start: 0.06, end: 0.7)
                let photoChrome = photoOpacity(progress, start: 0.65, end: 1)
                let photoFrame = fittedPhotoFrame(in: screen)
                ZStack(alignment: .topLeading) {
                    (theme.background ?? Color(uiColor: .systemBackground))
                        .ignoresSafeArea()
                        .opacity(detailBackground)
                    detail(chromeOpacity: detailChrome, photoFrame: photoFrame)
                        .allowsHitTesting(motion == nil && !viewingPhoto)
                        .accessibilityHidden(motion != nil || viewingPhoto)

                    if viewingPhoto || motion?.kind == .openPhoto {
                        fullscreenBackground
                            .ignoresSafeArea()
                            .statusBarHidden()
                            .opacity(photoBackground)
                        if let image = selection.image, viewingPhoto {
                            ZoomableCardPhoto(
                                image: image,
                                name: selection.item.name,
                                anchor: zoomAnchor,
                                onTap: closePhoto,
                                onSwipeUp: photoOrigin == .library ? showDetails : nil
                            )
                            .ignoresSafeArea()
                            .opacity(motion == nil ? 1 : 0)
                            .accessibilityHidden(motion != nil)
                            .allowsHitTesting(motion == nil)
                        }
                        closeButton
                            .opacity(photoChrome)
                            .allowsHitTesting(viewingPhoto && motion == nil)
                            .accessibilityHidden(!viewingPhoto || motion != nil)
                    }

                    if let motion {
                        artwork(
                            for: motion,
                            progress: progress,
                            detailBackground: detailBackground,
                            photoFrame: photoFrame,
                            safeFrame: safe
                        )
                        .allowsHitTesting(false)
                        .accessibilityHidden(true)
                    }
                }
            }
        }
        .accessibilityAction(.escape) {
            if viewingPhoto { closePhoto() } else { closeDetail() }
        }
        .task(id: motion?.id) {
            guard let current = motion else { return }
            if !reduceMotion {
                // Give the initial frame a display pass before starting the motion clock.
                try? await Task.sleep(nanoseconds: 16_000_000)
                guard !Task.isCancelled, motion?.id == current.id else { return }
                if current.kind == .openDetail, current.from != nil {
                    // A deck's first card is laid out by a lazy grid, including after search resigns focus.
                    for _ in 0..<4 {
                        if detailAnchor.frame != nil { break }
                        try? await Task.sleep(nanoseconds: 16_000_000)
                        guard !Task.isCancelled, motion?.id == current.id else { return }
                    }
                    motion?.to = detailAnchor.frame.map(detailArtworkFrame)
                }
                motion?.start = Date()
                try? await Task.sleep(nanoseconds: UInt64(current.duration * 1_000_000_000))
            }
            guard !Task.isCancelled, motion?.id == current.id else { return }
            switch current.kind {
            case .openDetail:
                break
            case .closeDetail, .closeToGrid:
                onDismiss()
            case .openFromGrid:
                closeFocused = true
            case .openPhoto:
                photoOrigin = .detail
                closeFocused = true
            case .closePhoto:
                photoOrigin = nil
            }
            motion = nil
        }
    }

    @ViewBuilder
    private func detail(chromeOpacity: Double, photoFrame: CGRect) -> some View {
        let imageOpacity = artworkOpacity(detailChrome: chromeOpacity)
        switch selection.item {
        case .card(let card):
            CardDetailScreen(
                card: card,
                image: selection.image,
                anchor: detailAnchor,
                artworkOpacity: imageOpacity,
                chromeOpacity: chromeOpacity,
                onBack: closeDetail,
                onOpenImage: {
                    guard let frame = detailAnchor.frame else { return }
                    motion = ArtworkMotion(kind: .openPhoto, from: fittedPhotoFrame(in: frame), to: photoFrame)
                }
            )
        case .deck(let deck):
            DeckDetailScreen(
                deck: deck,
                coverAnchor: detailAnchor,
                artworkOpacity: imageOpacity,
                chromeOpacity: chromeOpacity,
                onBack: closeDetail
            )
        }
    }

    @ViewBuilder private var fullscreenBackground: some View {
        if #available(iOS 16, *) {
            Color.black.persistentSystemOverlays(.hidden)
        } else {
            Color.black
        }
    }

    private var closeButton: some View {
        Button(action: closePhoto) {
            Image(systemName: "xmark")
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: 44, height: 44)
                .background(.black.opacity(0.65), in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Close full-screen image")
        .accessibilityFocused($closeFocused)
        .padding(8)
    }

    private func closeDetail() {
        guard motion == nil, !viewingPhoto else { return }
        motion = ArtworkMotion(
            kind: .closeDetail,
            from: selection.artworkSourceFrame == nil ? nil : detailAnchor.visibleFrame.map(detailArtworkFrame),
            to: selection.source.visibleFrame
        )
    }

    private func closePhoto() {
        guard photoOrigin == .library else { return showDetails() }
        guard motion == nil else { return }
        motion = ArtworkMotion(kind: .closeToGrid, from: zoomAnchor.frame, to: selection.source.visibleFrame)
    }

    private func showDetails() {
        guard motion == nil, viewingPhoto else { return }
        motion = ArtworkMotion(
            kind: .closePhoto,
            from: zoomAnchor.frame,
            to: detailAnchor.frame.map(fittedPhotoFrame)
        )
    }

    private func fittedPhotoFrame(in bounds: CGRect) -> CGRect {
        selection.image.map { fitPhoto($0.size, into: bounds) } ?? bounds
    }

    private func detailArtworkFrame(in bounds: CGRect) -> CGRect {
        selection.usesCroppedArtwork ? bounds : fittedPhotoFrame(in: bounds)
    }

    private func artworkOpacity(detailChrome: Double) -> Double {
        if viewingPhoto { return 0 }
        guard let motion else { return 1 }
        if motion.kind == .openPhoto { return 0 }
        let hasFlight = motion.from != nil && motion.to != nil
        return hasFlight ? 0 : detailChrome
    }

    private func detailOpacity(_ progress: Double, start: Double, end: Double) -> Double {
        switch motion?.kind {
        case .openDetail: ramp(progress, start, end)
        case .closeDetail: ramp(1 - progress, start, end)
        case .closePhoto where photoOrigin == .library: ramp(progress, start, end)
        case .openFromGrid, .closeToGrid: 0
        default: 1
        }
    }

    private func photoOpacity(_ progress: Double, start: Double, end: Double) -> Double {
        switch motion?.kind {
        case .openPhoto, .openFromGrid: ramp(progress, start, end)
        case .closePhoto, .closeToGrid: ramp(1 - progress, start, end)
        default: viewingPhoto ? 1 : 0
        }
    }

    @ViewBuilder
    private func artwork(
        for motion: ArtworkMotion, progress: Double, detailBackground: Double, photoFrame: CGRect, safeFrame: CGRect
    ) -> some View {
        let destination = motion.kind == .openFromGrid ? photoFrame : motion.to
        if let from = motion.from, let to = destination ?? (motion.kind == .openDetail ? from : nil) {
            let eased = CGFloat(ramp(progress, 0, 1))
            let frame = CGRect(
                x: from.minX + (to.minX - from.minX) * eased,
                y: from.minY + (to.minY - from.minY) * eased,
                width: from.width + (to.width - from.width) * eased,
                height: from.height + (to.height - from.height) * eased
            )
            let detailCrop: CGFloat = selection.usesCroppedArtwork ? 1 : 0
            let crop: CGFloat = switch motion.kind {
            case .openDetail, .openFromGrid: 1 + (detailCrop - 1) * eased
            case .closeDetail, .closeToGrid: detailCrop + (1 - detailCrop) * eased
            default: 0
            }
            CardArtwork(image: selection.image, size: frame.size, crop: crop)
                .clipShape(RoundedRectangle(cornerRadius: 8 * crop))
                .position(x: frame.midX - safeFrame.minX, y: frame.midY - safeFrame.minY)
                .opacity(destination == nil ? 1 - detailBackground : 1)
        }
    }

    private func ramp(_ value: Double, _ start: Double, _ end: Double) -> Double {
        let t = min(max((value - start) / (end - start), 0), 1)
        return t * t * (3 - 2 * t)
    }
}

func fitPhoto(_ size: CGSize, into bounds: CGRect) -> CGRect {
    guard size.width > 0, size.height > 0 else { return bounds }
    let scale = min(bounds.width / size.width, bounds.height / size.height)
    let width = size.width * scale
    let height = size.height * scale
    return CGRect(x: bounds.midX - width / 2, y: bounds.midY - height / 2, width: width, height: height)
}

private struct CardArtwork: View {
    let image: UIImage?
    let size: CGSize
    let crop: CGFloat

    var body: some View {
        if let image {
            let fitted = min(size.width / image.size.width, size.height / image.size.height)
            let filled = max(size.width / image.size.width, size.height / image.size.height)
            let scale = fitted + (filled - fitted) * crop
            Image(uiImage: image)
                .resizable()
                .frame(width: image.size.width * scale, height: image.size.height * scale)
                .frame(width: size.width, height: size.height)
                .clipped()
        } else {
            ZStack {
                Color(uiColor: .tertiarySystemFill)
                Text("NO PHOTO").font(.caption.weight(.semibold)).foregroundStyle(.secondary)
            }
            .frame(width: size.width, height: size.height)
        }
    }
}

private struct ZoomableCardPhoto: UIViewRepresentable {
    let image: UIImage
    let name: String
    let anchor: CardPhotoAnchor
    let onTap: () -> Void
    let onSwipeUp: (() -> Void)?

    func makeUIView(context: Context) -> CardPhotoScrollView {
        let view = CardPhotoScrollView(image: image, onTap: onTap, onSwipeUp: onSwipeUp)
        view.photo.accessibilityLabel = name
        anchor.view = view.photo
        return view
    }

    func updateUIView(_ view: CardPhotoScrollView, context: Context) {}
}

private final class CardPhotoScrollView: UIScrollView, UIScrollViewDelegate {
    let photo: UIImageView
    private var viewport = CGSize.zero
    private let onTap: () -> Void
    private let onSwipeUp: (() -> Void)?
    private let swipeUp = UISwipeGestureRecognizer()

    init(image: UIImage, onTap: @escaping () -> Void, onSwipeUp: (() -> Void)?) {
        self.onTap = onTap
        self.onSwipeUp = onSwipeUp
        photo = UIImageView(image: image)
        super.init(frame: .zero)
        addSubview(photo)
        delegate = self
        minimumZoomScale = 1
        maximumZoomScale = 5
        contentInsetAdjustmentBehavior = .never
        showsHorizontalScrollIndicator = false
        showsVerticalScrollIndicator = false
        photo.contentMode = .scaleAspectFit
        photo.isAccessibilityElement = true
        photo.accessibilityTraits = .image
        photo.accessibilityCustomActions = [
            UIAccessibilityCustomAction(name: "Toggle zoom") { [weak self] _ in
                guard let self else { return false }
                toggleZoom(at: CGPoint(x: photo.bounds.midX, y: photo.bounds.midY))
                return true
            }
        ]
        let doubleTap = UITapGestureRecognizer(target: self, action: #selector(doubleTapped(_:)))
        doubleTap.numberOfTapsRequired = 2
        addGestureRecognizer(doubleTap)
        let tap = UITapGestureRecognizer(target: self, action: #selector(tapped))
        tap.require(toFail: doubleTap)
        addGestureRecognizer(tap)
        if let onSwipeUp {
            swipeUp.direction = .up
            swipeUp.addTarget(self, action: #selector(swipedUp))
            addGestureRecognizer(swipeUp)
            panGestureRecognizer.require(toFail: swipeUp)
            photo.accessibilityCustomActions?.append(UIAccessibilityCustomAction(name: "Show card details") { _ in
                onSwipeUp()
                return true
            })
        }
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard viewport != bounds.size, !bounds.isEmpty, let image = photo.image else { return }
        viewport = bounds.size
        setZoomScale(1, animated: false)
        photo.frame = CGRect(origin: .zero, size: fitPhoto(image.size, into: bounds).size)
        contentSize = photo.frame.size
        scrollViewDidZoom(self)
        contentOffset = CGPoint(x: -contentInset.left, y: -contentInset.top)
    }

    func viewForZooming(in scrollView: UIScrollView) -> UIView? { photo }

    func scrollViewDidZoom(_ scrollView: UIScrollView) {
        swipeUp.isEnabled = zoomScale == minimumZoomScale
        let x = max((bounds.width - contentSize.width) / 2, 0)
        let y = max((bounds.height - contentSize.height) / 2, 0)
        contentInset = UIEdgeInsets(top: y, left: x, bottom: y, right: x)
    }

    @objc private func tapped() { onTap() }

    @objc private func swipedUp() { onSwipeUp?() }

    @objc private func doubleTapped(_ tap: UITapGestureRecognizer) {
        toggleZoom(at: tap.location(in: photo))
    }

    private func toggleZoom(at point: CGPoint) {
        if zoomScale > minimumZoomScale {
            setZoomScale(minimumZoomScale, animated: true)
        } else {
            let width = bounds.width / 2.5
            let height = bounds.height / 2.5
            zoom(to: CGRect(x: point.x - width / 2, y: point.y - height / 2, width: width, height: height),
                 animated: true)
        }
    }
}
