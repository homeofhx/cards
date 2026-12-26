import SwiftUI

struct LibraryAddition {
    let id: Int64
    let origin: CGPoint
}

private struct AddRequest {
    let kind: FloatingAddButton.Kind
    var frame: CGRect
    let anchor: CardPhotoAnchor
    let onSave: (LibraryAddition) -> Void

    var origin: CGPoint { CGPoint(x: frame.midX, y: frame.midY) }
    var radius: CGFloat { min(frame.width, frame.height) / 2 }
}

private struct AddActionKey: EnvironmentKey {
    static let defaultValue: (AddRequest) -> Void = { _ in }
}

private extension EnvironmentValues {
    var openAddEditor: (AddRequest) -> Void {
        get { self[AddActionKey.self] }
        set { self[AddActionKey.self] = newValue }
    }
}

struct FloatingAddButton: View {
    enum Kind { case card, deck }

    @Environment(\.libraryTheme) private var theme
    @Environment(\.openAddEditor) private var openEditor
    @State private var anchor = CardPhotoAnchor()
    let kind: Kind
    let onSave: (LibraryAddition) -> Void

    var body: some View {
        Button {
            guard let frame = anchor.frame else { return }
            openEditor(AddRequest(kind: kind, frame: frame, anchor: anchor, onSave: onSave))
        } label: {
            Image(systemName: "plus")
                .font(.title2.weight(.semibold))
                .foregroundStyle(theme.onAccent)
                .frame(width: 56, height: 56)
                .background(Color.accentColor)
                .clipShape(Circle())
                .shadow(radius: 4, y: 2)
        }
        .background(CardPhotoAnchorView(anchor: anchor))
        .accessibilityLabel(kind == .card ? "Add Card" : "Add Deck")
    }
}

private struct ClosingIris: ViewModifier, Animatable {
    let origin: CGPoint
    let radius: CGFloat
    var progress: CGFloat

    var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }

    static func transition(from request: AddRequest) -> AnyTransition {
        .modifier(
            active: ClosingIris(origin: request.origin, radius: request.radius, progress: 0),
            identity: ClosingIris(origin: request.origin, radius: request.radius, progress: 1)
        )
    }

    func body(content: Content) -> some View {
        let spread = progress * progress * (3 - 2 * progress)
        content
            .allowsHitTesting(false)
            .background {
                GeometryReader { proxy in
                    let frame = proxy.frame(in: .global)
                    let x = origin.x - frame.minX
                    let y = origin.y - frame.minY
                    let limit = hypot(max(x, frame.width - x), max(y, frame.height - y))
                    let diameter = 2 * (radius + (limit - radius) * spread)
                    Circle()
                        .fill(Color.accentColor)
                        .frame(width: diameter, height: diameter)
                        .position(x: x, y: y)
                }
                .ignoresSafeArea()
            }
    }
}

// Keep the library mounted underneath so it can lay out a new tile as the editor closes.
struct LibraryAddHost: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var request: AddRequest?
    @State private var closingIris: AddRequest?

    func body(content: Content) -> some View {
        content
            .environment(\.openAddEditor) { value in
                withAnimation(.easeInOut(duration: 0.16)) { request = value }
            }
            .allowsHitTesting(request == nil)
            .accessibilityHidden(request != nil)
            .overlay {
                if let request {
                    NavigationView {
                        switch request.kind {
                        case .card: CardEditorScreen(card: nil, finishAdd: finish)
                        case .deck: DeckEditorScreen(deck: nil, finishAdd: finish)
                        }
                    }
                    .navigationViewStyle(.stack)
                    .background(Color(uiColor: .systemBackground).ignoresSafeArea())
                    .accessibilityAddTraits(.isModal)
                    .accessibilityAction(.escape) { finish(nil) }
                    .transition(.opacity)
                }
                if let closingIris {
                    // Run just the circular part backwards over the restored library.
                    Color.clear
                        .transition(ClosingIris.transition(from: closingIris))
                        .onAppear {
                            withAnimation(.linear(duration: 0.34)) { self.closingIris = nil }
                        }
                }
            }
    }

    private func finish(_ id: Int64?) {
        guard let request else { return }
        if let id {
            request.onSave(LibraryAddition(id: id, origin: request.origin))
        } else if !reduceMotion {
            // Re-measure in window coordinates in case the device rotated in the editor.
            var closing = request
            closing.frame = request.anchor.frame ?? request.frame
            closingIris = closing
            self.request = nil
            return
        }
        withAnimation(.easeOut(duration: 0.16)) { self.request = nil }
    }
}

struct ArrivingTile: ViewModifier {
    let origin: CGPoint?
    @State private var frame = CGRect.zero

    private var offset: CGSize {
        guard let origin, !frame.isEmpty else { return .zero }
        return CGSize(width: origin.x - frame.midX, height: origin.y - frame.midY)
    }

    func body(content: Content) -> some View {
        content
            .scaleEffect(origin == nil ? 1 : 0.25)
            .offset(offset)
            .opacity(origin == nil ? 1 : 0)
            .background {
                if origin != nil {
                    GeometryReader { proxy in
                        Color.clear
                            .onAppear { frame = proxy.frame(in: .global) }
                            .onChange(of: proxy.frame(in: .global)) { frame = $0 }
                    }
                }
            }
    }
}
